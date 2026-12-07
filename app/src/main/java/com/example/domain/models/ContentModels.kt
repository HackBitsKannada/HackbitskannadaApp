package com.example.domain.models

import java.util.Locale

enum class ContentType {
    VIDEO,
    TOOL,
    EBOOK,
    APPLICATION,
}

enum class TechTrack {
    ANDROID,
    CYBERSECURITY,
    LINUX,
    PYTHON,
    WEB,
}

enum class DifficultyLevel {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED,
}

enum class ContentLanguage {
    KANNADA,
    ENGLISH,
    BILINGUAL,
}

enum class ThumbnailArt {
    EDITORIAL_HERO,
    VIDEO_CRAFT,
    SECURITY_LAB,
    EBOOK_EDITION,
}

data class CategoryRecord(
    val id: Long,
    val slug: String,
    val contentType: ContentType,
    val titleEn: String,
    val titleKn: String,
    val descriptionEn: String,
    val descriptionKn: String,
    val sortOrder: Int = 0,
    val isPublished: Boolean = true,
) {
    fun localizedTitle(isKannada: Boolean): String = if (isKannada && titleKn.isNotBlank()) titleKn else titleEn
    fun localizedDescription(isKannada: Boolean): String = if (isKannada && descriptionKn.isNotBlank()) descriptionKn else descriptionEn
}

data class ContentItem(
    val id: String,
    val type: ContentType,
    val track: TechTrack? = null,
    val level: DifficultyLevel? = null,
    val language: ContentLanguage? = null,
    val titleEn: String,
    val titleKn: String,
    val subtitleEn: String,
    val subtitleKn: String,
    val summaryEn: String,
    val summaryKn: String,
    val descriptionEn: String,
    val descriptionKn: String,
    val highlightsEn: List<String>,
    val highlightsKn: List<String>,
    val author: String,
    val publishedDate: String,
    val metricLabel: String,
    val formatLabel: String,
    val priceInr: Double,
    val isFeaturedEditorial: Boolean = false,
    val isPopular: Boolean = false,
    val thumbnailArt: ThumbnailArt,
    val externalUrl: String,
    val tags: List<String>,
    val categoryId: Long? = null,
    val thumbnailUrl: String? = null,
    val storageBucket: String? = null,
    val storagePath: String? = null,
    val isPublished: Boolean = true,
) {
    val isFree: Boolean get() = priceInr <= 0.0

    fun formatInrAmount(): String = priceInr.formatInrPrice()

    fun localizedTitle(isKannada: Boolean): String = if (isKannada && titleKn.isNotBlank()) titleKn else titleEn
    fun localizedSubtitle(isKannada: Boolean): String = if (isKannada && subtitleKn.isNotBlank()) subtitleKn else subtitleEn
    fun localizedSummary(isKannada: Boolean): String = if (isKannada && summaryKn.isNotBlank()) summaryKn else summaryEn
    fun localizedDescription(isKannada: Boolean): String = if (isKannada && descriptionKn.isNotBlank()) descriptionKn else descriptionEn
    fun localizedPreviewText(isKannada: Boolean): String =
        localizedSummary(isKannada).ifBlank { localizedDescription(isKannada) }
    fun localizedHighlights(isKannada: Boolean): List<String> =
        if (isKannada && highlightsKn.isNotEmpty()) highlightsKn else highlightsEn
}

fun Double.formatInrPrice(): String {
    val safe = coerceAtLeast(0.0)
    return if (safe % 1.0 == 0.0) {
        safe.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", safe)
    }
}

data class EditorialNotification(
    val id: String,
    val titleEn: String,
    val titleKn: String,
    val bodyEn: String,
    val bodyKn: String,
    val timestampLabel: String,
    val targetContentId: String?,
    val isUnread: Boolean,
)

sealed class BackendFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {
    data object NotConfigured : BackendFailure("Supabase URL and anon key are not configured.")
    data object Offline : BackendFailure("Device is offline. Please check your internet connection.")
    data object AuthRequired : BackendFailure("Please sign in with your HackBitsKannada account to continue.")
    data class Unauthorized(val details: String) : BackendFailure(details)
    data class Validation(val details: String) : BackendFailure(details)
    data class NotFound(val details: String) : BackendFailure(details)
    data class Server(val statusCode: Int, val details: String) : BackendFailure(details)
    data class Network(val details: String, val rootCause: Throwable? = null) : BackendFailure(details, rootCause)
}

sealed interface ResourceLoadState {
    data object Idle : ResourceLoadState
    data object Loading : ResourceLoadState
    data object Ready : ResourceLoadState
    data object NotConfigured : ResourceLoadState
    data class Offline(val hasCachedData: Boolean) : ResourceLoadState
    data class Error(val failure: BackendFailure, val hasCachedData: Boolean) : ResourceLoadState
}
