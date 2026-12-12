package com.kirin.bilitv.core.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 浏览器请求头补齐（对齐 MyTVB HeaderInterceptor + RequestHeaderPolicy）。
 * 对 B 站系域名按页面路径补齐 Origin / Referer / UA / sec-ch-ua / Accept / Sec-Fetch-*。
 */
class BrowserHeaderInterceptor(
  private val cookieJar: BiliCookieJar,
) : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val original = chain.request()
    val url = original.url
    if (!isBilibiliHost(url.host)) return chain.proceed(original)

    val omitReferer = original.header(BiliHeaders.OmitRefererHeader) == BiliHeaders.OmitRefererValue
    val referer = original.header("Referer") ?: resolveReferer(url)
    val origin = original.header("Origin")
      ?: referer.substringBefore("://") + "://" +
        referer.substringAfter("://").substringBefore('/')

    val mergedCookie = mergeCookieHeader(original.header("Cookie"), cookieJar.loadForRequest(url))

    val builder = original.newBuilder()
      .removeHeader(BiliHeaders.OmitRefererHeader)
      .header("User-Agent", DesktopUserAgent.userAgent)
      .header("Accept-Language", DesktopUserAgent.ACCEPT_LANGUAGE)
      .header("sec-ch-ua", DesktopUserAgent.secChUa())
      .header("sec-ch-ua-mobile", "?0")
      .header("sec-ch-ua-platform", "\"Windows\"")
      .header("Accept", resolveAccept(url.host))
      .header("Sec-Fetch-Dest", "empty")
      .header("Sec-Fetch-Mode", "cors")
      .header("Sec-Fetch-Site", resolveFetchSite(url.host))

    if (mergedCookie != null) {
      builder.header("Cookie", mergedCookie)
    }
    if (omitReferer) {
      builder.removeHeader("Referer")
    } else {
      builder.header("Origin", origin)
      builder.header("Referer", referer)
    }

    return chain.proceed(builder.build())
  }

  private fun mergeCookieHeader(existing: String?, jarCookies: List<okhttp3.Cookie>): String? {
    val current = linkedMapOf<String, String>()
    existing?.split(';')
      ?.map { it.trim() }
      ?.filter { it.contains('=') }
      ?.forEach { pair ->
        val idx = pair.indexOf('=')
        current[pair.substring(0, idx).trim()] = pair.substring(idx + 1).trim()
      }
    jarCookies.forEach { cookie ->
      current.putIfAbsent(cookie.name, cookie.value)
    }
    return current.entries.joinToString("; ") { (k, v) -> "$k=$v" }.takeIf { it.isNotBlank() }
  }

  private fun resolveReferer(url: HttpUrl): String {
    val path = url.encodedPath
    val bvid = url.queryParameter("bvid").orEmpty()
    return when {
      path.contains("/wbi/") -> "https://www.bilibili.com"
      path.contains("/x/space/") || path.contains("/web-space/") -> {
        val mid = url.queryParameter("mid") ?: url.queryParameter("vmid").orEmpty()
        "https://space.bilibili.com/$mid"
      }
      path.contains("/x/polymer/web-dynamic/v1/feed/space") -> {
        val hostMid = url.queryParameter("host_mid").orEmpty()
        if (hostMid.isNotBlank()) "https://space.bilibili.com/$hostMid/dynamic"
        else "https://space.bilibili.com/"
      }
      path.contains("/x/polymer/web-dynamic/") || path.contains("/x/dynamic/") ->
        "https://t.bilibili.com/"
      bvid.isNotBlank() -> "https://www.bilibili.com/video/$bvid"
      else -> "https://www.bilibili.com"
    }
  }

  private fun resolveAccept(host: String): String =
    if (host.contains("bilivideo.com") || host.contains("bilivideo.cn")) "*/*"
    else "application/json, text/plain, */*"

  private fun resolveFetchSite(host: String): String = when {
    host == "www.bilibili.com" -> "same-origin"
    host.endsWith("bilibili.com") || host.endsWith("bilivideo.com") || host.endsWith("bilivideo.cn") -> "same-site"
    else -> "cross-site"
  }

  private fun isBilibiliHost(host: String): Boolean =
    BilibiliHosts.any { host == it || host.endsWith(".$it") }

  private companion object {
    val BilibiliHosts = listOf(
      "bilibili.com", "biliapi.net", "biliapi.com", "hdslb.com", "bilivideo.com", "bilivideo.cn",
    )
  }
}
