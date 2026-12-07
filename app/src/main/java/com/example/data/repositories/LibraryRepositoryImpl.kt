package com.example.data.repositories

import com.example.data.local.PreferencesStorage
import com.example.domain.models.LibraryState
import com.example.domain.repositories.LibraryRepository
import kotlinx.coroutines.flow.Flow

class LibraryRepositoryImpl(
    private val storage: PreferencesStorage,
) : LibraryRepository {

    override fun observeLibraryState(): Flow<LibraryState> = storage.libraryStateFlow

    override suspend fun toggleBookmark(contentId: String): Boolean =
        storage.toggleBookmark(contentId)

    override suspend fun toggleSaved(contentId: String): Boolean =
        storage.toggleSaved(contentId)

    override suspend fun markDownloaded(contentId: String) {
        storage.markDownloaded(contentId)
    }

    override suspend fun addToLibrary(contentId: String) {
        storage.addPurchasedOrOwned(contentId)
    }

    override suspend fun recordHistory(contentId: String, progressPercent: Int) {
        storage.recordHistory(contentId, progressPercent)
    }

    override suspend fun clearHistory() {
        storage.clearHistory()
    }
}
