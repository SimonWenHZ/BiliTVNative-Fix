package com.kirin.bilitv.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 下载最新 APK 并触发系统安装。
 */
class UpdateDownloader {

  private val client = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(120, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .build()

  /**
   * 下载 APK 到应用私有外部目录。
   *
   * @param onProgress 0..100 进度回调
   * @return 下载完成的 APK 文件
   */
  suspend fun download(
    context: Context,
    apkUrl: String,
    onProgress: (Int) -> Unit,
  ): File = withContext(Dispatchers.IO) {
    val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
    if (!targetDir.exists()) targetDir.mkdirs()
    val targetFile = File(targetDir, APK_FILE_NAME)
    if (targetFile.exists()) targetFile.delete()

    val request = Request.Builder()
      .url(apkUrl)
      .header("User-Agent", USER_AGENT)
      .get()
      .build()

    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) throw IllegalStateException("Download failed: ${response.code}")
      val body = response.body ?: throw IllegalStateException("Empty download body")
      val totalBytes = body.contentLength()
      var totalRead = 0L
      body.byteStream().use { input ->
        FileOutputStream(targetFile).use { output ->
          val buffer = ByteArray(8 * 1024)
          while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            totalRead += read
            if (totalBytes > 0) {
              val percent = (totalRead * 100 / totalBytes).toInt().coerceIn(0, 100)
              onProgress(percent)
            }
          }
          output.flush()
        }
      }
      if (totalBytes > 0 && totalRead != totalBytes) {
        throw IllegalStateException("Incomplete download: $totalRead/$totalBytes bytes")
      }
    }
    if (!isValidApk(context, targetFile)) {
      throw IllegalStateException("Downloaded APK is invalid or corrupted")
    }
    targetFile
  }

  /** 校验 APK 可被包管理器解析（结构完整、包名有效）。 */
  fun isValidApk(context: Context, apkFile: File): Boolean {
    if (!apkFile.exists() || apkFile.length() <= 0) return false
    val pkg = context.packageManager.getPackageArchiveInfo(
      apkFile.absolutePath,
      PackageManager.GET_META_DATA,
    ) ?: return false
    return !pkg.packageName.isNullOrBlank()
  }

  /** 触发系统安装器安装已下载的 APK。 */
  fun install(context: Context, apkFile: File) {
    val uri: Uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      apkFile,
    )
    val baseIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    // 部分电视上隐式 Intent 会被文件管理器抢先接收，需显式指定系统包安装程序。
    val installerPackages = listOf(
      "com.google.android.packageinstaller",
      "com.android.packageinstaller",
    )
    val pm = context.packageManager
    for (pkg in installerPackages) {
      val explicit = Intent(baseIntent).apply { setPackage(pkg) }
      if (explicit.resolveActivity(pm) != null) {
        context.startActivity(explicit)
        return
      }
    }
    context.startActivity(baseIntent)
  }

  private companion object {
    const val USER_AGENT = "BiliTVNative"
    const val APK_FILE_NAME = "bilitv-update.apk"
  }
}
