package com.kirin.bilitv.core.update

import android.os.Build
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 后台检查 GitHub release 更新。
 *
 * 网络失败、5 秒超时、限流或解析失败一律返回 [Result.Unavailable]，不对外抛出错误。
 */
class UpdateChecker(
  private val endpoint: String = DEFAULT_ENDPOINT,
) {
  private val client = OkHttpClient.Builder()
    .connectTimeout(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .readTimeout(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .writeTimeout(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .build()

  sealed interface Result {
    /** 当前已是最新版本。 */
    object UpToDate : Result

    /** 发现新版本。 */
    data class Available(val release: ReleaseInfo) : Result

    /** 不可用：无法连接、超时、限流或解析失败，调用方应静默处理。 */
    object Unavailable : Result
  }

  suspend fun check(
    currentVersionCode: Int,
    currentVersionName: String,
  ): Result = withContext(Dispatchers.IO) {
    runCatching {
      val request = Request.Builder()
        .url(endpoint)
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", USER_AGENT)
        .get()
        .build()

      client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) return@withContext Result.Unavailable
        val release = parseReleaseInfo(body, Build.SUPPORTED_ABIS.toList()) ?: return@withContext Result.Unavailable
        // 只用正式版做更新提示：测试版（prerelease/draft/beta 等）即使版本号更高也忽略。
        if (!release.isStable) return@withContext Result.UpToDate
        if (isNewer(release, currentVersionCode, currentVersionName)) {
          Result.Available(release)
        } else {
          Result.UpToDate
        }
      }
    }.getOrElse { Result.Unavailable }
  }

  private fun isNewer(release: ReleaseInfo, currentCode: Int, currentName: String): Boolean {
    release.versionCode?.let { remoteCode ->
      return remoteCode > currentCode
    }
    return compareSemver(release.versionName, currentName) > 0
  }

  private companion object {
    const val CHECK_TIMEOUT_SECONDS = 5L
    const val USER_AGENT = "BiliTVNative"
    const val DEFAULT_ENDPOINT =
      "https://api.github.com/repos/SimonWenHZ/BiliTVNative-Fix/releases/latest"
  }
}
