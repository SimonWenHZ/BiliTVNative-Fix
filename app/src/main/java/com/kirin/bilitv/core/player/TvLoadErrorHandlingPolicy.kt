package com.kirin.bilitv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.io.IOException

/**
 * 播放源的重试策略（2026-12-20）。
 *
 * media3 默认 [androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy] 只重试 3 次，
 * 间隔按 1s / 2s / 4s 递增。长视频（尤其 2 小时以上的 4K 直链）在家庭网络 + CDN 边缘节点上
 * 偶尔会碰到一次读超时或连接被重置，3 次重试在几秒内用光之后就上抛 TYPE_SOURCE 错误，
 * 播放器只能整条重建源，肉眼就是“卡一下再继续”。
 *
 * 这里改成密而长的重试：每次 500ms 递增（0.5s / 1s / 1.5s ...），最多 12 次，约 39 秒窗口，
 * 覆盖一次典型的 CDN 抖动；仍然失败才上抛，交给上层的编码回退 / 降清晰度链路。
 */
@OptIn(UnstableApi::class)
class TvLoadErrorHandlingPolicy(
  private val retryDelayMs: Long = DefaultRetryDelayMs,
  private val maxRetryCount: Int = DefaultMaxRetryCount,
) : LoadErrorHandlingPolicy {

  override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
    val errorCount = loadErrorInfo.errorCount
    if (errorCount > maxRetryCount) return C.TIME_UNSET
    if (loadErrorInfo.exception !is IOException) return C.TIME_UNSET
    return retryDelayMs * errorCount.coerceAtLeast(1)
  }

  override fun getMinimumLoadableRetryCount(dataType: Int): Int = maxRetryCount

  /** 不做"换 CDN / 换轨"这类回退选择，重试不吃就交给上层的编码回退 / 降清晰度链路。 */
  override fun getFallbackSelectionFor(
    fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
    loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo,
  ): LoadErrorHandlingPolicy.FallbackSelection? = null

  private companion object {
    const val DefaultRetryDelayMs = 500L
    const val DefaultMaxRetryCount = 12
  }
}
