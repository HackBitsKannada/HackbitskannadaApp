package com.example.data.remote

import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentLanguage
import com.example.domain.models.ContentType
import com.example.domain.models.DifficultyLevel
import com.example.domain.models.TechTrack
import com.example.domain.models.ThumbnailArt
import com.example.domain.models.UserProfile
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthSignInRequestDto(
    val email: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class AuthSignUpDataDto(
    @Json(name = "full_name") val fullName: String,
)

@JsonClass(generateAdapter = true)
data class AuthSignUpRequestDto(
    val email: String,
    val password: String,
    val data: AuthSignUpDataDto? = null,
)

@JsonClass(generateAdapter = true)
data class AuthRefreshRequestDto(
    @Json(name = "refresh_token") val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class AuthRecoverRequestDto(
    val email: String,
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: String? = null,
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null,
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Long? = null,
    @Json(name = "expires_at") val expiresAt: Long? = null,
    val user: AuthUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseErrorDto(
    val error: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null,
    val message: String? = null,
    val msg: String? = null,
    val hint: String? = null,
    val details: String? = null,
) {
    fun readableMessage(): String? =
        listOfNotNull(errorDescription, message, msg, error, details)
            .firstOrNull { it.isNotBlank() }
}

@JsonClass(generateAdapter = true)
data class CategoryDto(
    val id: Long,
    val slug: String? = null,
    @Json(name = "content_type") val contentType: String? = null,
    @Json(name = "title_en") val titleEn: String? = null,
    @Json(name = "title_kn") val titleKn: String? = null,
    @Json(name = "description_en") val descriptionEn: String? = null,
    @Json(name = "description_kn") val descriptionKn: String? = null,
    @Json(name = "sort_order") val sortOrder: Int? = null,
    @Json(name = "is_published") val isPublished: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ResourceDto(
    val id: String,
    @Json(name = "category_id") val categoryId: Long? = null,
    @Json(name = "content_type") val contentType: String? = null,
    @Json(name = "tech_track") val techTrack: String? = null,
    @Json(name = "difficulty_level") val difficultyLevel: String? = null,
    @Json(name = "content_language") val contentLanguage: String? = null,
    val title: String? = null,
    @Json(name = "title_en") val titleEn: String? = null,
    @Json(name = "title_kn") val titleKn: String? = null,
    @Json(name = "subtitle_en") val subtitleEn: String? = null,
    @Json(name = "subtitle_kn") val subtitleKn: String? = null,
    @Json(name = "summary_en") val summaryEn: String? = null,
    @Json(name = "summary_kn") val summaryKn: String? = null,
    val description: String? = null,
    @Json(name = "description_en") val descriptionEn: String? = null,
    @Json(name = "description_kn") val descriptionKn: String? = null,
    @Json(name = "highlights_en") val highlightsEn: List<String>? = null,
    @Json(name = "highlights_kn") val highlightsKn: List<String>? = null,
    val author: String? = null,
    @Json(name = "published_date") val publishedDate: String? = null,
    @Json(name = "metric_label") val metricLabel: String? = null,
    @Json(name = "format_label") val formatLabel: String? = null,
    @Json(name = "price_inr") val priceInr: Double? = null,
    @Json(name = "is_featured_editorial") val isFeaturedEditorial: Boolean? = null,
    @Json(name = "is_popular") val isPopular: Boolean? = null,
    @Json(name = "thumbnail_art") val thumbnailArt: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @Json(name = "storage_bucket") val storageBucket: String? = null,
    @Json(name = "storage_path") val storagePath: String? = null,
    @Json(name = "external_url") val externalUrl: String? = null,
    @Json(name = "content_url") val contentUrl: String? = null,
    val tags: List<String>? = null,
    @Json(name = "is_published") val isPublished: Boolean? = null,
    @Json(name = "created_at") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class AdminResourceWriteDto(
    @Json(name = "category_id") val categoryId: Long,
    @Json(name = "content_type") val contentType: String,
    val title: String,
    @Json(name = "title_en") val titleEn: String,
    @Json(name = "title_kn") val titleKn: String,
    val description: String,
    @Json(name = "description_en") val descriptionEn: String,
    @Json(name = "description_kn") val descriptionKn: String,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @Json(name = "external_url") val externalUrl: String? = null,
    @Json(name = "content_url") val contentUrl: String? = null,
    @Json(name = "price_inr") val priceInr: Double,
    @Json(name = "is_published") val isPublished: Boolean,
)

@JsonClass(generateAdapter = true)
data class AdminResourcePublishPatchDto(
    @Json(name = "is_published") val isPublished: Boolean,
)

@JsonClass(generateAdapter = true)
data class ProfileDto(
    val id: String,
    @Json(name = "display_name") val displayName: String? = null,
    val handle: String? = null,
    val email: String? = null,
    @Json(name = "role_label_en") val roleLabelEn: String? = null,
    @Json(name = "role_label_kn") val roleLabelKn: String? = null,
    @Json(name = "bio_en") val bioEn: String? = null,
    @Json(name = "bio_kn") val bioKn: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    val role: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProfileUpsertDto(
    val id: String,
    @Json(name = "display_name") val displayName: String,
    val handle: String,
    val email: String,
    @Json(name = "bio_en") val bioEn: String,
    @Json(name = "bio_kn") val bioKn: String,
)

@JsonClass(generateAdapter = true)
data class BookmarkDto(
    val id: String? = null,
    @Json(name = "user_id") val userId: String,
    @Json(name = "resource_id") val resourceId: String,
    @Json(name = "created_at") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class BookmarkInsertDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "resource_id") val resourceId: String,
)

@JsonClass(generateAdapter = true)
data class StorageSignRequestDto(
    val expiresIn: Int = 300,
)

@JsonClass(generateAdapter = true)
data class StorageSignedUrlResponseDto(
    @Json(name = "signedURL") val signedUrl: String? = null,
)

fun CategoryDto.toDomain(): CategoryRecord {
    val mappedType = ContentType.entries.firstOrNull {
        it.name.equals(contentType.orEmpty().trim(), ignoreCase = true)
    } ?: when (slug?.lowercase()) {
        "videos", "youtube-videos", "youtube_videos" -> ContentType.VIDEO
        "tools" -> ContentType.TOOL
        "ebooks", "e-books" -> ContentType.EBOOK
        "apps", "applications" -> ContentType.APPLICATION
        else -> ContentType.EBOOK
    }
    return CategoryRecord(
        id = id,
        slug = slug.orEmpty().ifBlank { mappedType.name.lowercase() },
        contentType = mappedType,
        titleEn = titleEn.orEmpty().ifBlank { mappedType.name },
        titleKn = titleKn.orEmpty().ifBlank { titleEn.orEmpty() },
        descriptionEn = descriptionEn.orEmpty(),
        descriptionKn = descriptionKn.orEmpty().ifBlank { descriptionEn.orEmpty() },
        sortOrder = sortOrder ?: 0,
        isPublished = isPublished ?: true,
    )
}

fun ResourceDto.toDomain(config: SupabaseConfig): ContentItem {
    val parsedType = ContentType.entries.firstOrNull {
        it.name.equals(contentType.orEmpty().trim(), ignoreCase = true)
    } ?: ContentType.EBOOK
    val parsedTrack = TechTrack.entries.firstOrNull {
        it.name.equals(techTrack.orEmpty().trim(), ignoreCase = true)
    }
    val parsedLevel = DifficultyLevel.entries.firstOrNull {
        it.name.equals(difficultyLevel.orEmpty().trim(), ignoreCase = true)
    }
    val parsedLanguage = ContentLanguage.entries.firstOrNull {
        it.name.equals(contentLanguage.orEmpty().trim(), ignoreCase = true)
    }
    val fallbackArt = when (parsedType) {
        ContentType.VIDEO -> ThumbnailArt.VIDEO_CRAFT
        ContentType.TOOL -> ThumbnailArt.SECURITY_LAB
        ContentType.EBOOK -> ThumbnailArt.EBOOK_EDITION
        ContentType.APPLICATION -> ThumbnailArt.EDITORIAL_HERO
    }
    val parsedArt = ThumbnailArt.entries.firstOrNull {
        it.name.equals(thumbnailArt.orEmpty().trim(), ignoreCase = true)
    } ?: fallbackArt

    val resolvedThumbUrl = SupabaseConfig.sanitizeExternalUrl(thumbnailUrl)
        ?: thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() && it.contains('/') }?.let { path ->
            val parts = path.trimStart('/').split('/', limit = 2)
            if (parts.size == 2) config.resolveStoragePublicUrl(parts[0], parts[1]) else null
        }

    val fallbackTitle = title?.trim()?.takeIf { it.isNotEmpty() }
    val safeTitleEn = titleEn?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle ?: "Untitled Resource"
    val safeTitleKn = titleKn?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle ?: safeTitleEn
    val cleanSubtitleEn = subtitleEn?.trim().orEmpty()
    val cleanSubtitleKn = subtitleKn?.trim()?.takeIf { it.isNotEmpty() } ?: cleanSubtitleEn
    val cleanSummaryEn = summaryEn?.trim().orEmpty()
    val cleanSummaryKn = summaryKn?.trim()?.takeIf { it.isNotEmpty() } ?: cleanSummaryEn
    val fallbackDescription = description?.trim()?.takeIf { it.isNotEmpty() }
    val safeDescriptionEn = descriptionEn?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackDescription.orEmpty()
    val safeDescriptionKn = descriptionKn?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackDescription ?: safeDescriptionEn
    val cleanHighlightsEn = highlightsEn.orEmpty().mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
    val cleanHighlightsKn = highlightsKn.orEmpty().mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
        .ifEmpty { cleanHighlightsEn }
    val cleanTags = tags.orEmpty().mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
    val resolvedPublishedDate = formatResourceDisplayDate(publishedDate)
        ?: formatResourceDisplayDate(createdAt)
        ?: ""

    return ContentItem(
        id = id,
        type = parsedType,
        track = parsedTrack,
        level = parsedLevel,
        language = parsedLanguage,
        titleEn = safeTitleEn,
        titleKn = safeTitleKn,
        subtitleEn = cleanSubtitleEn,
        subtitleKn = cleanSubtitleKn,
        summaryEn = cleanSummaryEn,
        summaryKn = cleanSummaryKn,
        descriptionEn = safeDescriptionEn,
        descriptionKn = safeDescriptionKn,
        highlightsEn = cleanHighlightsEn,
        highlightsKn = cleanHighlightsKn,
        author = author?.trim().orEmpty(),
        publishedDate = resolvedPublishedDate,
        metricLabel = metricLabel?.trim().orEmpty(),
        formatLabel = formatLabel?.trim().orEmpty(),
        priceInr = (priceInr ?: 0.0).coerceAtLeast(0.0),
        isFeaturedEditorial = isFeaturedEditorial ?: false,
        isPopular = isPopular ?: false,
        thumbnailArt = parsedArt,
        externalUrl = (SupabaseConfig.sanitizeExternalUrl(externalUrl)
            ?: SupabaseConfig.sanitizeExternalUrl(contentUrl)).orEmpty(),
        tags = cleanTags,
        categoryId = categoryId,
        thumbnailUrl = resolvedThumbUrl,
        storageBucket = storageBucket?.trim()?.takeIf { it.isNotEmpty() },
        storagePath = storagePath?.trim()?.takeIf { it.isNotEmpty() },
        isPublished = isPublished ?: false,
    )
}

private val ISO_DATE_PREFIX_REGEX = Regex("^(\\d{4}-\\d{2}-\\d{2})(?:T.*)?$")

internal fun formatResourceDisplayDate(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = ISO_DATE_PREFIX_REGEX.matchEntire(trimmed) ?: return trimmed
    return try {
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val date = parser.parse(match.groupValues[1]) ?: return match.groupValues[1]
        java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(date)
    } catch (_: Throwable) {
        match.groupValues[1]
    }
}

fun ProfileDto.toDomain(fallbackEmail: String? = null): UserProfile {
    val resolvedEmail = email?.trim()?.takeIf { it.isNotBlank() } ?: fallbackEmail.orEmpty()
    val derivedName = displayName?.trim()?.takeIf { it.isNotBlank() }
        ?: resolvedEmail.substringBefore("@").ifBlank { "HackBits Learner" }
    val derivedHandle = handle?.trim()?.takeIf { it.isNotBlank() }
        ?: "@${resolvedEmail.substringBefore("@").lowercase().ifBlank { "learner" }}"
    val cleanBioEn = bioEn?.trim().orEmpty()
    val cleanBioKn = bioKn?.trim()?.takeIf { it.isNotBlank() } ?: cleanBioEn
    return UserProfile(
        id = id,
        displayName = derivedName,
        handle = derivedHandle,
        email = resolvedEmail,
        roleLabelEn = roleLabelEn?.trim().orEmpty(),
        roleLabelKn = roleLabelKn?.trim()?.takeIf { it.isNotBlank() } ?: roleLabelEn?.trim().orEmpty(),
        bioEn = cleanBioEn,
        bioKn = cleanBioKn,
        avatarUrl = SupabaseConfig.sanitizeExternalUrl(avatarUrl),
        role = role?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: "learner",
    )
}
