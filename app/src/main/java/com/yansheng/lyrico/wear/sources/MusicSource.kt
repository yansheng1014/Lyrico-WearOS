package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HttpResponseData(
    val statusCode: Int,
    val body: String
)

interface HttpClientAdapter {
    suspend fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Long = 8_000L): HttpResponseData
    suspend fun postForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Long = 8_000L
    ): HttpResponseData
    suspend fun downloadBytes(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Long = 10_000L): ByteArray?
}

class OkHttpClientAdapter(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()
) : HttpClientAdapter {

    private fun clientFor(timeoutMs: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs + 2_000L, TimeUnit.MILLISECONDS)
            .build()
    }

    override suspend fun get(url: String, headers: Map<String, String>, timeoutMs: Long): HttpResponseData =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url(url).get()
                headers.forEach { (k, v) -> builder.header(k, v) }
                clientFor(timeoutMs).newCall(builder.build()).execute().use { resp ->
                    HttpResponseData(resp.code, resp.body.string())
                }
            } catch (_: Throwable) {
                HttpResponseData(0, "")
            }
        }

    override suspend fun postForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String>,
        timeoutMs: Long
    ): HttpResponseData = withContext(Dispatchers.IO) {
        try {
            val encoded = formEncode(form)
            val body = encoded.toRequestBody("application/x-www-form-urlencoded; charset=utf-8".toMediaType())
            val builder = Request.Builder().url(url).post(body)
            headers.forEach { (k, v) -> builder.header(k, v) }
            clientFor(timeoutMs).newCall(builder.build()).execute().use { resp ->
                HttpResponseData(resp.code, resp.body.string())
            }
        } catch (_: Throwable) {
            HttpResponseData(0, "")
        }
    }

    override suspend fun downloadBytes(url: String, headers: Map<String, String>, timeoutMs: Long): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url(url).get()
                headers.forEach { (k, v) -> builder.header(k, v) }
                clientFor(timeoutMs).newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body.bytes()
                    if (bytes.size > 8 * 1024 * 1024) null else bytes
                }
            } catch (_: Throwable) {
                null
            }
        }
}

interface MusicSource {
    val id: SourceId
    suspend fun search(keyword: String, limit: Int = 8, offset: Int = 0): List<SongCandidate>
    suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String?
}

internal fun urlEncode(value: String): String =
    URLEncoder.encode(value, "UTF-8").replace("+", "%20")

internal fun formEncode(params: Map<String, String>): String =
    params.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
