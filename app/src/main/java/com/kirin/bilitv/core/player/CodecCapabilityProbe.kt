package com.kirin.bilitv.core.player

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import java.util.Locale

data class CodecCapability(
  val supportsH264: Boolean,
  val supportsH265: Boolean,
  val supportsAv1: Boolean,
  /** 是否有 video/dolby-vision 硬件解码器（杜比视界轨能否交给硬解）。 */
  val supportsDolbyVision: Boolean = false,
  /** mime -> 硬件解码器并集最大宽（0 表示未声明/不限）。 */
  val maxWidthByMime: Map<String, Int> = emptyMap(),
  /** mime -> 硬件解码器并集最大高（0 表示未声明/不限）。 */
  val maxHeightByMime: Map<String, Int> = emptyMap(),
  /** mime -> 该 mime 各硬件解码器声明的 VideoCapabilities，用于真实尺寸+帧率判定。 */
  val videoCapabilitiesByMime: Map<String, List<MediaCodecInfo.VideoCapabilities>> = emptyMap(),
) {
  fun supports(preference: PlaybackCodecPreference): Boolean {
    return when (preference) {
      PlaybackCodecPreference.Auto -> true
      PlaybackCodecPreference.H264 -> supportsH264
      PlaybackCodecPreference.H265 -> supportsH265
      PlaybackCodecPreference.Av1 -> supportsAv1
    }
  }

  /**
   * 判断该 mime 的硬件解码器能否解这个尺寸（带帧率判定）。
   *
   * 只看 `supportedWidths/Heights.upper` 不够：MTK 的 AV1 解码器在能力表里报得很宽，
   * 实际 8K 会直接 `VDEC_DEC_DECODE_HD_NOT_SUPPORT`（实测 7680x4320 起播即崩），
   * 所以这里用 `areSizeAndRateSupported` 逐条问解码器，问不到能力表才放行。
   */
  fun isResolutionSupported(
    mime: String,
    width: Int,
    height: Int,
    frameRate: Float = 0f,
  ): Boolean {
    if (width <= 0 || height <= 0) return true
    val capsList = videoCapabilitiesByMime[mime].orEmpty()
    if (capsList.isEmpty()) {
      val maxW = maxWidthByMime[mime] ?: return true
      val maxH = maxHeightByMime[mime] ?: return true
      if (maxW == 0 || maxH == 0) return true
      return width <= maxW && height <= maxH
    }
    val fps = frameRate.takeIf { it > 0f } ?: 30f
    fun sizeOk(candidateFps: Double): Boolean = capsList.any { caps ->
      runCatching { caps.areSizeAndRateSupported(width, height, candidateFps) }.getOrDefault(false)
    }
    if (sizeOk(fps.toDouble())) return true
    // 帧率判定失败时退一档问 30fps：60fps 轨在 30fps 档上可解（掉帧），但 8K 尺寸仍然为 false。
    return fps > 30f && sizeOk(30.0)
  }
}

class CodecCapabilityProbe {
  fun probe(): CodecCapability {
    val codecInfos = decoderCodecInfos()
    val mimeMaxW = mutableMapOf<String, Int>()
    val mimeMaxH = mutableMapOf<String, Int>()
    val videoCapsByMime = mutableMapOf<String, MutableList<MediaCodecInfo.VideoCapabilities>>()
    val mimes = mutableSetOf<String>()
    val detail = mutableListOf<String>()

    for (info in codecInfos) {
      for (type in info.supportedTypes) {
        val mime = type.lowercase(Locale.US)
        val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
        mimes.add(mime)
        val video = runCatching { caps.videoCapabilities }.getOrNull()
        val w = video?.supportedWidths?.upper ?: 0
        val h = video?.supportedHeights?.upper ?: 0
        if (video != null) {
          videoCapsByMime.getOrPut(mime) { mutableListOf() }.add(video)
        }
        mimeMaxW[mime] = maxOf(mimeMaxW[mime] ?: 0, w)
        mimeMaxH[mime] = maxOf(mimeMaxH[mime] ?: 0, h)
        val levels = capsProfileLevelCount(caps)
        val pl = capsProfileLevels(caps)
        detail += "$mime ${info.name} ${w}x${h} profileLevels=$levels pl=$pl"
      }
    }

    val capability = CodecCapability(
      supportsH264 = "video/avc" in mimes,
      supportsH265 = "video/hevc" in mimes,
      supportsAv1 = "video/av01" in mimes,
      supportsDolbyVision = "video/dolby-vision" in mimes,
      maxWidthByMime = mimeMaxW,
      maxHeightByMime = mimeMaxH,
      videoCapabilitiesByMime = videoCapsByMime,
    )
    Log.i(
      LogTag,
      "Hardware codecs h264=${capability.supportsH264} h265=${capability.supportsH265} " +
        "av1=${capability.supportsAv1} limits=" +
        mimeMaxW.keys.joinToString(",") { "$it:${mimeMaxW[it]}x${mimeMaxH[it]}" },
    )
    detail.forEach { Log.i(LogTag, "caps: $it") }
    return capability
  }

  private fun decoderCodecInfos(): List<MediaCodecInfo> {
    val codecInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.asSequence()
    } else {
      @Suppress("DEPRECATION")
      (0 until MediaCodecList.getCodecCount()).asSequence().map { index ->
        @Suppress("DEPRECATION")
        MediaCodecList.getCodecInfoAt(index)
      }
    }
    return codecInfos
      .filterNot(MediaCodecInfo::isEncoder)
      .filter(::isHardwareDecoderInfo)
      .toList()
  }

  private fun isHardwareDecoderInfo(info: MediaCodecInfo): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      return info.isHardwareAccelerated
    }
    val codecName = info.name.lowercase(Locale.US)
    return !codecName.startsWith("omx.google.") &&
      !codecName.startsWith("c2.android.") &&
      !codecName.startsWith("c2.google.") &&
      !codecName.contains("ffmpeg") &&
      !codecName.contains("software") &&
      !codecName.contains(".sw.")
  }

  private fun capsProfileLevelCount(caps: MediaCodecInfo.CodecCapabilities): Int =
    capsProfileLevels(caps).size

  private fun capsProfileLevels(caps: MediaCodecInfo.CodecCapabilities): List<Pair<Int, Int>> =
    runCatching {
      val arr = MediaCodecInfo.CodecCapabilities::class.java.getField("profileLevels")
        .get(caps) as? Array<*>
      arr?.mapNotNull { entry ->
        val profile = entry?.javaClass?.getField("profile")?.getInt(entry) ?: return@mapNotNull null
        val level = entry.javaClass.getField("level").getInt(entry)
        profile to level
      }.orEmpty()
    }.getOrDefault(emptyList())

  private companion object {
    const val LogTag = "BiliTVNative:Codec"
  }
}

