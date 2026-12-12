package com.kirin.bilitv.core.network

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * 解压 `Content-Encoding: deflate` 响应（OkHttp 默认只透明识别 gzip）。
 * 对齐 MyTVB DeflateInterceptor。
 */
class DeflateInterceptor : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val response = chain.proceed(chain.request())
    if (response.header("Content-Encoding")?.contains("deflate", ignoreCase = true) != true) {
      return response
    }
    val body = response.body ?: return response
    return try {
      val compressed = body.bytes()
      val inflater = Inflater(true)
      val inflaterStream = InflaterInputStream(ByteArrayInputStream(compressed), inflater)
      val output = ByteArrayOutputStream()
      val buffer = ByteArray(4096)
      var read: Int
      while (inflaterStream.read(buffer).also { read = it } != -1) {
        output.write(buffer, 0, read)
      }
      inflaterStream.close()
      output.close()
      response.newBuilder()
        .removeHeader("Content-Encoding")
        .body(output.toByteArray().toResponseBody(body.contentType()))
        .build()
    } catch (e: Exception) {
      Log.w(TAG, "deflate decompress failed", e)
      response
    }
  }

  private companion object {
    const val TAG = "BiliDeflate"
  }
}
