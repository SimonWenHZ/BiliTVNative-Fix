package com.kirin.bilitv.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * TV 扫码登录专属请求头（对齐 MyTVB TvLoginInterceptor）：
 * passport-tv-login 走 android_hd 客户端 UA 与环境头，app.bilibili.com 的 app 侧推荐流同理。
 */
class TvLoginHeaderInterceptor : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val path = request.url.encodedPath

    if (path.contains("passport-tv-login")) {
      val signed = request.newBuilder()
        .header("Referer", "https://passport.bilibili.com/")
        .header("Origin", "https://passport.bilibili.com")
        .header("User-Agent", TvLoginUserAgent)
        .header("env", "prod")
        .header("app-key", "android_hd")
        .header("x-bili-trace-id", "11111111111111111111111111111111:1111111111111111:0:0")
        .header("x-bili-aurora-eid", "")
        .header("x-bili-aurora-zone", "")
        .header("bili-http-engine", "cronet")
        .header("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        .build()
      return chain.proceed(signed)
    }

    if (request.url.host == "app.bilibili.com" &&
      (path.startsWith("/x/v2/feed") || path.startsWith("/x/v2/show/"))
    ) {
      val signed = request.newBuilder()
        .header("User-Agent", TvLoginUserAgent)
        .build()
      return chain.proceed(signed)
    }

    return chain.proceed(request)
  }

  private companion object {
    const val TvLoginUserAgent =
      "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd " +
        "mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
  }
}
