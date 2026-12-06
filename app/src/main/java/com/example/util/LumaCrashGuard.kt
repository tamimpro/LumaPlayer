package com.example.util

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * Process-wide defensive utilities to prevent crashes from malformed stream URLs,
 * illegal HTTP header characters, expired SAF permissions, or unexpected coroutine errors.
 */
object LumaCrashGuard {

    @PublishedApi
    internal const val TAG = "LumaCrashGuard"

    fun coroutineExceptionHandler(scopeTag: String): CoroutineExceptionHandler =
        CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Recovered uncaught coroutine error in $scopeTag", throwable)
        }

    /**
     * OkHttp strictly rejects control characters (CR/LF/NUL) or non-ASCII characters in HTTP
     * header names and values with IllegalArgumentException. Sanitize every pair before use.
     */
    fun sanitizeHttpHeaders(raw: Map<String, String>): MutableMap<String, String> {
        val clean = linkedMapOf<String, String>()
        for ((k, v) in raw) {
            val safeKey = k.trim().filter { ch -> ch.code in 0x21..0x7E && ch != ':' }
            val safeVal = v.trim().filter { ch -> ch == '\t' || ch.code in 0x20..0x7E }
            if (safeKey.isNotEmpty() && safeVal.isNotEmpty()) {
                clean[safeKey] = safeVal
            }
        }
        return clean
    }

    fun sanitizeUserAgent(raw: String?, fallback: String): String {
        val candidate = raw.orEmpty().trim().filter { ch -> ch.code in 0x20..0x7E }
        return candidate.ifBlank { fallback }
    }

    /**
     * Safely parses network & local URIs, automatically escaping raw spaces inside HTTP/RTSP links
     * (common on direct-download movie hosts) so OkHttp / Media3 never fail to parse the URL.
     */
    fun safeParseMediaUri(raw: String): Uri {
        val trimmed = raw.trim()
        val lower = trimmed.lowercase()
        val normalized = if (
            lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://")
        ) {
            trimmed.replace(" ", "%20")
        } else {
            trimmed
        }
        return runCatching { Uri.parse(normalized) }.getOrDefault(Uri.EMPTY)
    }

    inline fun <T> safely(tag: String, fallback: T, block: () -> T): T {
        return try {
            block()
        } catch (t: Throwable) {
            Log.w(TAG, "Safely absorbed error in $tag: ${t.message}")
            fallback
        }
    }

    inline fun safelyRun(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            Log.w(TAG, "Safely absorbed error in $tag: ${t.message}")
        }
    }
}
