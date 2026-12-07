package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.AppLanguage
import com.example.domain.models.EditorialNotification
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserPreferences
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppSettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val contentRepository: ContentRepository,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.observePreferences()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences(),
        )

    val notifications: StateFlow<List<EditorialNotification>> = contentRepository.observeNotifications()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { it.isUnread } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setTheme(theme) }
    }

    fun setNotifyNewReleases(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyNewReleases(enabled) }
    }

    fun setNotifySecurityAdvisories(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifySecurityAdvisories(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { contentRepository.markAllNotificationsRead() }
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val contentRepository: ContentRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppSettingsViewModel(preferencesRepository, contentRepository) as T
    }
}
