package com.kirin.bilitv.core.player

import android.os.Build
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
    val videoTracks = (dash?.get("video") as? JsonArray)
      ?.mapNotNull { it.asObjectOrNull()?.toPlaybackTrack() }
      .orEmpty()
      .filter { track -> track.baseUrl.isNotBlank() }
    val audioTracks = (dash?.get("audio") as? JsonArray)
      ?.mapNotNull { it.asObjectOrNull()?.toPlaybackTrack() }
      .orEmpty()
      .filter { track -> track.baseUrl.isNotBlank() }
    val qualities = parseQualities(data)
    val selectedQuality = qualities.firstOrNull { quality -> quality.id == data.int("quality") }
      ?: qualities.firstOrNull()
      ?: PlaybackQuality(id = data.int("quality"), description = data.int("quality").toString())
    val acceptedVideoTracks = videoTracks.filter { track ->
      track.isPlayable(codecPreference = codecPreference, capability = codecCapability)
    }.ifEmpty {
      videoTracks.filter { track -> track.isPlayable(codecPreference = PlaybackCodecPreference.Auto, capability = codecCapability) }
    }.ifEmpty {
      videoTracks
    }
    // media3 的 DASH 选择器不会遵循我们清单里 Representation 的排序，会自行挑一个它认为
    // 可解的编码（实测仍落到 MTK 弱解的 AV1 4K 流）。这里在构建清单前就把编码收敛到我们
    // 选定的单一编码：MTK 电视优先 H.264，其余设备优先 H.265；显式偏好则锁定该编码。
    val mtkTv = isSuspectMtkTv()
    val targetOrder = when (codecPreference) {
      PlaybackCodecPreference.H264 -> listOf(ConcreteCodec.H264)
      PlaybackCodecPreference.H265 -> listOf(ConcreteCodec.H265)
      PlaybackCodecPreference.Av1 -> listOf(ConcreteCodec.Av1)
      PlaybackCodecPreference.Auto ->
        if (mtkTv) listOf(ConcreteCodec.H264, ConcreteCodec.H265, ConcreteCodec.Av1)
        else listOf(ConcreteCodec.H265, ConcreteCodec.H264, ConcreteCodec.Av1)
    }
    val codecGroups = acceptedVideoTracks.groupBy { it.concreteCodec() }
    val targetCodec = targetOrder.firstNotNullOfOrNull { codec ->
      codecGroups[codec]?.firstOrNull()?.let { codec }
    }
    val codecTracks = targetCodec?.let { codecGroups[it].orEmpty() }.orEmpty()
    val baseTracks = codecTracks.ifEmpty { acceptedVideoTracks }
    val selectedQualityTracks = baseTracks.filter { track -> track.id == selectedQuality.id }
      .ifEmpty { baseTracks }
      .sortedWith(videoTrackComparator(codecPreference, mtkTv))
    Log.i(
      PlaybackLogTag,
      "playurl qn requested=$requestedQualityId returned=${selectedQuality.id} target=$targetCodec tracks=" +
        selectedQualityTracks.joinToString { track ->
          "${track.id}:${track.width}x${track.height}:${track.codecLabel()}:${track.hostLabel()}"
        },
    )

    return PlaybackInfo(
      bvid = request.bvid,
      cid = request.cid,
      title = request.title,
      durationMs = (dash?.long("duration") ?: 0L) * 1000L,
      qualities = qualities,
      selectedQuality = selectedQuality,
      videoTracks = selectedQualityTracks,
      audioTracks = audioTracks.sortedByDescending(PlaybackTrack::bandwidth),
      headers = headers,
    )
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
    )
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

  private enum class ConcreteCodec { H264, H265, Av1, Other }

  private fun PlaybackTrack.concreteCodec(): ConcreteCodec = when {
    isAv1 -> ConcreteCodec.Av1
    isH265 -> ConcreteCodec.H265
    isH264 -> ConcreteCodec.H264
    else -> ConcreteCodec.Other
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
      isAv1 -> capability.supportsAv1
      isH265 -> capability.supportsH265
      isH264 -> capability.supportsH264
      else -> true
    }
  }

  private fun videoTrackComparator(
    codecPreference: PlaybackCodecPreference,
    mtkTv: Boolean,
  ): Comparator<PlaybackTrack> {
    return compareByDescending<PlaybackTrack> { track ->
      track.codecPriority(codecPreference, mtkTv)
    }.thenByDescending { track ->
      track.height
    }.thenByDescending { track ->
      track.bandwidth
    }
  }

  private fun PlaybackTrack.codecPriority(
    codecPreference: PlaybackCodecPreference,
    mtkTv: Boolean,
  ): Int {
    return when (codecPreference) {
      PlaybackCodecPreference.H264 -> if (isH264) 1 else 0
      PlaybackCodecPreference.H265 -> if (isH265) 1 else 0
      PlaybackCodecPreference.Av1 -> if (isAv1) 1 else 0
      // 保守的电视端自动排序：AV1 硬解垫底。MTK 电视 SoC 硬解 HEVC 存在花屏/掉帧类设备缺陷，
      // 优先 H.264；其余设备优先 HEVC。与 MyTVB VideoCodecSupport 口径对齐。
      PlaybackCodecPreference.Auto -> when {
        isAv1 -> 1
        isH265 -> if (mtkTv) 2 else 3
        isH264 -> if (mtkTv) 3 else 2
        else -> 0
      }
    }
  }

  /**
   * 疑似 MTK 电视芯片：ro.hardware / ro.board.platform / SOC 字段含 mediatek 或 mt#### 芯片命名。
   */
  private fun isSuspectMtkTv(): Boolean {
    val markers = buildString {
      append(Build.HARDWARE).append('|')
      append(Build.BOARD).append('|')
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        append(Build.SOC_MODEL).append('|')
        append(Build.SOC_MANUFACTURER)
      }
    }.lowercase()
    if (markers.contains("mediatek")) return true
    return Regex("(^|[| _\\-/])mt\\d{4}").containsMatchIn(markers)
  }

  private fun PlaybackTrack.codecLabel(): String {
    return when {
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
