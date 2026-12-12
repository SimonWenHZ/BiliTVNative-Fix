package com.kirin.bilitv.core.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.brotli.BrotliInterceptor

class BiliHttpClientFactory {

  private val cookieJar = BiliCookieJar()

  fun createApiClient(): OkHttpClient = baseBuilder()
    .addInterceptor(BrowserHeaderInterceptor(cookieJar))
    .addInterceptor(TvLoginHeaderInterceptor())
    .addInterceptor(DeflateInterceptor())
    .addInterceptor(BrotliInterceptor)
    .build()

  fun createPlaybackClient(): OkHttpClient = baseBuilder()
    .addInterceptor(BrowserHeaderInterceptor(cookieJar))
    .addInterceptor(TvLoginHeaderInterceptor())
    .addInterceptor(DeflateInterceptor())
    .addInterceptor(BrotliInterceptor)
    .build()

  private fun baseBuilder(): OkHttpClient.Builder = OkHttpClient.Builder()
    .cookieJar(cookieJar)
    .dns(ipv4OnlyDns())
    .connectTimeout(NetworkTimeoutSeconds, TimeUnit.SECONDS)
    .readTimeout(NetworkTimeoutSeconds, TimeUnit.SECONDS)
    .writeTimeout(NetworkTimeoutSeconds, TimeUnit.SECONDS)

  private fun ipv4OnlyDns(): Dns = object : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
      val host = hostname.trim()
      if (host.isBlank()) throw UnknownHostException("hostname is blank")
      val addresses = Dns.SYSTEM.lookup(host)
      val ipv4 = addresses.filterIsInstance<Inet4Address>()
      return ipv4.ifEmpty { addresses }
    }
  }

  private companion object {
    const val NetworkTimeoutSeconds = 15L
  }
}
