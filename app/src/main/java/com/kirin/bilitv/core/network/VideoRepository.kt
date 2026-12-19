package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.model.FollowedUp
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.VideoDetail
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

class VideoRepository(
  private val apiClient: BiliApiClient,
  private val wbiKeyRepository: WbiKeyRepository,
  private val wbiSigner: WbiSigner,
  private val sessionStore: SessionStore,
  private val deviceBuvid: DeviceBuvidRepository,
) {
  private val spaceVideoRepository = SpaceVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )
  private val searchVideoRepository = SearchVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
  )
  private val homeVideoRepository = HomeVideoRepository(
    apiClient = apiClient,
    wbiKeyRepository = wbiKeyRepository,
    wbiSigner = wbiSigner,
    sessionStore = sessionStore,
    deviceBuvid = deviceBuvid,
  )
  private val userFeedRepository = UserFeedRepository(
    apiClient = apiClient,
    sessionStore = sessionStore,
  )

  suspend fun getHomeSectionVideos(
    section: HomeSection,
    page: Int = 1,
    idx: Int = 0,
  ): List<VideoSummary> {
    return homeVideoRepository.getHomeSectionVideos(
      section = section,
      page = page,
      idx = idx,
    )
  }

  suspend fun getRecommendVideos(idx: Int = 0): List<VideoSummary> {
    return homeVideoRepository.getRecommendVideos(idx)
  }

  suspend fun getRelatedVideos(bvid: String): List<VideoSummary> {
    return homeVideoRepository.getRelatedVideos(bvid)
  }

  /**
   * 视频详情页：优先走 view/detail（一次拿到稿件信息、标签、相关推荐），
   * 失败时退化为 view + archive/related 两段请求，保证详情页能打开。
   */
  suspend fun getVideoDetail(bvid: String): VideoDetail? {
    if (bvid.isBlank()) return null
    val sessData = sessionStore.sessData.first()

    val detailData = runCatching {
      apiClient.getJson(
        url = BiliApiEndpoints.ViewDetail,
        params = mapOf("bvid" to bvid),
        sessData = sessData,
      ).rootObject()
    }.getOrNull()
      ?.takeIf { root -> root.int("code") == 0 }
      ?.obj("data")

    val view = detailData?.obj("View")
    val tags = (detailData?.get("Tags") as? JsonArray)
      ?.mapNotNull { element -> (element as? JsonObject)?.string("tag_name")?.takeIf { tag -> tag.isNotBlank() } }
      .orEmpty()
    val relatedFromDetail = (detailData?.get("Related") as? JsonArray)
      ?.mapNotNull { element -> element as? JsonObject }
      ?.filter { element -> element.string("bvid").isNotBlank() }
      ?.map(VideoSummaryMappers::fromArchive)
      .orEmpty()
    val fans = detailData?.obj("Card")?.long("fans")?.toInt() ?: 0

    if (view != null) {
      val related = relatedFromDetail.ifEmpty {
        runCatching { getRelatedVideos(bvid) }.getOrDefault(emptyList())
      }
      return view.toVideoDetail(bvid = bvid, fans = fans, tags = tags, related = related)
    }

    val fallbackView = runCatching {
      apiClient.getJson(
        url = BiliApiEndpoints.View,
        params = mapOf("bvid" to bvid),
        sessData = sessData,
      ).rootObject()
    }.getOrNull()
      ?.takeIf { root -> root.int("code") == 0 }
      ?.obj("data")
      ?: return null
    val related = runCatching { getRelatedVideos(bvid) }.getOrDefault(emptyList())
    return fallbackView.toVideoDetail(bvid = bvid, fans = 0, tags = emptyList(), related = related)
  }

  suspend fun getSpaceVideos(
    mid: Long,
    page: Int = 1,
    order: String = SpaceOrderPubdate,
    retryMode: SpaceVideoRetryMode = SpaceVideoRetryMode.Interactive,
  ): List<VideoSummary> {
    return spaceVideoRepository.getSpaceVideos(
      mid = mid,
      page = page,
      order = order,
      retryMode = retryMode,
    )
  }

  suspend fun checkFollowStatus(mid: Long): Boolean {
    if (mid <= 0L) return false

    val sessData = sessionStore.sessData.first()
    if (sessData.isNullOrBlank()) return false

    val root = apiClient.getJson(
      url = BiliApiEndpoints.Relation,
      params = mapOf("fid" to mid.toString()),
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("relation")

    val attribute = root.obj("data")?.int("attribute") ?: 0
    return attribute == FollowAttribute || attribute == MutualFollowAttribute
  }

  suspend fun setFollowStatus(mid: Long, follow: Boolean): Boolean {
    if (mid <= 0L) return false

    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    if (sessData.isNullOrBlank() || biliJct.isNullOrBlank()) return false

    val root = apiClient.postFormJson(
      url = BiliApiEndpoints.RelationModify,
      params = mapOf(
        "fid" to mid.toString(),
        "act" to if (follow) FollowAction.toString() else UnfollowAction.toString(),
        "csrf" to biliJct,
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("relation modify")
    return true
  }

  suspend fun searchVideos(
    keyword: String,
    page: Int = 1,
    order: String = SearchOrderTotalRank,
  ): List<VideoSummary> {
    return searchVideoRepository.searchVideos(
      keyword = keyword,
      page = page,
      order = order,
    )
  }

  suspend fun getSearchSuggestions(keyword: String): List<String> {
    return searchVideoRepository.getSearchSuggestions(keyword)
  }

  suspend fun fetchChargingExclusive(bvid: String): Boolean? {
    return searchVideoRepository.fetchChargingExclusive(bvid)
  }

  suspend fun getDynamicFeed(offset: String = ""): DynamicFeedPage {
    return userFeedRepository.getDynamicFeed(offset)
  }

  suspend fun getFollowedUpers(pageSize: Int = FollowedUpPageSize): List<FollowedUp> {
    return userFeedRepository.getFollowedUpers(pageSize = pageSize)
  }

  suspend fun getHistoryPage(
    pageSize: Int = HistoryPageSize,
    viewAt: Long = 0L,
    max: Long = 0L,
  ): HistoryFeedPage {
    return userFeedRepository.getHistoryPage(
      pageSize = pageSize,
      viewAt = viewAt,
      max = max,
    )
  }

  private companion object {
    const val SearchOrderTotalRank = "totalrank"
    const val HistoryPageSize = 30
    const val SpaceOrderPubdate = "pubdate"
    const val FollowedUpPageSize = 50
    const val FollowAction = 1
    const val UnfollowAction = 2
    const val FollowAttribute = 2
    const val MutualFollowAttribute = 6
  }
}

private fun JsonObject.toVideoDetail(
  bvid: String,
  fans: Int,
  tags: List<String>,
  related: List<VideoSummary>,
): VideoDetail {
  val owner = obj("owner")
  val stat = obj("stat")
  val desc = string("desc").replace("\r\n", "\n").trim()
  return VideoDetail(
    bvid = string("bvid").ifBlank { bvid },
    aid = long("aid"),
    title = string("title"),
    pic = string("pic").let { pic ->
      when {
        pic.startsWith("//") -> "https:$pic"
        pic.startsWith("http://") -> "https://${pic.removePrefix("http://")}"
        else -> pic
      }
    },
    desc = desc,
    pubdate = long("pubdate"),
    durationSeconds = int("duration"),
    tname = string("tname"),
    ownerMid = owner?.long("mid") ?: 0L,
    ownerName = owner?.string("name").orEmpty(),
    ownerFace = owner?.string("face").orEmpty(),
    fans = fans,
    view = stat?.int("view") ?: 0,
    danmaku = stat?.int("danmaku") ?: 0,
    reply = stat?.int("reply") ?: 0,
    like = stat?.int("like") ?: 0,
    coin = stat?.int("coin") ?: 0,
    favorite = stat?.int("favorite") ?: 0,
    share = stat?.int("share") ?: 0,
    tags = tags,
    related = related,
  )
}
