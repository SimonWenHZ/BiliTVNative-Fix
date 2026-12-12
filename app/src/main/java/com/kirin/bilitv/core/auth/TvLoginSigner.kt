package com.kirin.bilitv.core.auth

import java.security.MessageDigest

/**
 * TV 扫码登录签名（对齐 MyTVB AppSignUtils）：
 * 排序参数 → RFC3986 百分号编码 → MD5(query + appSecret)。
 */
class TvLoginSigner {

  fun sign(params: Map<String, String>, timestampSeconds: Long = currentTimestampSeconds()): Map<String, String> {
    val signParams = params.toMutableMap()
    signParams["appkey"] = TvAppKey
    signParams["ts"] = timestampSeconds.toString()

    val query = signParams.toSortedMap()
      .entries
      .joinToString("&") { (key, value) -> "${percentEncode(key)}=${percentEncode(value)}" }

    signParams["sign"] = md5Hex(query + TvAppSecret)
    return signParams
  }

  private fun currentTimestampSeconds(): Long = System.currentTimeMillis() / 1000L

  private fun percentEncode(input: String): String {
    val bytes = input.toByteArray(Charsets.UTF_8)
    val sb = StringBuilder(bytes.size * 3)
    for (b in bytes) {
      val c = b.toInt() and 0xFF
      val isUnreserved = c in 'a'.code..'z'.code ||
        c in 'A'.code..'Z'.code ||
        c in '0'.code..'9'.code ||
        c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
      if (isUnreserved) {
        sb.append(c.toChar())
      } else {
        sb.append('%')
        sb.append("0123456789ABCDEF"[c ushr 4])
        sb.append("0123456789ABCDEF"[c and 0x0F])
      }
    }
    return sb.toString()
  }

  private fun md5Hex(input: String): String {
    val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  private companion object {
    // 对齐 MyTVB AppSignUtils 的 android_hd TV 应用凭据
    const val TvAppKey = "dfca71928277209b"
    const val TvAppSecret = "b5475a8825547a4fc26c7d518eaaa02e"
  }
}
