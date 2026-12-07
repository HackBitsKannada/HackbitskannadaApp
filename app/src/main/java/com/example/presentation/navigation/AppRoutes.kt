package com.example.presentation.navigation

import com.example.domain.models.ContentType
import com.example.domain.models.LibrarySection

object AppRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val LIBRARY_BASE = "library"
    const val LIBRARY = "library?section={section}"
    const val PROFILE = "profile"
    const val CATEGORY = "category/{type}"
    const val DETAIL_CONTENT_ID_ARG = "contentId"
    const val DETAIL = "detail/{$DETAIL_CONTENT_ID_ARG}"
    const val SETTINGS = "settings"

    fun library(section: LibrarySection = LibrarySection.BOOKMARKS): String =
        "$LIBRARY_BASE?section=${section.name}"

    fun category(type: ContentType): String = "category/${type.name}"

    fun detail(contentId: String): String = "detail/${contentId.trim()}"

    fun extractDetailContentId(route: String?): String? {
        val value = route?.takeIf { it.startsWith("detail/") }?.removePrefix("detail/")?.trim()
        return value?.takeIf { it.isNotEmpty() && it != "{$DETAIL_CONTENT_ID_ARG}" }
    }
}
