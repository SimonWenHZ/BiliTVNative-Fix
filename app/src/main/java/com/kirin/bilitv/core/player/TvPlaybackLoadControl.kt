package com.kirin.bilitv.core.player

import androidx.media3.exoplayer.DefaultLoadControl

/**
 * 电视端缓冲策略（2026-12-20 对齐 MyTVB）。
 *
 * 旧配置 45s/120s + 时间优先 + 192MB，在 4K 下有两个问题：
 * 1. 时间优先让字节上限失效，按时间灌满的缓冲会把电视那点 Java heap 顶满，触发 GC 抖动；
 * 2. 起播要攒 2s、掉线后要等 6s，网络一抖就成一卡一卡的循环。
 *
 * 现在改成字节优先 + 12s/40s 水位、起播 1s、重缓冲 10s，并保留 12s 回看。10s 的重缓冲水位
 * 是故意设高的：吞吐均值够、瞬时不够的波动会被一次吸收掉，而不是"卡 2 秒播 3 秒"。
 */
fun createTvPlaybackLoadControl(): DefaultLoadControl {
  return DefaultLoadControl.Builder()
    .setBufferDurationsMs(
      MinBufferMs,
      MaxBufferMs,
      BufferForPlaybackMs,
      BufferForPlaybackAfterRebufferMs,
    )
    // 4K 单帧体积大，按时间算的缓冲很容易把内存打满触发 GC 抖动，这里给一个明确的字节上限。
    .setTargetBufferBytes(TargetBufferBytes)
    .setPrioritizeTimeOverSizeThresholds(false)
    .setBackBuffer(BackBufferMs, true)
    .build()
}

private const val MinBufferMs = 12_000
private const val MaxBufferMs = 40_000
private const val BufferForPlaybackMs = 1_000
private const val BufferForPlaybackAfterRebufferMs = 10_000
private const val BackBufferMs = 12_000
private const val TargetBufferBytes = 96 * 1024 * 1024
