package com.kirin.bilitv.core.player

import com.kirin.bilitv.core.network.BiliApiClient
import com.kirin.bilitv.core.network.string
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.security.MessageDigest

/**
 * 空降助手片段仓库。
 *
 * 数据源兼容 SponsorBlock 官方 hashID 协议：请求 `/api/skipSegments/{SHA256(bvid)前4位}`，
 * 返回按前缀批量匹配的多个视频，客户端再按 bvid / cid 本地匹配。
 * 内置主备两个 B 站专用实例，主地址失败自动切换备用地址；任何异常 / 超时 / 404 都静默返回空列表。
 */
internal class AirJumpRepository(
  private val apiClient: BiliApiClient,
  private val customServerUrl: String? = null,
) {
  private val servers: List<String> = run {
    val trimmed = customServerUrl?.trim().orEmpty().removeSuffix("/")
    if (trimmed.isNotBlank()) listOf(trimmed) else DEFAULT_SERVERS
  }

  suspend fun getAirJumpSegments(bvid: String, cid: Long): List<AirJumpSegment> {
    if (bvid.isBlank()) return emptyList()
    val prefix = sha256(bvid.trim()).take(4)
    val headers = mapOf(
      "Accept" to "application/json",
      "Origin" to DEFAULT_PRIMARY_SERVER,
      "Referer" to "$DEFAULT_PRIMARY_SERVER/",
      "User-Agent" to USER_AGENT,
      "X-Ext-Version" to CLIENT_VERSION,
    )

    for (server in servers) {
      val url = "$server/api/skipSegments/$prefix"
      val segments = runCatching {
        val root = apiClient.getJsonWithHeaders(url = url, headers = headers)
        parseSegments(root, bvid, cid)
      }.getOrNull()
      if (!segments.isNullOrEmpty()) return segments
    }
    return emptyList()
  }

  private fun parseSegments(root: JsonElement, bvid: String, cid: Long): List<AirJumpSegment> {
    val videos = root as? JsonArray ?: return emptyList()
    val result = mutableListOf<AirJumpSegment>()
    for (videoElement in videos) {
      val video = videoElement as? JsonObject ?: continue
      if (video.string("videoID") != bvid) continue
      val segments = video["segments"] as? JsonArray ?: continue
      for (segmentElement in segments) {
        val segment = segmentElement as? JsonObject ?: continue
        val actionType = segment.string("actionType").ifBlank { "skip" }
        if (actionType != "skip") continue

        val segmentCid = segment.string("cid").toLongOrNull()
        if (cid > 0L && segmentCid != null && segmentCid != cid) continue

        val range = segment["segment"] as? JsonArray ?: continue
        val startSeconds = range.getOrNull(0)?.asString()?.toDoubleOrNull() ?: continue
        val endSeconds = range.getOrNull(1)?.asString()?.toDoubleOrNull() ?: continue
        if (endSeconds <= startSeconds) continue

        val startMs = (startSeconds * 1000.0).toLong().coerceAtLeast(0L)
        val endMs = (endSeconds * 1000.0).toLong()
        if (endMs <= startMs) continue

        val category = segment.string("category").ifBlank { "unknown" }
        result += AirJumpSegment(
          id = segment.string("UUID").ifBlank { "$category:$startMs:$endMs" },
          category = category,
          startMs = startMs,
          endMs = endMs,
        )
      }
    }
    return result.sortedBy(AirJumpSegment::startMs)
  }

  private fun JsonElement.asString(): String =
    (this as? JsonPrimitive)?.contentOrNull ?: toString().trim('"')

  private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }

  private companion object {
    const val DEFAULT_PRIMARY_SERVER = "https://bsb.prts.cc"
    val DEFAULT_SERVERS = listOf(
      DEFAULT_PRIMARY_SERVER,
      "https://bsb.mugendaimewtype.com",
    )
    const val CLIENT_VERSION = "0.2.4"
    const val USER_AGENT =
      "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) BiliTVNative/$CLIENT_VERSION"
  }
}
