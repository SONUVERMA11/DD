package com.sonu.dd.core.util

import com.sonu.dd.feature.search.data.HttpStatusException
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Turns any exception into a sentence a person can act on. Many real failures
 * (connection closed early, native engine not running, missing files) carry a null
 * message, which used to surface in the UI as the word "null".
 */
fun Throwable.userMessage(): String {
    val chain = generateSequence(this) { it.cause }.take(6).toList()
    chain.firstOrNull { it is HttpStatusException }?.let { e ->
        return when ((e as HttpStatusException).code) {
            403, 503 -> "The site blocked the request (HTTP ${e.code}). It may need a browser check. Try another result."
            404, 410 -> "That file isn't on the site anymore (HTTP ${e.code}). Try another result."
            429 -> "The site is rate-limiting us. Wait a minute and try again."
            in 500..599 -> "The site is having problems (HTTP ${e.code}). Try again later."
            else -> "The site answered HTTP ${e.code}."
        }
    }
    chain.forEach { e ->
        when (e) {
            is UnknownHostException -> return "Can't reach the site. Check your connection, or turn on Secure DNS in Settings."
            is SocketTimeoutException, is InterruptedIOException -> return "The site took too long to answer. Try again."
            is SSLException -> return "Secure connection failed. Try Secure DNS or a proxy in Settings."
            is EOFException -> return "The connection closed before the file arrived. Try again."
            is ConnectException -> return "Couldn't connect to the site."
            is SocketException -> return "Network connection dropped. Try again."
            is FileNotFoundException -> return "The file or folder isn't available."
            is OutOfMemoryError -> return "Not enough memory to do that."
            is SecurityException -> return "Storage permission is missing. Allow it in system settings."
        }
    }
    val text = chain.firstNotNullOfOrNull { it.message?.trim()?.takeIf { m -> m.isNotBlank() && m != "null" } }
    return text ?: "Something went wrong (${chain.last().javaClass.simpleName}). Please try again."
}
