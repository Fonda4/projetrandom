package com.riftbound.vault.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpException(val statusCode: Int, message: String) : IOException(message)

/**
 * Coroutine-safe alternative to [runCatching] that always rethrows [CancellationException].
 */
suspend inline fun <T> suspendRunCatching(block: () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

class HttpClientHelper(
    val client: OkHttpClient = defaultOkHttpClient()
) {
    suspend fun getBytes(
        url: String,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = MAX_RESPONSE_BYTES
    ): ByteArray = suspendCancellableCoroutine { continuation ->
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }

        val call = client.newCall(requestBuilder.build())
        continuation.invokeOnCancellation { call.cancel() }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val safeUrl = sanitizeUrlForError(url)
                    if (!res.isSuccessful) {
                        if (!continuation.isCancelled) {
                            continuation.resumeWithException(
                                HttpException(
                                    statusCode = res.code,
                                    message = "HTTP ${res.code} sur $safeUrl"
                                )
                            )
                        }
                        return
                    }

                    val body = res.body
                    if (body == null) {
                        if (!continuation.isCancelled) continuation.resume(ByteArray(0))
                        return
                    }

                    val declaredLen = body.contentLength()
                    if (declaredLen > maxBytes) {
                        if (!continuation.isCancelled) {
                            continuation.resumeWithException(
                                IOException("Réponse HTTP trop volumineuse sur $safeUrl")
                            )
                        }
                        return
                    }

                    try {
                        val stream = body.byteStream()
                        val buffer = ByteArray(16 * 1024)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read == -1) break
                            total += read
                            if (total > maxBytes) {
                                throw IOException("Réponse HTTP dépassant la limite (${maxBytes / (1024 * 1024)} Mo) sur $safeUrl")
                            }
                            out.write(buffer, 0, read)
                        }
                        if (!continuation.isCancelled) {
                            continuation.resume(out.toByteArray())
                        }
                    } catch (e: IOException) {
                        if (!continuation.isCancelled) {
                            continuation.resumeWithException(e)
                        }
                    }
                }
            }
        })
    }

    suspend fun getString(
        url: String,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = MAX_RESPONSE_BYTES
    ): String = String(getBytes(url, headers, maxBytes), StandardCharsets.UTF_8)

    @OptIn(ExperimentalSerializationApi::class)
    suspend inline fun <reified T> getJson(
        url: String,
        json: Json,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = MAX_RESPONSE_BYTES
    ): T {
        val bytes = getBytes(url, headers, maxBytes)
        return ByteArrayInputStream(bytes).use { stream ->
            json.decodeFromStream<T>(stream)
        }
    }

    companion object {
        const val USER_AGENT = "RiftboundVault/2.0 (Android; PersonalCollectionTracker)"
        const val MAX_RESPONSE_BYTES = 15 * 1024 * 1024 // 15 MiB

        /**
         * Crée un HttpClientHelper avec cache HTTP activé.
         * @param cacheDir Répertoire pour le cache HTTP (genéralement context.cacheDir)
         */
        fun create(cacheDir: File): HttpClientHelper =
            HttpClientHelper(defaultOkHttpClient(cacheDir))

        fun sanitizeUrlForError(rawUrl: String): String {
            val parsed = rawUrl.toHttpUrlOrNull() ?: return rawUrl.substringBefore('?')
            return parsed.newBuilder()
                .query(null)
                .fragment(null)
                .username("")
                .password("")
                .build()
                .toString()
        }

        fun defaultOkHttpClient(cacheDir: File? = null): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .callTimeout(45, TimeUnit.SECONDS)

            // Add HTTP cache for GET JSON responses (50 Mo max)
            if (cacheDir != null) {
                val cache = Cache(File(cacheDir, "http_cache"), 50 * 1024 * 1024L)
                builder.cache(cache)
            }

            // Add exponential backoff retry interceptor for transient errors
            builder.addInterceptor(RetryInterceptor())

            return builder.build()
        }

        /**
         * Interceptor that retries transient HTTP errors (408, 429, 503, 504) with exponential backoff.
         * Max 3 retries with delays of 1s, 2s, 4s.
         */
        private class RetryInterceptor : Interceptor {
            override fun intercept(chain: Interceptor.Chain): Response {
                val request = chain.request()
                var response = chain.proceed(request)
                var retryCount = 0
                val maxRetries = 3

                while (isRetriable(response.code) && retryCount < maxRetries) {
                    response.close()
                    val delayMs = (1 shl retryCount) * 1000L // 1s, 2s, 4s
                    try {
                        Thread.sleep(delayMs)
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw IOException("Retry interrupted", e)
                    }
                    response = chain.proceed(request)
                    retryCount++
                }
                return response
            }

            private fun isRetriable(code: Int): Boolean =
                code == 408 || code == 429 || code == 503 || code == 504
        }
    }
}
