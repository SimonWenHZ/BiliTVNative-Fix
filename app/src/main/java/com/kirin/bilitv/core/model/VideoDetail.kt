package com.kirin.bilitv.core.model

/** 视频详情页数据：稿件头部信息 + 标签 + 相关推荐视频。 */
data class VideoDetail(
  val bvid: String,
  val aid: Long,
  val title: String,
  val pic: String,
  val desc: String,
  val pubdate: Long,
  val durationSeconds: Int,
  val tname: String,
  val ownerMid: Long,
  val ownerName: String,
  val ownerFace: String,
  val fans: Int,
  val view: Int,
  val danmaku: Int,
  val reply: Int,
  val like: Int,
  val coin: Int,
  val favorite: Int,
  val share: Int,
  val tags: List<String>,
  val related: List<VideoSummary>,
)
