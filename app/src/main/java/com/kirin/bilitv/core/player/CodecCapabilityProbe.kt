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
  /** mime -> 硬件解码器并集最大宽（0 表示未声明/不限）。 */
  val maxWidthByMime: Map<String, Int> = emptyMap(),
  /** mime -> 硬件解码器并集最大高（0 表示未声明/不限）。 */
  val maxHeightByMime: Map<String, Int> = emptyMap(),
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
   * 判断给定分辨率是否落在该 mime 硬件解码器的能力范围内。
   * 读不到能力表、或宽高未声明上限（0）时不过滤，交由运行时降级兜底。
   */
  fun isResolutionSupported(mime: String, width: Int, height: Int): Boolean {
    if (width <= 0 || height <= 0) return true
    val maxW = maxWidthByMime[mime] ?: return true
    val maxH = maxHeightByMime[mime] ?: return true
    if (maxW == 0 || maxH == 0) return true
    return width <= maxW && height <= maxH
  }
}

class CodecCapabilityProbe {
  fun probe(): CodecCapability {
    val codecInfos = decoderCodecInfos()
    val mimeMaxW = mutableMapOf<String, Int>()
    val mimeMaxH = mutableMapOf<String, Int>()
    val mimes = mutableSetOf<String>()
    val detail = mutableListOf<String>()

    for (info in codecInfos) {
      for (type in info.supportedTypes) {
        val mime = type.lowercase(Locale.US)
        val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
        mimes.add(mime)
        val w = capsIntField(caps, "maxWidth").coerceAtLeast(0)
        val h = capsIntField(caps, "maxHeight").coerceAtLeast(0)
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
      maxWidthByMime = mimeMaxW,
      maxHeightByMime = mimeMaxH,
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

  private fun capsIntField(caps: MediaCodecInfo.CodecCapabilities, name: String): Int =
    runCatching {
      MediaCodecInfo.CodecCapabilities::class.java.getField(name).getInt(caps)
    }.getOrDefault(0)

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
