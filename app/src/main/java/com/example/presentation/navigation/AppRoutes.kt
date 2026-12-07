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
    const val ADMIN_REDIRECT = "admin"
    const val LOGIN_REDIRECT_ARG = "redirectTo"
    const val LOGIN_BASE = "auth/login"
    const val LOGIN = "$LOGIN_BASE?$LOGIN_REDIRECT_ARG={$LOGIN_REDIRECT_ARG}"
    const val REGISTER_BASE = "auth/register"
    const val REGISTER = "$REGISTER_BASE?$LOGIN_REDIRECT_ARG={$LOGIN_REDIRECT_ARG}"
    const val FORGOT_PASSWORD = "auth/forgot-password"
    const val ADMIN_DASHBOARD = "admin/dashboard"
    const val ADMIN_EDITOR_ARG = "resourceId"
    const val ADMIN_EDITOR = "admin/editor?$ADMIN_EDITOR_ARG={$ADMIN_EDITOR_ARG}"

    fun login(redirectTo: String? = null): String {
        val clean = redirectTo?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean != null) "$LOGIN_BASE?$LOGIN_REDIRECT_ARG=$clean" else LOGIN_BASE
    }

    fun register(redirectTo: String? = null): String {
        val clean = redirectTo?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean != null) "$REGISTER_BASE?$LOGIN_REDIRECT_ARG=$clean" else REGISTER_BASE
    }

    fun library(section: LibrarySection = LibrarySection.BOOKMARKS): String =
        "$LIBRARY_BASE?section=${section.name}"

    fun category(type: ContentType): String = "category/${type.name}"

    fun detail(contentId: String): String = "detail/${contentId.trim()}"

    fun adminEditor(resourceId: String? = null): String {
        val clean = resourceId?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean != null) {
            "admin/editor?$ADMIN_EDITOR_ARG=$clean"
        } else {
            "admin/editor"
        }
    }

    fun extractDetailContentId(route: String?): String? {
        val value = route?.takeIf { it.startsWith("detail/") }?.removePrefix("detail/")?.trim()
        return value?.takeIf { it.isNotEmpty() && it != "{$DETAIL_CONTENT_ID_ARG}" }
    }
}
