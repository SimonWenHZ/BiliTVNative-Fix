package com.kirin.bilitv.core.network

import android.util.Base64
import android.util.Log
import com.kirin.bilitv.core.storage.SessionStore
import java.util.UUID
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/**
 * 设备指纹（buvid3/buvid4）确保器：对齐 MyTVB 的 ensureWebFingerprintCookies /
 * ensureBuvidActiveOncePerDay。播放前确保 buvid 已拉取并完成一次指纹上报，
 * 降低 B 站风控下发 v_voucher 占位响应的概率。不做 GeeTest vgate 验证码流程。
 */
class DeviceBuvidRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  @Volatile
  private var activatedBuvid3: String? = null

  suspend fun ensureBuvid(): Pair<String?, String?> {
    val cached3 = sessionStore.buvid3.first()
    val cached4 = sessionStore.buvid4.first()
    if (!cached3.isNullOrBlank()) {
      activateOnce(cached3)
      return cached3 to cached4
    }

    return runCatching {
      val root = apiClient.getJson(url = BiliApiEndpoints.BuvidSpi).rootObject()
      root.requireBiliCodeOk("buvid spi")
      val data = root.obj("data")
      val buvid3 = data?.string("b_3").orEmpty().ifBlank { "${UUID.randomUUID()}infoc" }
      val buvid4 = data?.string("b_4").orEmpty().takeIf { it.isNotBlank() }
      sessionStore.saveDeviceCookies(buvid3 = buvid3, buvid4 = buvid4)
      activateOnce(buvid3)
      buvid3 to buvid4
    }.getOrElse { error ->
      val fallbackBuvid3 = "${UUID.randomUUID()}infoc"
      sessionStore.saveDeviceCookies(buvid3 = fallbackBuvid3, buvid4 = null)
      Log.w(LogTag, "buvid spi failed, generated fallback: ${error.message}")
      fallbackBuvid3 to null
    }
  }

  private suspend fun activateOnce(buvid3: String) {
    if (activatedBuvid3 == buvid3) return
    runCatching { activateBuvid(buvid3) }
      .onFailure { error -> Log.w(LogTag, "buvid activate failed: ${error.message}") }
    activatedBuvid3 = buvid3
  }

  private suspend fun activateBuvid(buvid3: String) {
    val random = java.util.Random()
    val randomBytes = ByteArray(32).also { random.nextBytes(it) }
    val tailBytes = byteArrayOf(0, 0, 0, 0, 73, 69, 78, 68) + ByteArray(4).also { random.nextBytes(it) }
    val encodedTail = Base64.encodeToString(randomBytes + tailBytes, Base64.NO_WRAP)
    val payload = JSONObject().apply {
      put("3064", 1)
      put("39c8", "333.999.fp.risk")
      put(
        "3c43",
        JSONObject().apply {
          put("adca", "Windows")
          put("bfe9", encodedTail.takeLast(50))
        },
      )
    }.toString()

    val root = apiClient.postFormJson(
      url = BiliApiEndpoints.BuvidActivate,
      params = mapOf("payload" to payload),
      headers = buildMap {
        put("Origin", BiliHeaders.Origin)
        BiliHeaders.cookie(sessData = null, buvid3 = buvid3)?.let { cookie -> put("Cookie", cookie) }
      },
    ).rootObject()
    val code = root.int("code")
    if (code != 0) {
      throw BiliApiCodeException(
        context = "buvid activate",
        code = code,
        biliMessage = root.string("message"),
      )
    }
  }

  private companion object {
    const val LogTag = "BiliTVNative:Buvid"
  }
}
