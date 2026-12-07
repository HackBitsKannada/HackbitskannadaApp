package com.example.data.repositories

import com.example.data.local.PreferencesStorage
import com.example.domain.models.AppLanguage
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserPreferences
import com.example.domain.models.UserProfile
import com.example.domain.repositories.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class UserPreferencesRepositoryImpl(
    private val storage: PreferencesStorage,
) : UserPreferencesRepository {

    private val profileFlow = MutableStateFlow(
        UserProfile(
            id = "local_learner_01",
            displayName = "Prajwal Gowda",
            handle = "@prajwal_dev",
            email = "learner@hackbitskannada.in",
            roleLabelEn = "Android & Security Learner",
            roleLabelKn = "Android ಮತ್ತು ಸೆಕ್ಯುರಿಟಿ ಕಲಿಯುವವರು",
            bioEn = "Exploring Kotlin, Jetpack Compose, and defensive Linux engineering in Kannada.",
            bioKn = "ಕನ್ನಡದಲ್ಲಿ Kotlin, Jetpack Compose ಮತ್ತು Linux ಸೆಕ್ಯುರಿಟಿ ಅಭ್ಯಾಸ ಮಾಡುತ್ತಿದ್ದೇನೆ.",
        ),
    )

    override fun observePreferences(): Flow<UserPreferences> = storage.preferencesFlow

    override fun observeUserProfile(): Flow<UserProfile> = profileFlow

    override suspend fun setLanguage(language: AppLanguage) {
        storage.setLanguage(language)
    }

    override suspend fun setTheme(theme: ThemePreference) {
        storage.setTheme(theme)
    }

    override suspend fun setNotifyNewReleases(enabled: Boolean) {
        storage.setNotifyNewReleases(enabled)
    }

    override suspend fun setNotifySecurityAdvisories(enabled: Boolean) {
        storage.setNotifySecurityAdvisories(enabled)
    }

    override suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        storage.setWifiOnlyDownloads(enabled)
    }
}
