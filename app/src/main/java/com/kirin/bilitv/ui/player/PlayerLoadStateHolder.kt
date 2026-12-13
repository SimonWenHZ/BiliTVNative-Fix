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
  private var codecFallbackAttempted = false
  private var fallbackStartPositionMs = 0L

  /** 解码失败逐级降清晰度：最近一次可用清晰度列表，以及已降级的档位数。 */
  private var lastQualities: List<PlaybackQuality> = emptyList()
  private var qualityDowngradeStep = 0

  /** 新视频/主动切换清晰度时，允许重新做一次编码回退与清晰度降级。 */
  private fun resetCodecFallback() {
    forcedCodec = null
    codecFallbackAttempted = false
    fallbackStartPositionMs = 0L
    lastQualities = emptyList()
    qualityDowngradeStep = 0
  }

  /**
   * 源/解码错误时把编码强制切到 [PlaybackCodecPreference.H264]。
   * 同一视频只回退一次；返回 true 表示已安排回退并重试。
   */
  fun requestCodecFallback(
    currentPositionMs: Long,
    requestedPreference: PlaybackCodecPreference,
  ): Boolean {
    if (codecFallbackAttempted) return false
    if (requestedPreference == PlaybackCodecPreference.H264) return false
    if (forcedCodec == PlaybackCodecPreference.H264) return false
    forcedCodec = PlaybackCodecPreference.H264
    codecFallbackAttempted = true
    fallbackStartPositionMs = currentPositionMs.coerceAtLeast(0L)
    viewState = viewState.copy(
      screenState = PlayerScreenState.Loading,
      retryToken = viewState.retryToken + 1L,
    )
    return true
  }

  /**
   * 解码失败后把清晰度降一档（高→低）。返回降级后的清晰度；已是最低档时返回 null。
   * 保留当前播放位置，编码回退状态不重置。
   */
  fun requestQualityDowngrade(currentPositionMs: Long): PlaybackQuality? {
    val current = viewState.selectedQuality ?: lastQualities.firstOrNull() ?: return null
    val index = lastQualities.indexOfFirst { it.id == current.id }
    val next = lastQualities.getOrNull(index + 1) ?: return null
    qualityDowngradeStep++
    fallbackStartPositionMs = currentPositionMs.coerceAtLeast(0L)
    viewState = viewState.copy(
      activeRequest = viewState.activeRequest.copy(
        preferredQualityId = next.id,
        startPositionMs = fallbackStartPositionMs,
      ),
      selectedQuality = next,
      screenState = PlayerScreenState.Loading,
      retryToken = viewState.retryToken + 1,
    )
    return next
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
