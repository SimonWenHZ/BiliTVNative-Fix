package com.kirin.bilitv.ui.player

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kirin.bilitv.core.player.PlaybackCodecPreference
import com.kirin.bilitv.core.player.PlaybackInfo
import com.kirin.bilitv.core.player.PlaybackQuality
import com.kirin.bilitv.core.player.PlaybackQualityPreference
import com.kirin.bilitv.core.player.PlaybackRepository
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.PlaybackTrack
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import kotlinx.coroutines.CancellationException

internal data class PlayerLoadViewState(
  val activeRequest: PlaybackRequest,
  val displayRequest: PlaybackRequest,
  val screenState: PlayerScreenState,
  val metadata: PlaybackVideoMetadata?,
  val selectedQuality: PlaybackQuality?,
  val retryToken: Long,
)

internal sealed interface PlayerScreenState {
  data object Loading : PlayerScreenState
  data class Ready(
    val info: PlaybackInfo,
    val startPositionMs: Long,
  ) : PlayerScreenState
  data class Failed(val message: String) : PlayerScreenState
}

internal class PlayerLoadStateHolder(
  initialRequest: PlaybackRequest,
  private val playbackRepository: PlaybackRepository,
) {
  var viewState by mutableStateOf(
    PlayerLoadViewState(
      activeRequest = initialRequest,
      displayRequest = initialRequest,
      screenState = PlayerScreenState.Loading,
      metadata = null,
      selectedQuality = null,
      retryToken = 0L,
    ),
  )
    private set

  /** 编码失败自动回退：被强制使用的编码；null 表示沿用用户偏好。 */
  private var forcedCodec: PlaybackCodecPreference? = null
  /** 当前被强制使用的编码（只读），供日志打点。 */
  val currentForcedCodec: PlaybackCodecPreference? get() = forcedCodec
  /** 已沿编码回退链降级到第几级；-1 表示尚未回退。 */
  private var codecFallbackStep = -1
  private var fallbackStartPositionMs = 0L

  /** 编码失败回退链：自动模式按 AV1 → H.265 → H.264 往下退。 */
  private val codecFallbackChain = listOf(
    PlaybackCodecPreference.H265,
    PlaybackCodecPreference.H264,
  )

  /** 解码失败逐级降清晰度：最近一次可用清晰度列表，以及已降级的档位数。 */
  private var lastQualities: List<PlaybackQuality> = emptyList()
  private var qualityDowngradeStep = 0

  /** 最近一次成功加载的有序视频轨道（编码优先、分辨率/码率降序），供按实际档位降级。 */
  private var availableTracks: List<PlaybackTrack> = emptyList()

  /** 新视频/主动切换清晰度时，允许重新做一次编码回退与清晰度降级。 */
  private fun resetCodecFallback() {
    forcedCodec = null
    codecFallbackStep = -1
    fallbackStartPositionMs = 0L
    lastQualities = emptyList()
    qualityDowngradeStep = 0
    availableTracks = emptyList()
  }

  /**
   * 源/解码错误时沿编码链回退：AV1 解不了退 H.265，再退 H.264。
   * 自动模式才回退；返回 true 表示已安排回退并重试。
   *
   * [failedCodecs] 传刚失败那条轨的 codecs 串（如 `av01.0.00M.10...`），用来跳过"当前就在
   * 这个编码上失败"的一级，避免原地重试同一编码浪费一次重载。
   */
  fun requestCodecFallback(
    currentPositionMs: Long,
    requestedPreference: PlaybackCodecPreference,
    failedCodecs: String? = null,
  ): Boolean {
    // 显式锁定的编码不自动切换。
    if (requestedPreference != PlaybackCodecPreference.Auto) return false
    while (true) {
      val nextStep = codecFallbackStep + 1
      if (nextStep >= codecFallbackChain.size) return false
      codecFallbackStep = nextStep
      val candidate = codecFallbackChain[nextStep]
      if (candidate.matchesCodecs(failedCodecs)) continue
      forcedCodec = candidate
      fallbackStartPositionMs = currentPositionMs.coerceAtLeast(0L)
      viewState = viewState.copy(
        screenState = PlayerScreenState.Loading,
        retryToken = viewState.retryToken + 1L,
      )
      return true
    }
  }

  private fun PlaybackCodecPreference.matchesCodecs(codecs: String?): Boolean {
    val text = codecs?.lowercase().orEmpty()
    if (text.isBlank()) return false
    return when (this) {
      PlaybackCodecPreference.Av1 -> text.contains("av01")
      PlaybackCodecPreference.H265 -> text.contains("hev") || text.contains("hvc")
      PlaybackCodecPreference.H264 -> text.contains("avc")
      PlaybackCodecPreference.Auto -> false
    }
  }

  /**
   * 解码失败后按实际轨道列表降一档（高→低）。返回降级后的清晰度；已是最低档时返回 null。
   * 依据有序视频轨道的实际分辨率/码率选下一档，而不是 qn 档位顺序，避免在同一不可解档位空转重试。
   * 保留当前播放位置，编码回退状态不重置。
   */
  fun requestQualityDowngrade(currentPositionMs: Long): PlaybackQuality? {
    if (availableTracks.isEmpty()) return null
    val currentId = viewState.selectedQuality?.id ?: availableTracks.firstOrNull()?.id ?: return null
    val currentIndex = availableTracks.indexOfFirst { it.id == currentId }
    val currentTrack = availableTracks.getOrNull(currentIndex)
    val candidates = if (currentIndex >= 0) availableTracks.drop(currentIndex + 1) else availableTracks
    val next = candidates.firstOrNull { track ->
      currentTrack == null || track.width < currentTrack.width || track.height < currentTrack.height
    } ?: candidates.firstOrNull() ?: return null
    qualityDowngradeStep++
    fallbackStartPositionMs = currentPositionMs.coerceAtLeast(0L)
    val description = lastQualities.firstOrNull { it.id == next.id }?.description
      ?: "${next.width}x${next.height}"
    val nextQuality = PlaybackQuality(id = next.id, description = description)
    viewState = viewState.copy(
      activeRequest = viewState.activeRequest.copy(
        preferredQualityId = next.id,
        startPositionMs = fallbackStartPositionMs,
      ),
      selectedQuality = nextQuality,
      screenState = PlayerScreenState.Loading,
      retryToken = viewState.retryToken + 1,
    )
    return nextQuality
  }

  suspend fun load(
    codecPreference: PlaybackCodecPreference,
    qualityPreference: PlaybackQualityPreference,
    missingCidMessage: String,
    emptyTracksMessage: String,
  ): PlayerScreenState.Ready? {
    val loadRequest = viewState.activeRequest
    viewState = viewState.copy(screenState = PlayerScreenState.Loading)
    return try {
      val videoMetadata = fetchVideoMetadata(loadRequest)
      if (viewState.activeRequest != loadRequest) return null
      viewState = viewState.copy(metadata = videoMetadata)

      var effectiveRequest = loadRequest.withNextHistoryEpisodeIfNeeded(videoMetadata)
      if (effectiveRequest.canUseLatestSavedProgress()) {
        val latestSavedProgress = playbackRepository.getLatestSavedProgress(effectiveRequest.bvid)
        val latestSavedCid = latestSavedProgress?.cid?.takeIf { savedCid ->
          savedCid > 0L && videoMetadata.hasEpisodeCid(savedCid)
        }
        if (latestSavedCid != null) {
          effectiveRequest = effectiveRequest.copy(cid = latestSavedCid)
        }
      }

      // 传入的 cid 可能是搜索/历史里残留的旧分P（稿件被重新上传后旧 cid 已失效）；
      // 只在它仍属于当前稿件分P 时采用，否则回退到 metadata 给出的当前有效 cid。
      val requestCid = effectiveRequest.cid
      val cid = when {
        requestCid > 0L && videoMetadata.hasEpisodeCid(requestCid) -> requestCid
        else -> videoMetadata?.cid?.takeIf { it > 0L }
          ?: playbackRepository.resolveCid(effectiveRequest.bvid)
      }
      if (cid <= 0L) {
        fail(missingCidMessage)
        return null
      }

      val resolvedRequest = effectiveRequest.withResolvedMetadata(
        metadata = videoMetadata,
        cid = cid,
      )
      if (viewState.activeRequest != loadRequest) return null
      viewState = viewState.copy(displayRequest = resolvedRequest)

      val effectiveCodec = forcedCodec ?: codecPreference
      val info = playbackRepository.getPlaybackInfo(
        request = resolvedRequest,
        codecPreference = effectiveCodec,
        qualityPreference = qualityPreference,
      )
      if (info.videoTracks.isEmpty() || info.audioTracks.isEmpty()) {
        fail(emptyTracksMessage)
        return null
      }

      val requestedStartPositionMs = when {
        forcedCodec != null -> fallbackStartPositionMs
        resolvedRequest.preferredQualityId != null || resolvedRequest.forceStartPosition ->
          resolvedRequest.startPositionMs
        else -> playbackRepository.getSavedProgress(info.bvid, info.cid)?.positionMs
          ?: resolvedRequest.startPositionMs
      }
      val readyState = PlayerScreenState.Ready(
        info = info,
        startPositionMs = requestedStartPositionMs,
      )
      lastQualities = info.qualities
      availableTracks = info.videoTracks
      if (viewState.activeRequest == loadRequest) {
        viewState = viewState.copy(
          screenState = readyState,
          selectedQuality = info.selectedQuality,
        )
      }
      readyState
    } catch (error: CancellationException) {
      throw error
    } catch (error: Exception) {
      fail(error.message.orEmpty())
      null
    }
  }

  fun retry() {
    viewState = viewState.copy(
      screenState = PlayerScreenState.Loading,
      retryToken = viewState.retryToken + 1L,
    )
  }

  fun fail(message: String) {
    viewState = viewState.copy(screenState = PlayerScreenState.Failed(message))
  }

  fun startPlaybackRequest(nextRequest: PlaybackRequest, clearMetadata: Boolean) {
    resetCodecFallback()
    viewState = viewState.copy(
      activeRequest = nextRequest,
      displayRequest = nextRequest,
      screenState = PlayerScreenState.Loading,
      metadata = if (clearMetadata) null else viewState.metadata,
      selectedQuality = if (nextRequest.preferredQualityId == null) null else viewState.selectedQuality,
    )
  }

  fun selectQuality(quality: PlaybackQuality, startPositionMs: Long) {
    resetCodecFallback()
    viewState = viewState.copy(
      activeRequest = viewState.activeRequest.copy(
        startPositionMs = startPositionMs,
        preferredQualityId = quality.id,
      ),
      screenState = PlayerScreenState.Loading,
      selectedQuality = quality,
    )
  }

  suspend fun resolveDisplayMetadata(): PlaybackVideoMetadata? {
    viewState.metadata?.let { metadata -> return metadata }
    val request = viewState.displayRequest
    val videoMetadata = try {
      playbackRepository.getVideoMetadata(request)
    } catch (error: CancellationException) {
      throw error
    } catch (error: Exception) {
      Log.w(PlayerUpVideosLogTag, "metadata resolve failed bvid=${request.bvid}: ${error.toLogBrief()}")
      null
    } ?: return null
    if (viewState.displayRequest == request) {
      applyResolvedMetadata(videoMetadata)
    }
    return videoMetadata
  }

  private fun applyResolvedMetadata(videoMetadata: PlaybackVideoMetadata): PlaybackRequest {
    val resolved = viewState.displayRequest.withResolvedMetadata(
      metadata = videoMetadata,
      cid = viewState.displayRequest.cid.takeIf { it > 0L } ?: videoMetadata.cid,
    )
    viewState = viewState.copy(
      metadata = videoMetadata,
      displayRequest = resolved,
    )
    return resolved
  }

  private suspend fun fetchVideoMetadata(request: PlaybackRequest): PlaybackVideoMetadata? {
    return try {
      playbackRepository.getVideoMetadata(request)
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      null
    }
  }
}

private fun PlaybackRequest.withNextHistoryEpisodeIfNeeded(
  metadata: PlaybackVideoMetadata?,
): PlaybackRequest {
  if (!advanceToNextHistoryEpisode || metadata == null) return this
  val currentIndex = metadata.pages.indexOfFirst { episode ->
    (historyPage > 0 && episode.page == historyPage) || (cid > 0L && episode.cid == cid)
  }
  val nextEpisode = metadata.pages.getOrNull(currentIndex + 1) ?: return this
  return copy(
    cid = nextEpisode.cid,
    startPositionMs = 0L,
    forceStartPosition = true,
    historyPage = nextEpisode.page,
    advanceToNextHistoryEpisode = false,
  )
}

private fun PlaybackRequest.canUseLatestSavedProgress(): Boolean {
  return bvid.isNotBlank() && preferredQualityId == null && !forceStartPosition
}

private fun PlaybackVideoMetadata?.hasEpisodeCid(cid: Long): Boolean {
  if (cid <= 0L) return false
  if (this == null) return true
  return pages.isEmpty() || pages.any { episode -> episode.cid == cid }
}

private fun PlaybackRequest.withResolvedMetadata(
  metadata: PlaybackVideoMetadata?,
  cid: Long,
): PlaybackRequest {
  return copy(
    bvid = bvid.ifBlank { metadata?.bvid.orEmpty() },
    cid = cid,
    aid = aid.takeIf { it > 0L } ?: metadata?.aid ?: 0L,
    title = title.ifBlank { metadata?.title.orEmpty() },
    ownerName = ownerName.ifBlank { metadata?.ownerName.orEmpty() },
    ownerFace = ownerFace.ifBlank { metadata?.ownerFace.orEmpty() },
    ownerMid = ownerMid.takeIf { it > 0L } ?: metadata?.ownerMid ?: 0L,
    viewCount = viewCount.takeIf { it > 0 } ?: metadata?.viewCount ?: 0,
    danmakuCount = danmakuCount.takeIf { it > 0 } ?: metadata?.danmakuCount ?: 0,
    pubdate = pubdate.takeIf { it > 0L } ?: metadata?.pubdate ?: 0L,
  )
}

internal fun PlaybackTrack.codecLabel(): String {
  return codecs.codecLabelFromCodecs().orEmpty()
}

internal fun String.codecLabelFromCodecs(): String? {
  return when {
    contains("av01", ignoreCase = true) -> "AV1"
    contains("hev", ignoreCase = true) || contains("hvc", ignoreCase = true) -> "H.265"
    contains("avc", ignoreCase = true) -> "H.264"
    else -> null
  }
}
