package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.model.VideoSummary
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object VideoSummaryMappers {
  fun fromArchive(json: JsonObject): VideoSummary {
    val owner = json.obj("owner")
    val stat = json.obj("stat")
    return VideoSummary(
      bvid = json.string("bvid"),
      title = json.string("title"),
      pic = fixPicUrl(json.string("pic")),
      ownerName = owner?.string("name").orEmpty(),
      ownerFace = fixPicUrl(owner?.string("face").orEmpty()),
      ownerMid = owner?.long("mid") ?: 0L,
      view = BiliNumberParser.toInt(stat?.get("view")),
      danmaku = BiliNumberParser.toInt(stat?.get("danmaku")),
      duration = BiliNumberParser.parseDuration(json["duration"]),
      pubdate = json.long("pubdate"),
      badge = filterBadge(json.string("badge")),
    )
  }

  /**
   * 分区推荐流（region/feed/rcmd）稿件：作者在 author 字段，封面在 cover 字段。
   */
  fun fromRegionArchive(json: JsonObject): VideoSummary {
    val author = json.obj("author")
    val stat = json.obj("stat")
    return VideoSummary(
      bvid = json.string("bvid"),
      title = json.string("title"),
      pic = fixPicUrl(json.string("cover").ifBlank { json.string("pic") }),
      ownerName = author?.string("name").orEmpty(),
      ownerFace = fixPicUrl(author?.string("face").orEmpty()),
      ownerMid = author?.long("mid") ?: 0L,
      view = BiliNumberParser.toInt(stat?.get("view")),
      danmaku = BiliNumberParser.toInt(stat?.get("danmaku")),
      duration = BiliNumberParser.parseDuration(json["duration"]),
      pubdate = json.long("pubdate"),
      badge = filterBadge(json.string("badge")),
    )
  }

  /**
   * 番剧（PGC）卡片：season_id/episode_id 定位，无稿件 bvid；剧集与稿件映射在播放阶段解析。
   */
  fun fromPgcAnime(json: JsonObject): VideoSummary {
    val stat = json.obj("stat")
    val inline = json.obj("inline")
    val hover = json.obj("hover")
    val episodeId = json.long("episode_id").takeIf { it > 0L }
      ?: inline?.long("ep_id") ?: 0L
    val seasonId = json.long("season_id")
    val hoverTags = hover?.let { it["text"] }
    val tagText = (hoverTags as? kotlinx.serialization.json.JsonArray)
      ?.mapNotNull { it.toString().trim().trim('"') }
      ?.filter { it.isNotBlank() }
      ?.joinToString(" / ")
      .orEmpty()
    val badge = json.string("rating").takeIf { it.isNotBlank() }
      ?.let { "$it 分" }.orEmpty()
    return VideoSummary(
      bvid = "",
      title = json.string("title"),
      pic = fixPicUrl(json.string("cover")),
      ownerName = json.string("sub_title").ifBlank { tagText },
      ownerFace = "",
      ownerMid = 0L,
      view = BiliNumberParser.toInt(stat?.get("view")),
      danmaku = BiliNumberParser.toInt(stat?.get("danmaku")),
      duration = 0,
      pubdate = 0L,
      badge = filterBadge(badge),
      seasonId = seasonId,
      epId = episodeId,
    )
  }

  fun fromDynamicItem(json: JsonObject): VideoSummary? {
    if (json["visible"]?.jsonPrimitive?.booleanOrNull == false) {
      return null
    }

    val modules = json.obj("modules") ?: return null
    val dynamicModule = modules.obj("module_dynamic") ?: return null
    val major = dynamicModule.obj("major") ?: return null
    if (major.string("type") != "MAJOR_TYPE_ARCHIVE") {
      return null
    }

    val archive = major.obj("archive") ?: return null
    val author = modules.obj("module_author")
    val stat = archive.obj("stat")
    return VideoSummary(
      bvid = archive.string("bvid"),
      title = archive.string("title"),
      pic = fixPicUrl(archive.string("cover")),
      ownerName = author?.string("name").orEmpty(),
      ownerFace = fixPicUrl(author?.string("face").orEmpty()),
      ownerMid = author?.long("mid") ?: 0L,
      view = BiliNumberParser.toInt(stat?.get("play") ?: stat?.get("view")),
      danmaku = BiliNumberParser.toInt(stat?.get("danmaku")),
      duration = BiliNumberParser.parseDuration(archive["duration_text"]),
      pubdate = author?.long("pub_ts") ?: 0L,
      badge = filterBadge(archive.obj("badge")?.string("text").orEmpty()),
    )
  }

  fun fromHistory(json: JsonObject): VideoSummary {
    val history = json.obj("history")
    val cover = json.string("cover").ifBlank { json.string("pic") }
    val badge = json.string("badge")
    val business = history?.string("business").orEmpty()
    val isLive = json.int("live_status") == 1 ||
      business == "live" ||
      badge.contains("\u76f4\u64ad") ||
      badge == "\u672a\u5f00\u64ad"

    return VideoSummary(
      bvid = history?.string("bvid").orEmpty(),
      title = json.string("title"),
      pic = fixPicUrl(cover),
      ownerName = json.string("author_name"),
      ownerFace = fixPicUrl(json.string("author_face")),
      ownerMid = json.long("author_mid"),
      view = BiliNumberParser.toInt(json.obj("stat")?.get("view")),
      danmaku = BiliNumberParser.toInt(json.obj("stat")?.get("danmaku")),
      duration = BiliNumberParser.parseDuration(json["duration"]),
      pubdate = json.long("pubdate"),
      badge = filterBadge(badge),
      progress = json.int("progress"),
      viewAt = json.long("view_at"),
      cid = history?.long("cid")?.takeIf { it != 0L } ?: (history?.long("oid") ?: 0L),
      historyPage = history?.int("page") ?: 0,
      historyPart = history?.string("part").orEmpty(),
      historyVideos = json.int("videos"),
      isLive = isLive,
    )
  }

  fun fromSearch(json: JsonObject): VideoSummary {
    return VideoSummary(
      bvid = json.string("bvid"),
      title = stripHtmlTags(json.string("title")),
      pic = fixPicUrl(json.string("pic")),
      ownerName = json.string("author"),
      ownerFace = fixPicUrl(json.searchOwnerFace()),
      ownerMid = json.long("mid"),
      view = BiliNumberParser.toInt(json["play"]),
      danmaku = BiliNumberParser.toInt(json["danmaku"]),
      duration = BiliNumberParser.parseDuration(json["duration"]),
      pubdate = json.long("pubdate"),
      badge = filterBadge(json.string("badge")),
    )
  }

  fun fromSpace(json: JsonObject, ownerMid: Long): VideoSummary {
    val badgeTexts = (json["badges"] as? JsonArray)
      ?.mapNotNull { element -> element.asObjectOrNull()?.string("text")?.takeIf { it.isNotBlank() } }
      .orEmpty()
    val chargingExclusive = badgeTexts.any { it.contains(ChargingBadgeKeyword) }
    val cornerBadge = badgeTexts.firstOrNull { !it.contains(ChargingBadgeKeyword) }.orEmpty()
    return VideoSummary(
      bvid = json.string("bvid"),
      title = json.string("title"),
      pic = fixPicUrl(json.string("cover")),
      ownerName = json.string("author"),
      ownerFace = "",
      ownerMid = ownerMid,
      view = BiliNumberParser.toInt(json["play"]),
      danmaku = BiliNumberParser.toInt(json["danmaku"]),
      duration = json.int("duration"),
      pubdate = json.long("ctime"),
      badge = filterBadge(cornerBadge),
      chargingExclusive = chargingExclusive,
    )
  }

  private fun JsonObject.searchOwnerFace(): String {
    return string("upic")
      .ifBlank { string("face") }
      .ifBlank { string("avatar") }
      .ifBlank { obj("owner")?.string("face").orEmpty() }
  }

  private fun fixPicUrl(url: String): String {
    return when {
      url.startsWith("//") -> "https:$url"
      url.startsWith("http://") -> "https://${url.removePrefix("http://")}"
      else -> url
    }
  }

  private fun stripHtmlTags(text: String): String {
    return text.replace(HtmlTagRegex, "")
  }

  private fun filterBadge(badge: String): String {
    return if (badge == "\u6295\u7a3f\u89c6\u9891" || badge == "\u6295\u7a3f") "" else badge
  }

  private val HtmlTagRegex = Regex("<[^>]*>")
  private const val ChargingBadgeKeyword = "\u5145\u7535"
}
