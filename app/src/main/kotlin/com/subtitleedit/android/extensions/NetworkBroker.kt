package com.subtitleedit.android.extensions

import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

internal object NetworkBroker {
  // Resolve once through OkHttp, and connect only to public IPv4 addresses.
  internal fun allowed(bytes: ByteArray): Boolean {
    if (bytes.size != 4) return false
    val a = bytes[0].toInt() and 255
    val b = bytes[1].toInt() and 255
    return a in 1..223 && a != 10 && a != 127 && !(a == 169 && b == 254) &&
      !(a == 172 && b in 16..31) && !(a == 192 && b in listOf(0,168)) &&
      !(a == 100 && b in 64..127) && !(a == 198 && b in 18..19)
  }

  private val client by lazy {
    OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
      .dns(object : Dns {
        override fun lookup(hostname: String) =
          Dns.SYSTEM.lookup(hostname).filter { allowed(it.address) }.also { require(it.isNotEmpty()) }
      })
      .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
      .callTimeout(25,TimeUnit.SECONDS).build()
  }

  fun post(url: String, json: String, key: String): String {
    require(key.length <= 256 && key.all { it.code in 33..126 })
    val request = Request.Builder().url(url).post(json.toRequestBody("application/json".toMediaType()))
    if (key.isNotEmpty()) request.header("Authorization","Bearer $key")
    client.newCall(request.build()).execute().use { response ->
      if (!response.isSuccessful) throw ExtensionFailure("Service error (${response.code})","خطأ في الخدمة (${response.code})")
      val raw = requireNotNull(response.body).byteStream().use(ExtensionApi::bounded)
      kotlinx.serialization.json.Json.parseToJsonElement(raw)
      return raw
    }
  }
}
