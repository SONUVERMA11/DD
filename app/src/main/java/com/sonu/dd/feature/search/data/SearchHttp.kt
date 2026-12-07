package com.sonu.dd.feature.search.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpStatusException(val code: Int, url: String) : IOException("HTTP $code for $url")

/** Suspends on an OkHttp call; cancelling the coroutine cancels the request. */
suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) cont.resume(response) else response.close()
        }

        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }
    })
    cont.invokeOnCancellation { runCatching { cancel() } }
}

/**
 * Shared HTTP helper for all search providers: async, cancellable, with
 * mirror fallback that remembers the last mirror that worked.
 */
@Singleton
class SearchHttp @Inject constructor(
    val client: OkHttpClient,
) {
    private val workingMirror = ConcurrentHashMap<String, String>()

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String {
        val request = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        client.newCall(request).await().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code, url)
            return response.body?.string().orEmpty()
        }
    }

    suspend fun postJson(url: String, json: String): String {
        val request = Request.Builder()
            .url(url)
            .post(json.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()
        client.newCall(request).await().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code, url)
            return response.body?.string().orEmpty()
        }
    }

    /**
     * Runs [block] against each mirror base URL until one succeeds (returns a non-empty result).
     * The mirror that worked is tried first next time.
     */
    suspend fun <T> withMirrors(
        key: String,
        mirrors: List<String>,
        isGood: (T) -> Boolean = { true },
        block: suspend (base: String) -> T,
    ): T {
        val preferred = workingMirror[key]
        val ordered = if (preferred != null && preferred in mirrors) listOf(preferred) + (mirrors - preferred) else mirrors
        var lastError: Throwable? = null
        var lastResult: T? = null
        for (base in ordered) {
            try {
                val result = block(base)
                lastResult = result
                if (isGood(result)) {
                    workingMirror[key] = base
                    return result
                }
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                lastError = e
            }
        }
        @Suppress("UNCHECKED_CAST")
        return lastResult ?: throw (lastError ?: IOException("All mirrors failed for $key"))
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Parsing helpers shared by providers
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

fun String.urlEncode(): String = URLEncoder.encode(this, "UTF-8")

private val HASH_REGEX = Regex("(?:btih:|/)([a-fA-F0-9]{40})(?![a-fA-F0-9])")

/** Extracts a 40-char hex info-hash from a magnet, a .torrent URL or any string; "" if none. */
fun extractInfoHash(text: String?): String {
    if (text.isNullOrBlank()) return ""
    HASH_REGEX.find(text)?.let { return it.groupValues[1].lowercase() }
    val trimmed = text.trim()
    return if (trimmed.length == 40 && trimmed.all { it.isLetterOrDigit() }) trimmed.lowercase() else ""
}

/** Parses "1.4 GB", "700 MiB", "1,234 KB" etc. into bytes. */
fun parseSize(sizeText: String?): Long {
    if (sizeText.isNullOrBlank()) return 0L
    val cleaned = sizeText.replace(",", "").replace(" ", " ").trim().uppercase()
    val number = Regex("[0-9]+(?:\\.[0-9]+)?").find(cleaned)?.value?.toDoubleOrNull() ?: return 0L
    val multiplier = when {
        "TB" in cleaned || "TIB" in cleaned -> 1024.0 * 1024 * 1024 * 1024
        "GB" in cleaned || "GIB" in cleaned -> 1024.0 * 1024 * 1024
        "MB" in cleaned || "MIB" in cleaned -> 1024.0 * 1024
        "KB" in cleaned || "KIB" in cleaned -> 1024.0
        else -> 1.0
    }
    return (number * multiplier).toLong()
}

fun parseCount(text: String?): Int =
    text?.replace(",", "")?.trim()?.toIntOrNull() ?: 0
