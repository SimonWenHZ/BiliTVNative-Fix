package com.kirin.bilitv.core.player

import android.util.Log
import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.network.BiliApiClient
import com.kirin.bilitv.core.network.BiliApiEndpoints
import com.kirin.bilitv.core.network.BiliNumberParser
import com.kirin.bilitv.core.network.DeviceBuvidRepository
import com.kirin.bilitv.core.network.asObjectOrNull
import com.kirin.bilitv.core.network.int
import com.kirin.bilitv.core.network.long
import com.kirin.bilitv.core.network.obj
import com.kirin.bilitv.core.network.requireBiliCodeOk
import com.kirin.bilitv.core.network.rootObject
import com.kirin.bilitv.core.network.string
import com.kirin.bilitv.core.settings.AppSettingsStore
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

class PlaybackRepository(
  private val apiClient: BiliApiClient,
  private val wbiKeyRepository: WbiKeyRepository,
  private val wbiSigner: WbiSigner,
  private val sessionStore: SessionStore,
  private val deviceBuvid: DeviceBuvidRepository,
  private val codecCapabilityProbe: CodecCapabilityProbe,
  private val progressStore: PlaybackProgressStore,
  private val appSettingsStore: AppSettingsStore,
) {
  private val videoshotRepository = VideoshotRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )
  private val danmakuRepository = DanmakuRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )
  private val commentRepository = CommentRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )

  suspend fun getPlaybackInfo(
    request: PlaybackRequest,
    codecPreference: PlaybackCodecPreference,
    qualityPreference: PlaybackQualityPreference,
  ): PlaybackInfo {
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    val (buvid3, buvid4) = deviceBuvid.ensureBuvid()
    val codecCapability = codecCapabilityProbe.probe()
    val effectiveCodecPreference = when {
      codecPreference == PlaybackCodecPreference.H264 -> PlaybackCodecPreference.H264
      codecCapability.supports(codecPreference) -> codecPreference
      else -> PlaybackCodecPreference.Auto
    }
    val fnval = buildFnval(
      codecPreference = effectiveCodecPreference,
      codecCapability = codecCapability,
    )
    val requestedQualityId = request.preferredQualityId ?: qualityPreference.requestedQualityId
    Log.i(
      PlaybackLogTag,
      "playurl codec requested=${codecPreference.key} effective=${effectiveCodecPreference.key} fnval=$fnval qn=$requestedQualityId",
    )
    val params = mutableMapOf(
      "bvid" to request.bvid,
      "cid" to request.cid.toString(),
      "qn" to requestedQualityId.toString(),
      "fnval" to fnval.toString(),
      "fnver" to "0",
      "fourk" to "1",
      "voice_balance" to "1",
      "gaia_source" to "pre-load",
      "isGaiaAvoided" to "true",
    )

    suspend fun requestPlay(hdrs: BiliPlaybackHeaders): JsonObject {
      val keys = wbiKeyRepository.ensureKeys(sessData)
      val signedParams = if (keys != null) {
        wbiSigner.sign(params, keys.imgKey, keys.subKey)
      } else {
        params
      }
      return apiClient.getJsonWithHeaders(
        url = BiliApiEndpoints.PlayUrl,
        params = signedParams,
        headers = hdrs.asMap(),
      ).rootObject()
    }

    var headers = BiliPlaybackHeaders(sessData = sessData, biliJct = biliJct, buvid3 = buvid3, buvid4 = buvid4)
    var root = requestPlay(headers)
    if (isVoucherOnly(root)) {
      // 风控下发 v_voucher 占位：刷新设备指纹后重试一次，不做 GeeTest 验证码流程。
      val refreshed = deviceBuvid.ensureBuvid()
      headers = headers.copy(buvid3 = refreshed.first, buvid4 = refreshed.second)
      root = requestPlay(headers)
    }
    root.requireBiliCodeOk("playurl")
    return parsePlaybackInfo(
      request = request,
      headers = headers,
      data = root.obj("data") ?: JsonObject(emptyMap()),
      requestedQualityId = requestedQualityId,
      codecPreference = effectiveCodecPreference,
      codecCapability = codecCapability,
    )
  }

  private fun isVoucherOnly(root: JsonObject): Boolean {
    val data = root.obj("data") ?: return false
    if (data["dash"] != null || data["durl"] != null) return false
    return data.string("v_voucher").isNotBlank()
  }

  suspend fun resolveCid(bvid: String): Long {
    if (bvid.isBlank()) {
      return 0L
    }
    val root = apiClient.getJson(
      url = BiliApiEndpoints.View,
      params = mapOf("bvid" to bvid),
    ).rootObject()
    root.requireBiliCodeOk("view")
    val data = root.obj("data") ?: return 0L
    return data.long("cid").takeIf { it > 0L }
      ?: ((data["pages"] as? JsonArray)
        ?.firstOrNull()
        ?.asObjectOrNull()
        ?.long("cid") ?: 0L)
  }

  suspend fun getVideoMetadata(request: PlaybackRequest): PlaybackVideoMetadata {
    if (request.seasonId > 0L || request.epId > 0L) {
      getPgcSeasonMetadata(request)?.let { return it }
    }
    val root = apiClient.getJson(
      url = BiliApiEndpoints.View,
      params = mapOf("bvid" to request.bvid),
    ).rootObject()
    root.requireBiliCodeOk("view metadata")

    val data = root.obj("data") ?: JsonObject(emptyMap())
    val owner = data.obj("owner")
    val stat = data.obj("stat")
    val pages = (data["pages"] as? JsonArray)
      ?.mapNotNull { element ->
        val page = element.asObjectOrNull() ?: return@mapNotNull null
        PlaybackEpisode(
          cid = page.long("cid"),
          page = page.int("page"),
          title = page.string("part").ifBlank { page.string("page_part") },
          durationSeconds = BiliNumberParser.parseDuration(page["duration"]),
        )
      }
      ?.filter { episode -> episode.cid > 0L }
      .orEmpty()

    return PlaybackVideoMetadata(
      aid = data.long("aid"),
      bvid = data.string("bvid").ifBlank { request.bvid },
      cid = request.cid.takeIf { it > 0L }
        ?: data.long("cid").takeIf { it > 0L }
        ?: pages.firstOrNull()?.cid
        ?: 0L,
      title = data.string("title").ifBlank { request.title },
      ownerName = owner?.string("name").orEmpty(),
      ownerFace = owner?.string("face").orEmpty(),
      ownerMid = owner?.long("mid") ?: 0L,
      viewCount = BiliNumberParser.toInt(stat?.get("view")),
      danmakuCount = BiliNumberParser.toInt(stat?.get("danmaku")),
      pubdate = data.long("pubdate"),
      pages = pages,
    )
  }

  private suspend fun getPgcSeasonMetadata(request: PlaybackRequest): PlaybackVideoMetadata? {
    val sessData = sessionStore.sessData.first()
    val params = if (request.epId > 0L) {
      mapOf("ep_id" to request.epId.toString())
    } else {
      mapOf("season_id" to request.seasonId.toString())
    }
    val root = apiClient.getJson(
      url = BiliApiEndpoints.PgcSeason,
      params = params,
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("pgc season")

    val result = root.obj("result") ?: return null
    val episodesJson = result["episodes"] as? JsonArray ?: return null
    val episodes = episodesJson.mapIndexedNotNull { index, element ->
      val episode = element.asObjectOrNull() ?: return@mapIndexedNotNull null
      val cid = episode.long("cid")
      if (cid <= 0L) return@mapIndexedNotNull null
      PlaybackEpisode(
        cid = cid,
        page = index + 1,
        title = episode.string("long_title").ifBlank { episode.string("title") },
        durationSeconds = (episode.long("duration") / 1000L).toInt(),
        bvid = episode.string("bvid"),
        aid = episode.long("aid"),
      )
    }
    val first = episodes.firstOrNull() ?: return null
    val seasonTitle = result.string("title").ifBlank { result.string("season_title") }
    return PlaybackVideoMetadata(
      aid = first.aid,
      bvid = first.bvid,
      cid = first.cid,
      title = seasonTitle.ifBlank { request.title },
      ownerName = seasonTitle,
      ownerFace = "",
      ownerMid = 0L,
      viewCount = 0,
      danmakuCount = 0,
      pubdate = 0L,
      pages = episodes,
    )
  }

  suspend fun getOnlineCount(aid: Long, cid: Long): String? {
    if (aid <= 0L || cid <= 0L) {
      return null
    }
    val sessData = sessionStore.sessData.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.PlayerOnlineTotal,
      params = mapOf(
        "aid" to aid.toString(),
        "cid" to cid.toString(),
      ),
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("player online total")

    val data = root.obj("data") ?: return null
    return data.string("total")
      .ifBlank { data.string("count") }
      .takeIf { count -> count.isNotBlank() }
  }

  suspend fun getVideoshot(bvid: String, cid: Long): VideoshotData? {
    return videoshotRepository.getVideoshot(bvid = bvid, cid = cid)
  }

  suspend fun getVideoshotImageBytes(url: String): ByteArray? {
    return videoshotRepository.getVideoshotImageBytes(url)
  }

  suspend fun getDanmaku(cid: Long): List<DanmakuEntry> {
    return danmakuRepository.getDanmaku(cid)
  }

  suspend fun getComments(aid: Long): List<PlayerComment> {
    return commentRepository.getComments(aid)
  }

  suspend fun getAirJumpSegments(bvid: String, cid: Long): List<AirJumpSegment> {
    val serverUrl = appSettingsStore.settings.first().airJumpServerUrl
    return AirJumpRepository(apiClient, serverUrl).getAirJumpSegments(bvid, cid)
  }

  suspend fun getSavedProgress(bvid: String, cid: Long): PlaybackProgress? {
    return progressStore.getProgress(bvid = bvid, cid = cid)
  }

  suspend fun getLatestSavedProgress(bvid: String): PlaybackProgress? {
    return progressStore.getLatestProgress(bvid = bvid)
  }

  suspend fun saveProgress(
    bvid: String,
    cid: Long,
    positionMs: Long,
    durationMs: Long,
  ) {
    progressStore.saveProgress(
      bvid = bvid,
      cid = cid,
      positionMs = positionMs,
      durationMs = durationMs,
    )
  }

  suspend fun reportProgress(
    bvid: String,
    cid: Long,
    progressSeconds: Int,
  ): Boolean {
    if (bvid.isBlank() || cid <= 0L) return false
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    if (sessData.isNullOrBlank() || biliJct.isNullOrBlank()) return false

    return runCatching {
      val root = apiClient.postJson(
        url = BiliApiEndpoints.PlayerHeartbeat,
        params = mapOf(
          "bvid" to bvid,
          "cid" to cid.toString(),
          "played_time" to progressSeconds.toString(),
          "real_played_time" to progressSeconds.toString(),
          "start_ts" to (System.currentTimeMillis() / 1000L).toString(),
          "csrf" to biliJct,
        ),
        sessData = sessData,
        biliJct = biliJct,
      ).rootObject()
      root.requireBiliCodeOk("player heartbeat")
      true
    }.getOrDefault(false)
  }

  private fun parsePlaybackInfo(
    request: PlaybackRequest,
    headers: BiliPlaybackHeaders,
    data: JsonObject,
    requestedQualityId: Int,
    codecPreference: PlaybackCodecPreference,
    codecCapability: CodecCapability,
  ): PlaybackInfo {
    val dash = data.obj("dash")
    logDashInventory(dash)
    val mainVideoTracks = (dash?.get("video") as? JsonArray)
      ?.mapNotNull { it.asObjectOrNull()?.toPlaybackTrack() }
      .orEmpty()
      .filter { track -> track.baseUrl.isNotBlank() }
    // 杜比世界正片轨挂在 dash.dolby.video 下（codecs=dvh1.xx，实为 HEVC 容器 DV），
    // B 站的 dash.video 只给到 HDR/SDR 档；不并进来就永远选不到 126 档。
    val dolbyVideoTracks = (dash?.get("dolby")?.asObjectOrNull()?.get("video") as? JsonArray)
      ?.mapNotNull { it.asObjectOrNull()?.toPlaybackTrack() }
      .orEmpty()
      .filter { track -> track.baseUrl.isNotBlank() }
    val videoTracks = (mainVideoTracks + dolbyVideoTracks)
      .distinctBy { track -> "${track.id}|${track.codecs}|${track.width}x${track.height}" }
    if (dolbyVideoTracks.isNotEmpty()) {
      Log.i(PlaybackLogTag, "dolby video tracks merged=${dolbyVideoTracks.size}")
    }
    val audioTracks = (dash?.get("audio") as? JsonArray)
      ?.mapNotNull { it.asObjectOrNull()?.toPlaybackTrack() }
      .orEmpty()
      .filter { track -> track.baseUrl.isNotBlank() }
    val qualities = parseQualities(data)
    val selectedQuality = qualities.firstOrNull { quality -> quality.id == data.int("quality") }
      ?: qualities.firstOrNull()
      ?: PlaybackQuality(id = data.int("quality"), description = data.int("quality").toString())
    // 硬解分辨率上限过滤：8K 轨在只到 4K 的解码器上必然解不了，提前剔掉，
    // 否则会先挑 8K、解码失败后再逐级回退（实测 8K AV1 → 8K HEVC → 4K AVC 连崩两次）。
    val videoTracksWithinCapability = videoTracks.filter { track ->
      codecCapability.isResolutionSupported(track.mimeType, track.width, track.height, track.frameRate)
    }.ifEmpty { videoTracks }
    if (videoTracksWithinCapability.size != videoTracks.size) {
      Log.i(
        PlaybackLogTag,
        "capability filter: " + videoTracks.size + " -> " + videoTracksWithinCapability.size +
          " 剔除超限 " + videoTracks.filterNot { it in videoTracksWithinCapability }
            .joinToString { "${it.id}:${it.width}x${it.height}:${it.codecLabel()}" },
      )
    }
    val acceptedVideoTracks = videoTracksWithinCapability.filter { track ->
      track.isPlayable(codecPreference = codecPreference, capability = codecCapability)
    }.ifEmpty {
      videoTracksWithinCapability.filter { track -> track.isPlayable(codecPreference = PlaybackCodecPreference.Auto, capability = codecCapability) }
    }.ifEmpty {
      videoTracksWithinCapability
    }
    // media3 会自己挑一条它能解的轨，所以这里先把顺序定死：它取第一条。
    // 口径（2026-12-20 晚）：
    // ① 请求档位（用户手选的画质）对应的轨排最前，保证手动选档真的生效；
    // ② 其余按动态范围分级——杜比视界 → HDR → SDR；
    // ③ 同档内按编码偏好 AV1 → H.265 → H.264，再按分辨率/码率降序。
    // 候选必须已过硬件能力闸门（尺寸×帧率；DV 轨还需要 video/dolby-vision 硬解）。
    val candidates = acceptedVideoTracks
      .filter { track -> !track.isDolbyVision || codecCapability.supportsDolbyVision }
      .ifEmpty { acceptedVideoTracks }
    Log.i(
      PlaybackLogTag,
      "playurl qn requested=$requestedQualityId dataQuality=${data.int("quality")} " +
        "qualities=" + qualities.joinToString { "${it.id}:${it.description}" },
    )
    val requestedTracks = candidates.filter { track -> track.id == requestedQualityId }
    val otherTracks = candidates.filter { track -> track.id != requestedQualityId }
    val selectedQualityTracks = if (requestedTracks.isEmpty()) {
      candidates.sortedWith(videoTrackComparator())
    } else {
      requestedTracks.sortedWith(videoTrackComparator()) + otherTracks.sortedWith(videoTrackComparator())
    }
    val leadTrack = selectedQualityTracks.firstOrNull()
    // 界面上的档位要反映真正在播的那条轨（服务端 return 的最高档常被能力闸门剔掉，
    // 之前就出现过实际播 4K AV1、界面却写"超高清 8K(AV1)"）。
    val effectiveQuality = leadTrack?.let { first ->
      qualities.firstOrNull { quality -> quality.id == first.id }
    } ?: selectedQuality
    Log.i(
      PlaybackLogTag,
      "playurl selected=" + (leadTrack?.let { "${it.id}:${it.width}x${it.height}:${it.codecLabel()}:dr=${it.dynamicRangeTier()}" } ?: "-") +
        " target=" + (leadTrack?.codecLabel() ?: "-") +
        " tracks=" + selectedQualityTracks.joinToString { track ->
          "${track.id}:${track.width}x${track.height}:${track.codecLabel()}:${track.frameRate}@${track.hostLabel()}"
        },
    )

    return PlaybackInfo(
      bvid = request.bvid,
      cid = request.cid,
      title = request.title,
      durationMs = (dash?.long("duration") ?: 0L) * 1000L,
      qualities = qualities,
      selectedQuality = effectiveQuality,
      videoTracks = selectedQualityTracks,
      audioTracks = audioTracks
        // 4K 稿件常带 FLAC / E-AC3 高码率音轨，电视上多数只能软解，会拖垮 4K 硬解。
        // 这里固定 AAC 优先，只有整条流里没有 AAC 时才退回其它编码。
        .sortedWith(
          compareBy<PlaybackTrack> { if (it.isAac) 0 else 1 }
            .thenByDescending(PlaybackTrack::bandwidth),
        )
        .also { ordered ->
          Log.i(
            PlaybackLogTag,
            "playurl audio=" + ordered.joinToString { track ->
              "${track.id}:${track.codecs.ifBlank { track.mimeType }}:${track.bandwidth / 1000}k:aac=${track.isAac}"
            },
          )
        },
      headers = headers,
    )
  }

  /** 全量轨道清点：用来判定服务端到底给了哪些编码/档位（HDR、杜比世界排查用）。 */
  private fun logDashInventory(dash: JsonObject?) {
    if (dash == null) {
      Log.i(PlaybackLogTag, "dash inventory: dash 节点缺失")
      return
    }
    fun trackLine(element: JsonElement): String {
      val o = element.asObjectOrNull() ?: return "?"
      return "id=${o.int("id")} codecid=${o.int("codecid")} " +
        "${o.int("width")}x${o.int("height")} bw=${o.int("bandwidth")} codecs=${o.string("codecs")}"
    }
    val video = (dash.get("video") as? JsonArray)?.map(::trackLine).orEmpty()
    Log.i(PlaybackLogTag, "dash.video n=${video.size} :: " + video.joinToString(" | "))
    val dolby = dash.obj("dolby")
    if (dolby == null) {
      Log.i(PlaybackLogTag, "dash.dolby 缺失")
    } else {
      val dolbyVideo = (dolby.get("video") as? JsonArray)?.map(::trackLine).orEmpty()
      val dolbyAudio = (dolby.get("audio") as? JsonArray)?.map(::trackLine).orEmpty()
      Log.i(
        PlaybackLogTag,
        "dash.dolby type=${dolby.int("type")} video n=${dolbyVideo.size} :: " +
          dolbyVideo.joinToString(" | ") + " || audio n=${dolbyAudio.size}",
      )
    }
  }

  private fun JsonObject.toPlaybackTrack(): PlaybackTrack {
    val rawCodecs = string("codecs")
    val rawMime = string("mimeType").ifBlank { string("mime_type") }
    val primary = string("baseUrl").ifBlank { string("base_url") }
    val backups = ((this["backupUrl"] ?: this["backup_url"]) as? JsonArray)
      ?.mapNotNull { element -> element.toString().trim('"').takeIf(String::isNotBlank) }
      .orEmpty()
    val ordered = orderCandidates(primary, backups)
    return PlaybackTrack(
      id = int("id"),
      baseUrl = ordered.first(),
      backupUrls = ordered.drop(1),
      bandwidth = int("bandwidth"),
      codecs = rawCodecs,
      width = int("width"),
      height = int("height"),
      mimeType = resolveVideoMime(rawMime, rawCodecs),
      segmentBase = PlaybackSegmentBase(
        initializationRange = obj("SegmentBase")?.rangeString("Initialization")
          ?: obj("segment_base")?.rangeString("initialization")
          ?: "0-0",
        indexRange = obj("SegmentBase")?.string("indexRange")
          ?: obj("segment_base")?.string("index_range")
          ?: "0-0",
      ),
      frameRate = frameRateValue(),
    )
  }

  /**
   * 读片源帧率。B 站 dash 的 frameRate 常见是分数串（如 `16000/672`），也可能是 `30` 或数字。
   * 解析不出来就返回 0，MPD 里不写 frameRate，行为与旧版一致。
   */
  private fun JsonObject.frameRateValue(): Float {
    val raw = string("frameRate").ifBlank { string("frame_rate") }.trim()
    if (raw.isBlank()) return 0f
    val slash = raw.indexOf('/')
    if (slash > 0) {
      val numerator = raw.substring(0, slash).trim().toFloatOrNull()
      val denominator = raw.substring(slash + 1).trim().toFloatOrNull()
      return if (numerator != null && denominator != null && denominator != 0f) {
        numerator / denominator
      } else {
        0f
      }
    }
    return raw.toFloatOrNull() ?: 0f
  }

  /** B 站 DASH 的 mimeType 常是容器级 video/mp4，真正编码在 codecs 串；按 codecs 解析具体 MIME。 */
  private fun resolveVideoMime(rawMime: String, codecs: String): String {
    val c = codecs.lowercase()
    return when {
      c.startsWith("avc1") || c.startsWith("avc3") -> "video/avc"
      c.startsWith("hvc1") || c.startsWith("hev1") -> "video/hevc"
      c.startsWith("av01") -> "video/av01"
      c.startsWith("dvh1") || c.startsWith("dvhe") -> "video/dolby-vision"
      else -> rawMime
    }
  }

  /** 候选 CDN 去重并排序：官方 UPOS 镜像优先，edge.mountaintoys.cn / mcdn:8082 这类中继垫底。 */
  private fun orderCandidates(primary: String, backups: List<String>): List<String> {
    val seen = LinkedHashSet<String>()
    if (primary.isNotBlank()) seen.add(primary)
    backups.forEach { if (it.isNotBlank()) seen.add(it) }
    return seen.sortedBy { scoreCandidate(it) }
  }

  private fun scoreCandidate(url: String): Int {
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return 2
    val host = (uri.host ?: "").lowercase()
    return when {
      host.contains("upos-sz") || host.endsWith(".bilivideo.com") -> 0
      host.contains("mountaintoys") || host.contains("mcdn") || uri.port == 8082 -> 1
      else -> 2
    }
  }

  private fun JsonObject.rangeString(name: String): String? {
    return string(name).ifBlank {
      obj(name)?.string("range").orEmpty()
    }.takeIf { value -> value.isNotBlank() }
  }

  private fun parseQualities(data: JsonObject): List<PlaybackQuality> {
    val ids = (data["accept_quality"] as? JsonArray)
      ?.mapNotNull { element -> element.toString().toIntOrNull() }
      .orEmpty()
    val descriptions = (data["accept_description"] as? JsonArray)
      ?.map { element -> element.asString() }
      .orEmpty()

    return ids.mapIndexed { index, id ->
      PlaybackQuality(
        id = id,
        description = descriptions.getOrNull(index).orEmpty().ifBlank { id.toString() },
      )
    }
  }

  private fun JsonElement.asString(): String {
    return (this as? JsonPrimitive)?.contentOrNull ?: toString().trim('"')
  }

  private fun PlaybackTrack.isPlayable(
    codecPreference: PlaybackCodecPreference,
    capability: CodecCapability,
  ): Boolean {
    when (codecPreference) {
      PlaybackCodecPreference.H264 -> return isH264
      PlaybackCodecPreference.H265 -> return isH265
      PlaybackCodecPreference.Av1 -> return isAv1
      PlaybackCodecPreference.Auto -> Unit
    }
    return when {
      isDolbyVision -> capability.supportsDolbyVision
      isAv1 -> capability.supportsAv1
      isH265 -> capability.supportsH265
      isH264 -> capability.supportsH264
      else -> true
    }
  }

  /**
   * 选流排序：动态范围分级优先（杜比视界 2 / HDR 1 / SDR 0），同档内编码偏好
   * AV1 3 → H.265 2 → H.264 1，再按分辨率、码率降序。第一条就是实际播放的轨。
   */
  private fun videoTrackComparator(): Comparator<PlaybackTrack> {
    return compareByDescending<PlaybackTrack> { track ->
      track.dynamicRangeTier()
    }.thenByDescending { track ->
      track.codecRank()
    }.thenByDescending { track ->
      track.height
    }.thenByDescending { track ->
      track.bandwidth
    }
  }

  private fun PlaybackTrack.dynamicRangeTier(): Int = when {
    isDolbyVision -> 2
    isHdrQuality -> 1
    else -> 0
  }

  private fun PlaybackTrack.codecRank(): Int = when {
    isDolbyVision -> 2
    isAv1 -> 3
    isH265 -> 2
    isH264 -> 1
    else -> 0
  }

  private fun PlaybackTrack.codecLabel(): String {
    return when {
      isDolbyVision -> "DV"
      isAv1 -> "AV1"
      isH265 -> "H.265"
      isH264 -> "H.264"
      else -> codecs
    }
  }

  private fun PlaybackTrack.hostLabel(): String {
    val primary = runCatching { java.net.URI(baseUrl).host }.getOrNull() ?: "?"
    val backups = backupUrls.size
    return if (backups > 0) "$primary(+${backups})" else primary
  }

  private fun buildFnval(codecPreference: PlaybackCodecPreference, codecCapability: CodecCapability): Int = FnvalDashAll

  private companion object {
    // 与 MyTVB VideoPlayerStreamResolver.buildFnval 对齐：DASH + HEVC + AV1 全套档位
    const val FnvalDashAll = 4048
    const val PlaybackLogTag = "BiliTVNative:Playback"
  }
}
