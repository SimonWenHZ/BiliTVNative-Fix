package com.kirin.bilitv.core.network

import kotlin.random.Random

/**
 * 桌面浏览器 UA 持有者（对齐 MyTVB DesktopUserAgentStore 的浏览器指纹口径）。
 * 每次进程启动随机一个 Chrome 大版本，sec-ch-ua 与 UA 保持一致。
 */
object DesktopUserAgent {
  private val major: Int = Random.nextInt(120, 135)

  val userAgent: String =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
      "(KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"

  const val ACCEPT_LANGUAGE = "zh-CN,zh;q=0.9,en-US;q=0.8,en;q=0.7"

  fun secChUa(): String =
    "\"Chromium\";v=\"$major\", \"Google Chrome\";v=\"$major\", \"Not_A Brand\";v=\"24\""
}
