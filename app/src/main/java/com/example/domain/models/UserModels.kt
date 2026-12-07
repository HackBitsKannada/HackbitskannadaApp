package com.example.domain.models

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    KANNADA("kn");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserProfile(
    val id: String,
    val displayName: String,
    val handle: String,
    val email: String,
    val roleLabelEn: String,
    val roleLabelKn: String,
    val bioEn: String,
    val bioKn: String,
    val avatarUrl: String? = null,
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val notifyNewReleases: Boolean = true,
    val notifySecurityAdvisories: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
)
