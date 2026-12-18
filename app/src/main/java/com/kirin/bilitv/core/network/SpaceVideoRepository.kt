package com.kirin.bilitv.core.network

import android.util.Log
import com.kirin.bilitv.core.auth.TvLoginSigner
import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray

enum class SpaceVideoRetryMode {
  Interactive,
  Recovery,
}

/**
 * UP 主空间投稿列表。
 *
 * 数据源改为 app 端 `x/v2/space/archive`（TV appkey 签名）：
 * web 端 `x/space/wbi/arc/search` 在多数网络环境下会被风控（-352 / -412），
 * app 端接口稳定且会下发 `badges`（含「充电专属」角标文案与配色）。
 */
internal class SpaceVideoRepository(
  private val apiClient: BiliApiClient,
  @Suppress("unused") private val wbiKeyRepository: WbiKeyRepository,
  @Suppress("unused") private val wbiSigner: WbiSigner,
  @Suppress("unused") private val sessionStore: SessionStore,
) {
  private val appSigner = TvLoginSigner()

  suspend fun getSpaceVideos(
    mid: Long,
    page: Int = 1,
    order: String = SpaceOrderPubdate,
    retryMode: SpaceVideoRetryMode = SpaceVideoRetryMode.Interactive,
  ): List<VideoSummary> {
    if (mid <= 0L) {
      Log.w(LogTag, "space videos skipped: invalid mid=$mid order=$order page=$page")
      return emptyList()
    }

    Log.i(LogTag, "space videos start mid=$mid order=$order page=$page retryMode=$retryMode")
    val retryDelaysMs = retryMode.retryDelaysMs
    var lastError: Throwable? = null
    repeat(retryDelaysMs.size + 1) { attempt ->
      if (attempt > 0) {
        val delayMs = retryDelaysMs[attempt - 1]
        Log.i(LogTag, "space videos retry attempt=${attempt + 1} delayMs=$delayMs mid=$mid page=$page")
        delay(delayMs)
      }
      val result = runCatching { fetchPage(mid = mid, page = page, order = order) }
      val videos = result.getOrNull()
      if (videos != null) {
        Log.i(LogTag, "space videos ok mid=$mid order=$order page=$page videos=${videos.size}")
        return videos
      }
      val error = result.exceptionOrNull() ?: return emptyList()
      lastError = error
      Log.w(LogTag, "space videos attempt=${attempt + 1} failed: ${error.toSpaceVideoBrief()}")
      if (!error.isRetryableSpaceFailure()) {
        throw error
      }
    }
    throw lastError ?: IllegalStateException("space videos failed")
  }

  private suspend fun fetchPage(mid: Long, page: Int, order: String): List<VideoSummary> {
    val params = appSigner.sign(
      mutableMapOf(
        "build" to "1",
        "mobi_app" to "android",
        "platform" to "android",
        "ps" to SpacePageSize.toString(),
        "pn" to page.toString(),
        "order" to order,
        "vmid" to mid.toString(),
      ),
    )
    val root = apiClient.getJsonWithHeaders(
      url = BiliApiEndpoints.SpaceArchiveApp,
      params = params,
      headers = appHeaders(),
    ).rootObject()
    root.requireBiliCodeOk("space archives app")

    val items = root.obj("data")?.get("item") as? JsonArray
    if (items == null) {
      Log.w(LogTag, "space videos missing item mid=$mid page=$page")
      return emptyList()
    }
    return items
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map { item -> VideoSummaryMappers.fromSpace(item, mid) }
  }

  private fun appHeaders(): Map<String, String> {
    return mapOf(
      "User-Agent" to AppUserAgent,
      "Accept" to "*/*",
    )
  }

  private fun Throwable.toSpaceVideoBrief(): String {
    return when (this) {
      is BiliApiCodeException -> "code=$code message=$biliMessage"
      is BiliNetworkException -> "http=$statusCode body=${responseBody.take(LogBodyPreviewLength)}"
      else -> "${javaClass.simpleName}: ${message.orEmpty()}"
    }
  }

  private fun Throwable.isRetryableSpaceFailure(): Boolean {
    return when (this) {
      is BiliNetworkException -> statusCode in SpaceRetryableHttpCodes
      is BiliApiCodeException -> code in SpaceRetryableApiCodes
      else -> false
    }
  }

  private val SpaceVideoRetryMode.retryDelaysMs: LongArray
    get() = when (this) {
      SpaceVideoRetryMode.Interactive -> SpaceInteractiveRetryDelaysMs
      SpaceVideoRetryMode.Recovery -> SpaceRecoveryRetryDelaysMs
    }

  private companion object {
    const val LogTag = "BiliVideoRepository"
    const val LogBodyPreviewLength = 160
    const val SpaceOrderPubdate = "pubdate"
    const val SpacePageSize = 20
    const val AppUserAgent = "Mozilla/5.0 BiliDroid/7.63.0 (bbcallen@gmail.com) os/android"
    val SpaceInteractiveRetryDelaysMs = longArrayOf(600L)
    val SpaceRecoveryRetryDelaysMs = longArrayOf(1_200L, 2_400L)
    val SpaceRetryableHttpCodes = setOf(412, 429, 500, 502, 503, 504)
    val SpaceRetryableApiCodes = setOf(-352, -412, -509, -799)
  }
}
