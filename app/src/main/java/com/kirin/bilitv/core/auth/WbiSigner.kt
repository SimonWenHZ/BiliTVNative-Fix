package com.kirin.bilitv.core.auth

import java.security.MessageDigest

/**
 * WBI 签名（对齐 MyTVB WbiGenerator 的口径）：
 * - 64 位混淆置换表取前 32 位作为 mixin key；
 * - 签名前剔除 `!'()*` 字符；
 * - RFC 3986 百分号编码；
 * - 附带浏览器抓取的 dm_* 反爬参数。
 */
class WbiSigner {

  fun sign(
    params: Map<String, String>,
    imgKey: String,
    subKey: String,
    timestampSeconds: Long = currentTimestampSeconds(),
  ): Map<String, String> {
    if (imgKey.isBlank() || subKey.isBlank()) return params

    val mixinKey = getMixinKey(imgKey + subKey)
    val wts = timestampSeconds.toString()

    val withWts = params.toMutableMap().apply {
      put("wts", wts)
      putAll(DmParams)
    }

    val sorted = withWts.entries
      .sortedBy { it.key }
      .associate { it.key to filterValue(it.value) }
    val query = sorted.entries
      .joinToString("&") { (key, value) -> "${percentEncode(key)}=${percentEncode(value)}" }
    val wRid = md5Hex(query + mixinKey)

    return params.toMutableMap().apply {
      put("wts", wts)
      put("w_rid", wRid)
      putAll(DmParams)
    }
  }

  private fun getMixinKey(originKey: String): String {
    val sb = StringBuilder()
    for (index in MixinKeyEncTab) {
      if (index < originKey.length) {
        sb.append(originKey[index])
      }
    }
    return sb.toString().take(32)
  }

  private fun filterValue(value: String): String =
    value.filterNot { it in ForbiddenCharacters }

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

  private fun currentTimestampSeconds(): Long = System.currentTimeMillis() / 1000L

  private companion object {
    val ForbiddenCharacters = setOf('!', '\'', '(', ')', '*')

    val MixinKeyEncTab = intArrayOf(
      46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
      27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
      37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
      22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52,
    )

    val DmParams: Map<String, String> = mapOf(
      "dm_img_list" to "[]",
      "dm_img_str" to "V2ViR0wgMS4wIChPcGVuR0wgRVMgMi4wIENocm9taXVtKQ",
      "dm_cover_img_str" to
        "QU5HTEUgKEludGVsLCBJbnRlbChSKSBJcmlzKFIpIFhlIEdyYXBoaWNzICgweDAwMDA0NkE2KSBEaXJlY3QzRDExIHZzXzVfMCBwc181XzAsIEQzRDExKUdvb2dsZSBJbmMuIChJbnRlbC",
      "dm_img_inter" to "{\"ds\":[],\"wh\":[5032,6004,10],\"of\":[425,850,425]}",
    )
  }
}
