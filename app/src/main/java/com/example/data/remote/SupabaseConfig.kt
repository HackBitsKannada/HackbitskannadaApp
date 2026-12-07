package com.example.data.remote

import java.net.URI

/**
 * Android client configuration for Supabase.
 *
 * Replace the two placeholder values below with your project's public values from:
 * Supabase Dashboard -> Project Settings -> Data API / API Keys.
 *
 * SECURITY:
 * - Only enter your Project URL and your PUBLIC publishable key (`sb_publishable_...` or `anon` key).
 * - NEVER enter a Supabase secret key (`sb_secret_...`) or `service_role` key in an Android app.
 * - Keep Row Level Security (RLS) enabled on all PostgreSQL tables.
 */
object SupabaseClientConfig {
    const val PROJECT_URL: String = "https://oqiehalwjmrvlgedqmuw.supabase.co"
    const val PUBLISHABLE_KEY: String = "sb_publishable_90oB-gFH7HnX1HbUVWss3g_YiKOkaMb"
    const val PASSWORD_RESET_REDIRECT_URL: String = "https://hackbitskannada.in/auth/reset-password"
}

data class SupabaseConfig(
    val rawUrl: String,
    val rawAnonKey: String,
    val allowHttpForTesting: Boolean = false,
) {
    val normalizedBaseUrl: String? by lazy {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed.contains("YOUR_PROJECT_ID", ignoreCase = true)) {
            return@lazy null
        }
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return@lazy null
        val scheme = parsed.scheme?.lowercase()
        val host = parsed.host?.lowercase()
        val validScheme = if (allowHttpForTesting) {
            scheme == "https" || scheme == "http"
        } else {
            scheme == "https"
        }
        if (!validScheme || host.isNullOrBlank()) null else "$trimmed/"
    }

    val anonKey: String? by lazy {
        val trimmed = rawAnonKey.trim()
        if (
            trimmed.isEmpty() ||
            trimmed.contains("YOUR_SUPABASE", ignoreCase = true) ||
            trimmed.contains("service_role", ignoreCase = true) ||
            trimmed.startsWith("sb_secret_", ignoreCase = true)
        ) {
            null
        } else {
            trimmed
        }
    }

    val publishableKey: String?
        get() = anonKey

    val host: String? by lazy {
        normalizedBaseUrl?.let { runCatching { URI(it).host?.lowercase() }.getOrNull() }
    }

    val isConfigured: Boolean
        get() = normalizedBaseUrl != null && publishableKey != null

    fun resolveStoragePublicUrl(bucket: String?, objectPath: String?): String? {
        val base = normalizedBaseUrl ?: return null
        val safeBucket = bucket?.trim()?.trim('/')?.takeIf { it.isNotEmpty() && !it.contains("..") } ?: return null
        val safePath = objectPath?.trim()?.trimStart('/')?.takeIf { it.isNotEmpty() && !it.contains("..") } ?: return null
        return "${base}storage/v1/object/public/$safeBucket/$safePath"
    }

    fun resolveSignedStorageUrl(signedPathOrUrl: String?): String? {
        val base = normalizedBaseUrl ?: return null
        val raw = signedPathOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (raw.startsWith("https://") || (allowHttpForTesting && raw.startsWith("http://"))) {
            return raw
        }
        val cleaned = raw.trimStart('/')
        return if (cleaned.startsWith("storage/v1/")) {
            "$base$cleaned"
        } else {
            "${base}storage/v1/$cleaned"
        }
    }

    companion object {
        fun fromClientConfig(): SupabaseConfig = SupabaseConfig(
            rawUrl = SupabaseClientConfig.PROJECT_URL,
            rawAnonKey = SupabaseClientConfig.PUBLISHABLE_KEY,
            allowHttpForTesting = false,
        )

        fun sanitizeExternalUrl(url: String?): String? {
            val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()
            return if ((scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()) {
                trimmed
            } else {
                null
            }
        }
    }
}
