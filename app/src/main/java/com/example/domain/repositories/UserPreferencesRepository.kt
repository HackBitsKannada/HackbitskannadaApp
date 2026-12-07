package com.example.domain.repositories

import com.example.domain.models.AppLanguage
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserPreferences
import com.example.domain.models.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    fun observeUserProfile(): Flow<UserProfile>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setNotifyNewReleases(enabled: Boolean)
    suspend fun setNotifySecurityAdvisories(enabled: Boolean)
    suspend fun setWifiOnlyDownloads(enabled: Boolean)
}
