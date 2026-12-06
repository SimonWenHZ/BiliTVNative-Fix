package com.kirin.bilitv.core.player

import com.kirin.bilitv.core.network.BiliHeaders

data class BiliPlaybackHeaders(
  val sessData: String?,
  val biliJct: String?,
  val buvid3: String? = null,
  val buvid4: String? = null,
  val dedeUserId: Long? = null,
) {
  val cookie: String?
    get() = BiliHeaders.cookie(sessData, biliJct, buvid3, buvid4, dedeUserId)

  fun asMap(includeCookie: Boolean = true): Map<String, String> {
    return buildMap {
      put("User-Agent", BiliHeaders.UserAgent)
      put("Referer", BiliHeaders.Referer)
      put("Origin", BiliHeaders.Origin)
      if (includeCookie) {
        cookie?.let { value -> put("Cookie", value) }
      }
    }
  }
}
