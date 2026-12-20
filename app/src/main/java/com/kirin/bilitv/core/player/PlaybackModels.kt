package com.kirin.bilitv.core.player

data class PlaybackRequest(
  val bvid: String,
  val cid: Long,
  val title: String,
  val startPositionMs: Long = 0L,
  val aid: Long = 0L,
  val ownerName: String = "",
  val ownerFace: String = "",
  val ownerMid: Long = 0L,
  val viewCount: Int = 0,
  val danmakuCount: Int = 0,
  val pubdate: Long = 0L,
  val preferredQualityId: Int? = null,
  val forceStartPosition: Boolean = false,
  val historyPage: Int = 0,
  val advanceToNextHistoryEpisode: Boolean = false,
  val seasonId: Long = 0L,
  val epId: Long = 0L,
) : java.io.Serializable

data class PlaybackInfo(
  val bvid: String,
  val cid: Long,
  val title: String,
  val durationMs: Long,
  val qualities: List<PlaybackQuality>,
  val selectedQuality: PlaybackQuality,
  val videoTracks: List<PlaybackTrack>,
  val audioTracks: List<PlaybackTrack>,
  val headers: BiliPlaybackHeaders,
)

data class PlaybackQuality(
  val id: Int,
  val description: String,
)

data class PlaybackVideoMetadata(
  val aid: Long,
  val bvid: String,
  val cid: Long,
  val title: String,
  val ownerName: String,
  val ownerFace: String,
  val ownerMid: Long,
  val viewCount: Int,
  val danmakuCount: Int,
  val pubdate: Long,
  val pages: List<PlaybackEpisode>,
)

data class PlaybackEpisode(
  val cid: Long,
  val page: Int,
  val title: String,
  val durationSeconds: Int,
  val bvid: String = "",
  val aid: Long = 0L,
)

data class PlaybackTrack(
  val id: Int,
  val baseUrl: String,
  val backupUrls: List<String>,
  val bandwidth: Int,
  val codecs: String,
  val width: Int,
  val height: Int,
  val mimeType: String,
  val segmentBase: PlaybackSegmentBase,
  /** 片源帧率；0 表示服务端没给。用于往 MPD 里写 frameRate（对齐 MyTVB）。 */
  val frameRate: Float = 0f,
) {
  val isH264: Boolean
    get() = codecs.contains("avc", ignoreCase = true)

  val isH265: Boolean
    get() = codecs.contains("hev", ignoreCase = true) || codecs.contains("hvc", ignoreCase = true)

  val isAv1: Boolean
    get() = codecs.contains("av01", ignoreCase = true)

  /** 杜比视界：mime 已解析成 video/dolby-vision，或 codecs 是 dvh1/dvhe/dav1 系。 */
  val isDolbyVision: Boolean
    get() = mimeType.contains("dolby-vision", ignoreCase = true) ||
      codecs.startsWith("dvh1", ignoreCase = true) ||
      codecs.startsWith("dvhe", ignoreCase = true) ||
      codecs.startsWith("dav1", ignoreCase = true)

  /**
   * 125=真彩 HDR、126=杜比视界档；B 站不给逐轨 HDR 标记，只能按档位判。
   * 126 档在没有 dvhe 实体轨时是 HDR10 的 HEVC（如 codecs=hvc1.2.4.H150.90），
   * 仍属于 HDR 家族，不能当 SDR 被 AV1 顶掉。
   */
  val isHdrQuality: Boolean
    get() = id == 125 || id == 126

  val isAac: Boolean
    get() = mimeType.contains("mp4a", ignoreCase = true) ||
      codecs.contains("mp4a", ignoreCase = true) ||
      codecs.contains("aac", ignoreCase = true) ||
      mimeType.contains("audio/mp4", ignoreCase = true)
}

data class PlaybackSegmentBase(
  val initializationRange: String,
  val indexRange: String,
)
