package com.example.util

import java.net.URI

/**
 * Validates outbound external URLs and webhook endpoints before leaving the app.
 * Enforces strict HTTPS-only transport and blocks private/loopback/metadata IP ranges.
 */
object ExternalUrlGuard {

    private val BLOCKED_HOSTS = setOf(
        "localhost",
        "127.0.0.1",
        "0.0.0.0",
        "169.254.169.254",
        "::1"
    )

    private val IPV4_PRIVATE_REGEX = Regex(
        "^(?:10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|192\\.168\\.\\d{1,3}\\.\\d{1,3}|172\\.(?:1[6-9]|2\\d|3[0-1])\\.\\d{1,3}\\.\\d{1,3}|127\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|169\\.254\\.\\d{1,3}\\.\\d{1,3})$"
    )

    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (clean.isBlank() || clean.length > 2048) return false
        val uri = runCatching { URI(clean) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.trim()?.lowercase().orEmpty()
        if (host.isBlank()) return false
        if (host in BLOCKED_HOSTS || IPV4_PRIVATE_REGEX.matches(host)) return false
        if (host.endsWith(".local") || host.endsWith(".internal")) return false
        return true
    }

    fun isSafeWhatsAppGroupUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (!isSafeHttpsUrl(clean)) return false
        val host = runCatching { URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "chat.whatsapp.com" || host == "wa.me" || host == "api.whatsapp.com"
    }

    fun isSafeGoogleMapsUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (!isSafeHttpsUrl(clean)) return false
        val host = runCatching { URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "maps.google.com" || host == "www.google.com" || host == "maps.app.goo.gl"
    }
}
