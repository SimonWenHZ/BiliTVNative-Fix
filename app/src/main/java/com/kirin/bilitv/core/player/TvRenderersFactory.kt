package com.kirin.bilitv.core.player

import android.content.Context
import android.media.MediaCrypto
import android.os.Handler
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * 电视端渲染器工厂，对齐 MyTVB（v2.1.40）的四处口径：
 *
 * 1. 解码器降级：首选解码器初始化失败自动换下一个。
 * 2. 硬件解码器优先：默认 selector 只要 codec 名字里有 ".sw." 才判成软解，MTK 电视上
 *    某些 OMX.*.sw.decoder 命名不含 .sw.，会被当成硬解排到前面；显式按
 *    MediaCodecInfo.hardwareAccelerated 排序，硬解在前、软解兜底（fallback 已开）。
 * 3. 渲染器替换成 [FrameRateCapAwareVideoRenderer]：MTK 老平台 codec 常常在能力里只声明
 *    30fps 上限，media3 把片源 frameRate 原样塞进 MediaFormat["frame-rate"]，codec 就按声明
 *    值限速解码，观感是"均匀掉帧"。超过声明能力时剥掉这个提示。
 * 4. 音频 PCM 缓冲放到 750ms~2000ms：4K 硬解抢 DSP 时不再因为音频 underrun 拖慢视频。
 */
@OptIn(UnstableApi::class)
class TvRenderersFactory(context: Context) : DefaultRenderersFactory(context) {

  init {
    setEnableDecoderFallback(true)
    setMediaCodecSelector(HardwareFirstMediaCodecSelector)
  }

  /**
   * 片源帧率提示（fps，0 = 未知），播放页在 prepare 前写入。
   *
   * 2026-12-20 对拍 MyTVB：MyTVB 的 DASH MPD 每个 Representation 都带 frameRate，media3 解析
   * 后 Format.frameRate 一路传到解码器，于是它 configure 时会下发
   * MediaFormat["frame-rate"] 与 MediaFormat["operating-rate"]（后者由
   * MediaCodecVideoRenderer.getCodecOperatingRateV23 用 streamFormats 的 frameRate 算出）。
   * 我方改走 MP4 提取器后，moov 里的信息把 Format.frameRate 覆盖成 NO_VALUE（日志里
   * fps=-1.0 就是它），这两个键一个都不下发，MTK VDEC 少了按真实帧率做调度/丢帧判断的依据。
   * 这里用 playurl 已经给出的帧率（120 档 29.969）把同样的两个键补回去。
   */
  @Volatile
  var sourceFrameRateHint: Float = 0f

  override fun buildVideoRenderers(
    context: Context,
    extensionRendererMode: Int,
    mediaCodecSelector: MediaCodecSelector,
    enableDecoderFallback: Boolean,
    eventHandler: Handler,
    eventListener: VideoRendererEventListener,
    allowedVideoJoiningTimeMs: Long,
    out: ArrayList<Renderer>,
  ) {
    val renderer = FrameRateCapAwareVideoRenderer(
      MediaCodecVideoRenderer.Builder(context)
        .setMediaCodecSelector(mediaCodecSelector)
        .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
        .setEnableDecoderFallback(enableDecoderFallback)
        .setEventHandler(eventHandler)
        .setEventListener(eventListener)
        .setMaxDroppedFramesToNotify(MaxDroppedFramesToNotify)
        // AV1 允许 show_existing_frame / 隐藏帧，MP4 里每个 sample 的显示时长必须靠解析
        // AV1 OBU 依赖关系还原。不开这个开关时 media3 只按容器级时长推进，AV1 的帧停留
        // 时长会不准——节奏均匀但运动一耸一耸，正是 4K/1080P AV1 都卡、H.264/H.265 不卡
        // 的那类症状。H.264/H.265 没有这套结构，所以不受影响。
        .experimentalSetParseAv1SampleDependencies(true),
      frameRateHint = { sourceFrameRateHint },
    )
    out.add(renderer)
  }

  override fun buildAudioSink(
    context: Context,
    enableFloatOutput: Boolean,
    enableAudioTrackPlaybackParams: Boolean,
  ): AudioSink {
    return DefaultAudioSink.Builder(context)
      .setEnableFloatOutput(enableFloatOutput)
      .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
      .setAudioOutputProvider(
        AudioTrackAudioOutputProvider.Builder(context)
          .setAudioTrackBufferSizeProvider(
            DefaultAudioTrackBufferSizeProvider.Builder()
              .setMinPcmBufferDurationUs(MinPcmBufferDurationUs)
              .setMaxPcmBufferDurationUs(MaxPcmBufferDurationUs)
              .build()
          )
          .build()
      )
      .build()
  }

  /**
   * 硬解优先的解码器选择器。
   *
   * 排序只在 [MediaCodecUtil.getDecoderInfos] 给出的候选里做，不改变"该 mime 到底有没有解码器"
   * 的判定，因此不会把本机不支持的编码（例如没有 AV1 硬解的机型）凭空打开。
   */
  @OptIn(UnstableApi::class)
  private object HardwareFirstMediaCodecSelector : MediaCodecSelector {
    override fun getDecoderInfos(
      mimeType: String,
      requiresSecureDecoder: Boolean,
      requiresTunnelingDecoder: Boolean,
    ): List<MediaCodecInfo> {
      val decoders = MediaCodecUtil.getDecoderInfos(
        mimeType,
        requiresSecureDecoder,
        requiresTunnelingDecoder,
      )
      if (decoders.size <= 1) return decoders
      // sortedByDescending 是稳定排序：同为硬解时保持 media3 原有的优先顺序。
      return decoders.sortedByDescending { if (it.hardwareAccelerated) 1 else 0 }
    }
  }

  /**
   * 见 MyTVB `FrameRateCapAwareVideoRenderer`（对应 media3 issue #113 / 对拍 BT）。
   *
   * 只在"片源帧率 > codec 声明的上限"时动手，其它情况完全走原生实现。
   */
  @OptIn(UnstableApi::class)
  private class FrameRateCapAwareVideoRenderer(
    builder: MediaCodecVideoRenderer.Builder,
    private val frameRateHint: () -> Float,
  ) : MediaCodecVideoRenderer(builder) {

    /** 未知帧率时用 [frameRateHint] 补上，已知帧率原样保留。 */
    private fun withFrameRateHint(format: Format): Format {
      val hint = frameRateHint()
      if (hint <= 0f) return format
      val current = format.frameRate
      if (current > 0f) return format
      return format.buildUpon().setFrameRate(hint).build()
    }

    /**
     * 把片源帧率补进 streamFormats，让基类算出 operating-rate（29.969×倍速）。
     * 基类实现只看 streamFormats 的 frameRate，全是 NO_VALUE 时返回 UNSET，也就是不下发
     * MediaFormat["operating-rate"]。
     */
    override fun getCodecOperatingRateV23(
      targetPlaybackSpeed: Float,
      format: Format,
      streamFormats: Array<Format>,
    ): Float {
      val hint = frameRateHint()
      if (hint > 0f && streamFormats.none { it.frameRate > 0f }) {
        val patched = Array(streamFormats.size) { index ->
          streamFormats[index].buildUpon().setFrameRate(hint).build()
        }
        return super.getCodecOperatingRateV23(targetPlaybackSpeed, format, patched)
      }
      return super.getCodecOperatingRateV23(targetPlaybackSpeed, format, streamFormats)
    }

    override fun getMediaCodecConfiguration(
      codecInfo: MediaCodecInfo,
      format: Format,
      crypto: MediaCrypto?,
      operatingRate: Float,
    ): MediaCodecAdapter.Configuration {
      // 先补 frame-rate，再走原有的"超声明上限就剥掉"逻辑。
      val hinted = withFrameRateHint(format)
      val sourceFrameRate = hinted.frameRate
      if (sourceFrameRate > 0f) {
        val declaredUpper: Int? = try {
          codecInfo.capabilities?.videoCapabilities?.supportedFrameRates?.upper
        } catch (_: Throwable) {
          null
        }
        if (declaredUpper != null && declaredUpper.toFloat() < sourceFrameRate) {
          // 别把片源帧率当成 codec 配置项塞进去，否则 codec 会按声明上限自我限速。
          val sanitized = hinted.buildUpon().setFrameRate(Format.NO_VALUE.toFloat()).build()
          return super.getMediaCodecConfiguration(codecInfo, sanitized, crypto, operatingRate)
        }
      }
      if (hinted !== format) {
        Log.i(
          "BiliTVNative:Diag",
          "codec format: frame-rate=${hinted.frameRate} operating-rate=$operatingRate " +
            "codec=${codecInfo.name}",
        )
      }
      return super.getMediaCodecConfiguration(codecInfo, hinted, crypto, operatingRate)
    }

    /**
     * 每处理掉一帧就记一次 PTS，供 Diag 统计帧间隔（见 [VideoFrameStats]）。
     * 走 onProcessedOutputBuffer 而不是自己重写 processOutputBuffer，是为了不干扰
     * 基类的渲染/丢弃判定。
     */
    override fun onProcessedOutputBuffer(presentationTimeUs: Long) {
      super.onProcessedOutputBuffer(presentationTimeUs)
      VideoFrameStats.onProcessedFrame(presentationTimeUs)
    }
  }

  private companion object {
    private const val MinPcmBufferDurationUs = 750_000
    private const val MaxPcmBufferDurationUs = 2_000_000
    private const val MaxDroppedFramesToNotify = 50
  }
}
