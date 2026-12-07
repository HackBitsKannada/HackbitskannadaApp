package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.models.AppLanguage
import com.example.domain.models.HistoryEntry
import com.example.domain.models.LibraryState
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hackBitsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hackbits_preferences"
)

data class PersistedAuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val expiresAtEpochSec: Long,
)

interface AuthSessionStore {
    val authSessionFlow: Flow<PersistedAuthSession?>
    suspend fun saveAuthSession(session: PersistedAuthSession)
    suspend fun clearAuthSession()
}

class PreferencesStorage(private val context: Context) : AuthSessionStore {

    private val syncPrefs = context.getSharedPreferences("hackbits_locale_sync", Context.MODE_PRIVATE)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME = stringPreferencesKey("app_theme")
        val NOTIFY_RELEASES = booleanPreferencesKey("notify_new_releases")
        val NOTIFY_SECURITY = booleanPreferencesKey("notify_security_advisories")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")

        val AUTH_ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        val AUTH_REFRESH_TOKEN = stringPreferencesKey("supabase_refresh_token")
        val AUTH_USER_ID = stringPreferencesKey("supabase_user_id")
        val AUTH_EMAIL = stringPreferencesKey("supabase_email")
        val AUTH_EXPIRES_AT = longPreferencesKey("supabase_expires_at")

        val LIBRARY_INITIALIZED = booleanPreferencesKey("library_initialized")
        val PURCHASED_IDS = stringSetPreferencesKey("purchased_ids")
        val DOWNLOADED_IDS = stringSetPreferencesKey("downloaded_ids")
        val SAVED_IDS = stringSetPreferencesKey("saved_ids")
        val BOOKMARKED_IDS = stringSetPreferencesKey("bookmarked_ids")
        val HISTORY_ENTRIES = stringPreferencesKey("history_entries_serialized")
    }

    fun getInitialLanguageSync(): AppLanguage {
        val code = syncPrefs.getString("language_code", AppLanguage.ENGLISH.code)
        return AppLanguage.fromCode(code)
    }

    override val authSessionFlow: Flow<PersistedAuthSession?> = context.hackBitsDataStore.data.map { prefs ->
        val access = prefs[Keys.AUTH_ACCESS_TOKEN]
        val refresh = prefs[Keys.AUTH_REFRESH_TOKEN]
        val userId = prefs[Keys.AUTH_USER_ID]
        val email = prefs[Keys.AUTH_EMAIL]
        val expiresAt = prefs[Keys.AUTH_EXPIRES_AT] ?: 0L
        if (!access.isNullOrBlank() && !refresh.isNullOrBlank() && !userId.isNullOrBlank()) {
            PersistedAuthSession(
                accessToken = access,
                refreshToken = refresh,
                userId = userId,
                email = email.orEmpty(),
                expiresAtEpochSec = expiresAt,
            )
        } else {
            null
        }
    }

    val preferencesFlow: Flow<UserPreferences> = context.hackBitsDataStore.data.map { prefs ->
        val language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: getInitialLanguageSync().code)
        val theme = prefs[Keys.THEME]?.let { name ->
            ThemePreference.entries.firstOrNull { it.name == name }
        } ?: ThemePreference.SYSTEM
        UserPreferences(
            language = language,
            theme = theme,
            notifyNewReleases = prefs[Keys.NOTIFY_RELEASES] ?: true,
            notifySecurityAdvisories = prefs[Keys.NOTIFY_SECURITY] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: true,
        )
    }

    val libraryStateFlow: Flow<LibraryState> = context.hackBitsDataStore.data.map { prefs ->
        val initialized = prefs[Keys.LIBRARY_INITIALIZED] ?: false
        if (!initialized) {
            LibraryState(
                purchasedIds = SampleCatalogDataSource.defaultPurchasedIds,
                downloadedIds = SampleCatalogDataSource.defaultDownloadedIds,
                savedIds = SampleCatalogDataSource.defaultSavedIds,
                bookmarkedIds = emptySet(),
                history = defaultHistoryEntries(),
            )
        } else {
            LibraryState(
                purchasedIds = prefs[Keys.PURCHASED_IDS] ?: emptySet(),
                downloadedIds = prefs[Keys.DOWNLOADED_IDS] ?: emptySet(),
                savedIds = prefs[Keys.SAVED_IDS] ?: emptySet(),
                bookmarkedIds = prefs[Keys.BOOKMARKED_IDS] ?: emptySet(),
                history = deserializeHistory(prefs[Keys.HISTORY_ENTRIES].orEmpty()),
            )
        }
    }

    override suspend fun saveAuthSession(session: PersistedAuthSession) {
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.AUTH_ACCESS_TOKEN] = session.accessToken
            prefs[Keys.AUTH_REFRESH_TOKEN] = session.refreshToken
            prefs[Keys.AUTH_USER_ID] = session.userId
            prefs[Keys.AUTH_EMAIL] = session.email
            prefs[Keys.AUTH_EXPIRES_AT] = session.expiresAtEpochSec
        }
    }

    override suspend fun clearAuthSession() {
        context.hackBitsDataStore.edit { prefs ->
            prefs.remove(Keys.AUTH_ACCESS_TOKEN)
            prefs.remove(Keys.AUTH_REFRESH_TOKEN)
            prefs.remove(Keys.AUTH_USER_ID)
            prefs.remove(Keys.AUTH_EMAIL)
            prefs.remove(Keys.AUTH_EXPIRES_AT)
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        syncPrefs.edit().putString("language_code", language.code).apply()
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.THEME] = theme.name
        }
    }

    suspend fun setNotifyNewReleases(enabled: Boolean) {
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_RELEASES] = enabled
        }
    }

    suspend fun setNotifySecurityAdvisories(enabled: Boolean) {
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_SECURITY] = enabled
        }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.hackBitsDataStore.edit { prefs ->
            prefs[Keys.WIFI_ONLY] = enabled
        }
    }

    suspend fun ensureLibraryInitialized() {
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
        }
    }

    suspend fun toggleBookmark(contentId: String): Boolean {
        var added = false
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            val current = prefs[Keys.BOOKMARKED_IDS]?.toMutableSet() ?: mutableSetOf()
            added = if (current.contains(contentId)) {
                current.remove(contentId)
                false
            } else {
                current.add(contentId)
                true
            }
            prefs[Keys.BOOKMARKED_IDS] = current
        }
        return added
    }

    suspend fun toggleSaved(contentId: String): Boolean {
        var added = false
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            val current = prefs[Keys.SAVED_IDS]?.toMutableSet() ?: mutableSetOf()
            added = if (current.contains(contentId)) {
                current.remove(contentId)
                false
            } else {
                current.add(contentId)
                true
            }
            prefs[Keys.SAVED_IDS] = current
        }
        return added
    }

    suspend fun markDownloaded(contentId: String) {
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            val current = prefs[Keys.DOWNLOADED_IDS]?.toMutableSet() ?: mutableSetOf()
            current.add(contentId)
            prefs[Keys.DOWNLOADED_IDS] = current
        }
    }

    suspend fun addPurchasedOrOwned(contentId: String) {
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            val current = prefs[Keys.PURCHASED_IDS]?.toMutableSet() ?: mutableSetOf()
            current.add(contentId)
            prefs[Keys.PURCHASED_IDS] = current
        }
    }

    suspend fun recordHistory(contentId: String, progressPercent: Int) {
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            val current = deserializeHistory(prefs[Keys.HISTORY_ENTRIES].orEmpty()).toMutableList()
            val existing = current.firstOrNull { it.contentId == contentId }
            current.removeAll { it.contentId == contentId }
            val nextProgress = maxOf(existing?.progressPercent ?: 0, progressPercent).coerceIn(10, 100)
            current.add(
                0,
                HistoryEntry(
                    contentId = contentId,
                    lastOpenedEpochMs = System.currentTimeMillis(),
                    progressPercent = nextProgress,
                ),
            )
            prefs[Keys.HISTORY_ENTRIES] = serializeHistory(current.take(25))
        }
    }

    suspend fun clearHistory() {
        context.hackBitsDataStore.edit { prefs ->
            seedIfNeeded(prefs)
            prefs[Keys.HISTORY_ENTRIES] = ""
        }
    }

    private fun seedIfNeeded(prefs: androidx.datastore.preferences.core.MutablePreferences) {
        if (prefs[Keys.LIBRARY_INITIALIZED] != true) {
            prefs[Keys.LIBRARY_INITIALIZED] = true
            prefs[Keys.PURCHASED_IDS] = SampleCatalogDataSource.defaultPurchasedIds
            prefs[Keys.DOWNLOADED_IDS] = SampleCatalogDataSource.defaultDownloadedIds
            prefs[Keys.SAVED_IDS] = SampleCatalogDataSource.defaultSavedIds
            prefs[Keys.BOOKMARKED_IDS] = emptySet()
            prefs[Keys.HISTORY_ENTRIES] = serializeHistory(defaultHistoryEntries())
        }
    }

    private fun defaultHistoryEntries(): List<HistoryEntry> {
        val now = 1_764_800_000_000L
        return listOf(
            HistoryEntry("ed_compose_arch", now - 3_600_000L, 65),
            HistoryEntry("vid_coroutines_kn", now - 86_400_000L, 100),
            HistoryEntry("tool_ksec_recon", now - 172_800_000L, 45),
        )
    }

    private fun serializeHistory(entries: List<HistoryEntry>): String =
        entries.joinToString("|") { "${it.contentId},${it.lastOpenedEpochMs},${it.progressPercent}" }

    private fun deserializeHistory(raw: String): List<HistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.size == 3) {
                val id = parts[0]
                val ts = parts[1].toLongOrNull() ?: 0L
                val pct = parts[2].toIntOrNull() ?: 25
                HistoryEntry(id, ts, pct)
            } else {
                null
            }
        }
    }
}
