package com.kirin.bilitv.core.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 进程内 Cookie 留存（对齐 MyTVB CookieManager 的留存语义）。
 * 身份 Cookie（SESSDATA / bili_jct）仍由会话层显式下发，本 Jar 负责把响应里的
 * 设备/指纹 Cookie（buvid3、buvid4、DedeUserID 等）在本次进程内留存并随请求带上。
 */
class BiliCookieJar : CookieJar {

  private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

  override fun loadForRequest(url: HttpUrl): List<Cookie> {
    val host = url.host
    val now = System.currentTimeMillis()
    val result = mutableListOf<Cookie>()
    store.forEach { (domain, cookies) ->
      if (host == domain || host.endsWith(".$domain")) {
        cookies.removeAll { !isActive(it, now) }
        result.addAll(cookies)
      }
    }
    return result.distinctBy { "${it.name}|${it.domain}|${it.path}" }
  }

  override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
    cookies.forEach { cookie ->
      val domain = cookie.domain.trim().removePrefix(".")
      if (domain.isBlank()) return@forEach
      val list = store.getOrPut(domain) { mutableListOf() }
      val index = list.indexOfFirst { it.name == cookie.name && it.path == cookie.path }
      if (isActive(cookie, System.currentTimeMillis())) {
        if (index >= 0) list[index] = cookie else list.add(cookie)
      } else if (index >= 0) {
        list.removeAt(index)
      }
    }
  }

  fun clear() {
    store.clear()
  }

  private fun isActive(cookie: Cookie, now: Long): Boolean {
    if (cookie.value.isBlank()) return false
    return cookie.expiresAt == Long.MAX_VALUE || cookie.expiresAt > now
  }
}
