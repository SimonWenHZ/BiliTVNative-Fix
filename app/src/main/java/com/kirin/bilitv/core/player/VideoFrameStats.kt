package com.kirin.bilitv.core.player

import java.util.Locale

/**
 * 渲染器逐帧 PTS 间隔统计，用来把"帧时序不均匀"和"真丢帧"分开。
 *
 * 背景：AV1 允许 `show_existing_frame` 与隐藏帧，MP4 里每个 sample 的显示时长要靠解析 OBU
 * 依赖关系还原。还原不准时，缓冲与上屏节奏看着仍是均匀的 33.3ms，但每帧停留时长不对，
 * 观感就是运动一耸一耸。只看 SurfaceFlinger 的 buffer 时间戳分辨不出这种情况，必须看
 * 渲染器自己处理掉的帧 PTS 序列。
 *
 * 判定口径：
 * - `dup`：相邻帧 PTS 间隔 ≤ 1ms（同一时间戳的重复帧）
 * - `big`：间隔 ≥ 45ms（跳过人一帧以上）
 * - `nonpos`：间隔 ≤ 0（乱序/时间戳回退）
 */
object VideoFrameStats {

  private var lastPtsUs = Long.MIN_VALUE
  private var count = 0
  private var sumDeltaUs = 0L
  private var maxDeltaUs = 0L
  private var minDeltaUs = Long.MAX_VALUE
  private var dupCount = 0
  private var bigCount = 0
  private var nonPositiveCount = 0

  private const val DuplicateThresholdUs = 1_000L
  private const val BigGapThresholdUs = 45_000L
  private const val SessionBoundaryUs = 5_000_000L

  @Synchronized
  fun onProcessedFrame(presentationTimeUs: Long) {
    if (presentationTimeUs <= 0L) return
    if (lastPtsUs != Long.MIN_VALUE) {
      val deltaUs = presentationTimeUs - lastPtsUs
      if (deltaUs > SessionBoundaryUs) {
        // 换片/拖动/重建解码器造成的断层，不算时序问题
      } else if (deltaUs <= 0L) {
        nonPositiveCount++
      } else {
        count++
        sumDeltaUs += deltaUs
        if (deltaUs > maxDeltaUs) maxDeltaUs = deltaUs
        if (deltaUs < minDeltaUs) minDeltaUs = deltaUs
        if (deltaUs <= DuplicateThresholdUs) dupCount++
        if (deltaUs >= BigGapThresholdUs) bigCount++
      }
    }
    lastPtsUs = presentationTimeUs
  }

  @Synchronized
  fun snapshotAndReset(): String {
    val text = if (count == 0) {
      "pts n=0"
    } else {
      String.format(
        Locale.US,
        "pts n=%d avg=%.1fms min=%.1fms max=%.1fms dup=%d big=%d nonpos=%d",
        count,
        sumDeltaUs.toDouble() / count / 1000.0,
        minDeltaUs / 1000.0,
        maxDeltaUs / 1000.0,
        dupCount,
        bigCount,
        nonPositiveCount,
      )
    }
    count = 0
    sumDeltaUs = 0L
    maxDeltaUs = 0L
    minDeltaUs = Long.MAX_VALUE
    dupCount = 0
    bigCount = 0
    nonPositiveCount = 0
    return text
  }

  @Synchronized
  fun resetAll() {
    lastPtsUs = Long.MIN_VALUE
    count = 0
    sumDeltaUs = 0L
    maxDeltaUs = 0L
    minDeltaUs = Long.MAX_VALUE
    dupCount = 0
    bigCount = 0
    nonPositiveCount = 0
  }
}
