package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray

internal class HomeVideoRepository(
  private val apiClient: BiliApiClient,
  private val wbiKeyRepository: WbiKeyRepository,
  private val wbiSigner: WbiSigner,
  private val sessionStore: SessionStore,
  private val deviceBuvid: DeviceBuvidRepository,
) {
  suspend fun getHomeSectionVideos(
    section: HomeSection,
    page: Int = 1,
    idx: Int = 0,
  ): List<VideoSummary> {
    return when (section) {
      HomeSection.Recommend -> getRecommendVideos(idx)
      HomeSection.Popular -> getPopularVideos(page)
      HomeSection.Anime -> getAnimeVideos()
      else -> getRegionVideos(
        regionCode = section.regionCode ?: return emptyList(),
        displayId = page,
      )
    }
  }

  suspend fun getRecommendVideos(idx: Int = 0): List<VideoSummary> {
    val sessData = sessionStore.sessData.first()

    // 对齐 MyTVB：推荐流走非 WBI 的 web 接口（index/top/feed/rcmd），不做 WBI 签名。
    val params = mapOf(
      "fresh_idx" to idx.toString(),
      "ps" to "20",
      "feed_version" to "V1",
      "fresh_type" to "3",
      "plat" to "1",
    )

    val root = apiClient.getJson(
      url = BiliApiEndpoints.Recommend,
      params = params,
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("recommend")

    val item = root.obj("data")?.get("item") as? JsonArray ?: return emptyList()
    return item
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map(VideoSummaryMappers::fromArchive)
  }

  suspend fun getRelatedVideos(bvid: String): List<VideoSummary> {
    if (bvid.isBlank()) return emptyList()

    val sessData = sessionStore.sessData.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.ArchiveRelated,
      params = mapOf("bvid" to bvid),
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("archive related")

    val list = root["data"] as? JsonArray ?: return emptyList()
    return list
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map(VideoSummaryMappers::fromArchive)
  }

  private suspend fun getPopularVideos(page: Int): List<VideoSummary> {
    val root = apiClient.getJson(
      url = BiliApiEndpoints.Popular,
      params = mapOf(
        "pn" to page.toString(),
        "ps" to "20",
      ),
    ).rootObject()
    root.requireBiliCodeOk("popular")

    val list = root.obj("data")?.get("list") as? JsonArray ?: return emptyList()
    return list
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map(VideoSummaryMappers::fromArchive)
  }

  private suspend fun getAnimeVideos(): List<VideoSummary> {
    val sessData = sessionStore.sessData.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.PgcAnimePage,
      params = mapOf("name" to "anime"),
      sessData = sessData,
    ).rootObject()
    root.requireBiliCodeOk("pgc anime")

    val modules = root.obj("data")?.get("modules") as? JsonArray ?: return emptyList()
    val seenSeasons = mutableSetOf<Long>()
    val result = mutableListOf<VideoSummary>()

    modules.forEach { moduleElement ->
      val module = moduleElement.asObjectOrNull() ?: return@forEach
      val items = module["items"] as? JsonArray ?: return@forEach
      items.forEach { itemElement ->
        val item = itemElement.asObjectOrNull() ?: return@forEach
        val innerItems = item["sub_items"] as? JsonArray
        val candidates = innerItems ?: listOf(itemElement)
        candidates.forEach { candidateElement ->
          val candidate = candidateElement.asObjectOrNull() ?: return@forEach
          val summary = VideoSummaryMappers.fromPgcAnime(candidate)
          if (summary.seasonId <= 0L) return@forEach
          if (seenSeasons.add(summary.seasonId)) result.add(summary)
        }
      }
    }
    return result
  }

  private suspend fun getRegionVideos(regionCode: Int, displayId: Int): List<VideoSummary> {
    // 官方分区推荐流：按 B 站权重算法排序，display_id 游标分页（与 web 分区页一致）。
    // 分区流风控较严，先确保设备指纹（buvid3/buvid4）就绪并随请求带上。
    val (buvid3, buvid4) = deviceBuvid.ensureBuvid()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.RegionFeedRcmd,
      params = mapOf(
        "from_region" to regionCode.toString(),
        "display_id" to displayId.toString(),
        "request_cnt" to "15",
        "device" to "web",
        "plat" to "30",
      ),
      buvid3 = buvid3,
      buvid4 = buvid4,
    ).rootObject()
    root.requireBiliCodeOk("region")

    val archives = root.obj("data")?.get("archives") as? JsonArray ?: return emptyList()
    return archives
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map(VideoSummaryMappers::fromRegionArchive)
  }
}
