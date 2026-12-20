package com.kirin.bilitv.core.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * GitHub latest release 信息。
 *
 * @param tagName 例如 `v1.0.5`
 * @param versionName 解析出的展示版本号，例如 `1.0.5`
 * @param releaseName release 标题（name 字段）
 * @param releaseNotes release 正文（body 字段）
 * @param apkUrl APK 资产下载地址；无 `.apk` 资产时为 null
 * @param versionCode 从 release 正文/资产名解析出的 versionCode，解析不到为 null
 * @param isStable 是否正式版；测试版（prerelease、draft、tag/标题带 beta/alpha/rc 等）为 false，不参与更新提示
 */
data class ReleaseInfo(
  val tagName: String,
  val versionName: String,
  val releaseName: String,
  val releaseNotes: String,
  val apkUrl: String?,
  val versionCode: Int?,
  val isStable: Boolean,
)

private val updateJson = Json {
  ignoreUnknownKeys = true
  isLenient = true
  explicitNulls = false
}

private val versionCodeRegex = Regex("""versionCode[:=\s]+(\d+)""", RegexOption.IGNORE_CASE)

/** 测试版标识：beta / alpha / rc / preview / pre / dev / snapshot / nightly，可后跟数字或点号。 */
private val testChannelRegex = Regex(
  """(?:^|[^a-z0-9])(?:beta|alpha|preview|pre|rc|dev|snapshot|nightly)[.\-_]?\d*""",
  RegexOption.IGNORE_CASE,
)

internal fun parseReleaseInfo(raw: String, supportedAbis: List<String>): ReleaseInfo? = runCatching {
  parseReleaseInfo(updateJson.parseToJsonElement(raw), supportedAbis)
}.getOrNull()

internal fun parseReleaseInfo(element: JsonElement, supportedAbis: List<String>): ReleaseInfo? {
  val obj = element as? JsonObject ?: return null
  val tagName = obj.string("tag_name")
  if (tagName.isBlank()) return null

  val releaseName = obj.string("name").ifBlank { tagName }
  val releaseNotes = obj.string("body")
  val versionName = stripVersionPrefix(tagName).ifBlank { stripVersionPrefix(releaseName) }

  val apkUrl = pickApkUrl(obj.assets(), supportedAbis)

  val versionCode = extractVersionCode(releaseNotes, apkUrl)

  // 正式版判定：GitHub 标记为 prerelease / draft，或 tag、标题里带 beta/alpha/rc 等字样，都算测试版。
  val isStable = !obj.boolean("prerelease") &&
    !obj.boolean("draft") &&
    !testChannelRegex.containsMatchIn(tagName) &&
    !testChannelRegex.containsMatchIn(releaseName)

  return ReleaseInfo(
    tagName = tagName,
    versionName = versionName,
    releaseName = releaseName,
    releaseNotes = releaseNotes,
    apkUrl = apkUrl,
    versionCode = versionCode,
    isStable = isStable,
  )
}

private fun pickApkUrl(assets: List<JsonObject>, supportedAbis: List<String>): String? {
  val apks = assets.filter { asset ->
    val url = asset.string("browser_download_url")
    val name = asset.string("name")
    url.endsWith(".apk", ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)
  }
  if (apks.isEmpty()) return null

  val tags = supportedAbis.mapNotNull { abiTag(it) }
  for (tag in tags) {
    apks.firstOrNull { asset ->
      val name = asset.string("name")
      val url = asset.string("browser_download_url")
      name.contains(tag, ignoreCase = true) || url.contains(tag, ignoreCase = true)
    }?.let { return it.string("browser_download_url").takeIf { u -> u.isNotBlank() } }
  }
  return apks.first().string("browser_download_url").takeIf { it.isNotBlank() }
}

private fun abiTag(abi: String): String? = when {
  abi.contains("arm64") -> "arm64-v8a"
  abi.contains("armeabi-v7a") -> "armeabi-v7a"
  abi.contains("x86_64") -> "x86_64"
  abi.contains("x86") -> "x86"
  else -> null
}

private fun JsonObject.assets(): List<JsonObject> {
  val assets = this["assets"] as? JsonArray ?: return emptyList()
  return assets.mapNotNull { it as? JsonObject }
}

private fun JsonObject.string(name: String): String =
  this[name]?.jsonPrimitive?.contentOrNull.orEmpty()

private fun JsonObject.boolean(name: String): Boolean =
  this[name]?.jsonPrimitive?.contentOrNull?.toBoolean() ?: false

private fun extractVersionCode(notes: String, apkUrl: String?): Int? {
  versionCodeRegex.find(notes)?.let { match ->
    match.groupValues.getOrNull(1)?.toIntOrNull()?.let { return it }
  }
  apkUrl?.let { url ->
    Regex("""-(\d+)\.apk""").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
  }
  return null
}

internal fun stripVersionPrefix(tag: String): String {
  val trimmed = tag.trim()
  val withoutPrefix = if (trimmed.startsWith("v", ignoreCase = true)) trimmed.drop(1) else trimmed
  return withoutPrefix.trim().trimStart('v', 'V')
}

/** 比较两段 semver 版本号；返回正数表示 [remote] 更新，负数表示更旧，0 相同。 */
internal fun compareSemver(remote: String, current: String): Int {
  val remoteParts = parseSemver(remote)
  val currentParts = parseSemver(current)
  val maxLen = maxOf(remoteParts.size, currentParts.size)
  for (i in 0 until maxLen) {
    val r = remoteParts.getOrNull(i) ?: 0
    val c = currentParts.getOrNull(i) ?: 0
    if (r != c) return r - c
  }
  return 0
}

private fun parseSemver(version: String): List<Int> {
  val cleaned = stripVersionPrefix(version).replace(Regex("[^0-9.]+"), ".")
  return cleaned.split('.').mapNotNull { it.toIntOrNull() }
}
