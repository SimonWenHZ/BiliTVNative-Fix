package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.model.FollowedUp
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray

internal class UserFeedRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  suspend fun getDynamicFeed(offset: String = ""): DynamicFeedPage {
    val sessData = sessionStore.sessData.first()
    if (sessData.isNullOrBlank()) {
      return DynamicFeedPage(videos = emptyList(), offset = "", hasMore = false)
    }

    val root = apiClient.getJson(
      url = BiliApiEndpoints.DynamicFeed,
      params = buildMap {
        put("type", "all")
        put("timezone_offset", "-480")
        put("platform", "web")
        put("features", DynamicAllFeatures)
        put("web_location", DynamicWebLocation)
        put("page", "1")
        if (offset.isNotBlank()) {
          put("offset", offset)
        }
      },
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("dynamic feed")

    val data = root.obj("data") ?: return DynamicFeedPage(videos = emptyList(), offset = "", hasMore = false)
    val items = data["items"] as? JsonArray ?: return DynamicFeedPage(videos = emptyList(), offset = "", hasMore = false)
    val videos = items
      .mapNotNull { it.asObjectOrNull() }
      .mapNotNull(VideoSummaryMappers::fromDynamicItem)
      .filter { it.bvid.isNotBlank() }

    return DynamicFeedPage(
      videos = videos,
      offset = data.string("offset"),
      hasMore = data.boolean("has_more"),
    )
  }

  suspend fun getFollowedUpers(
    orderType: String? = FollowedUpOrderMostVisited,
    pageSize: Int = FollowedUpPageSize,
  ): List<FollowedUp> {
    val session = sessionStore.session.first()
    val sessData = session.sessData
    val selfMid = session.mid ?: 0L
    if (sessData.isNullOrBlank() || selfMid <= 0L) {
      return emptyList()
    }

    val root = apiClient.getJson(
      url = BiliApiEndpoints.RelationFollowings,
      params = buildMap {
        put("vmid", selfMid.toString())
        put("pn", "1")
        put("ps", pageSize.toString())
        put("order", "desc")
        if (!orderType.isNullOrBlank()) {
          put("order_type", orderType)
        }
      },
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("followings")

    val data = root.obj("data") ?: return emptyList()
    val list = data["list"] as? JsonArray ?: return emptyList()
    return list
      .mapNotNull { it.asObjectOrNull() }
      .map { json ->
        FollowedUp(
          mid = json.long("mid"),
          uname = json.string("uname"),
          face = normalizeFaceUrl(json.string("face")),
          sign = json.string("sign"),
        )
      }
  }

  suspend fun getHistoryPage(
    pageSize: Int,
    viewAt: Long = 0L,
    max: Long = 0L,
  ): HistoryFeedPage {
    val sessData = sessionStore.sessData.first()
    if (sessData.isNullOrBlank()) {
      return HistoryFeedPage(videos = emptyList(), nextViewAt = 0L, nextMax = 0L, hasMore = false)
    }

    val root = apiClient.getJson(
      url = BiliApiEndpoints.HistoryCursor,
      params = buildMap {
        put("ps", pageSize.toString())
        put("business", "")
        if (viewAt > 0L) {
          put("view_at", viewAt.toString())
        }
        if (max > 0L) {
          put("max", max.toString())
        }
      },
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("history")

    val data = root.obj("data") ?: return HistoryFeedPage(videos = emptyList(), nextViewAt = 0L, nextMax = 0L, hasMore = false)
    val list = data["list"] as? JsonArray ?: return HistoryFeedPage(videos = emptyList(), nextViewAt = 0L, nextMax = 0L, hasMore = false)
    val videos = list
      .mapNotNull { it.asObjectOrNull() }
      .map(VideoSummaryMappers::fromHistory)
      .filter { it.bvid.isNotBlank() || it.isLive }

    val cursor = data.obj("cursor")
    return HistoryFeedPage(
      videos = videos,
      nextViewAt = cursor?.long("view_at") ?: 0L,
      nextMax = cursor?.long("max") ?: 0L,
      hasMore = videos.isNotEmpty() && cursor != null,
    )
  }
}

data class DynamicFeedPage(
  val videos: List<VideoSummary>,
  val offset: String,
  val hasMore: Boolean,
)

data class HistoryFeedPage(
  val videos: List<VideoSummary>,
  val nextViewAt: Long,
  val nextMax: Long,
  val hasMore: Boolean,
)

private const val DynamicAllFeatures =
  "itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote,decorationCard,onlyfansAssetsV2,forwardListHidden,ugcDelete"
private const val DynamicWebLocation = "333.1365"
private const val FollowedUpOrderMostVisited = "attention"
private const val FollowedUpPageSize = 50

private fun normalizeFaceUrl(url: String): String {
  return when {
    url.startsWith("//") -> "https:$url"
    url.startsWith("http://") -> "https://${url.removePrefix("http://")}"
    else -> url
  }
}
