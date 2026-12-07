package com.example.domain.repositories

import com.example.domain.models.LibraryState
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    fun observeLibraryState(): Flow<LibraryState>
    suspend fun toggleBookmark(contentId: String): Boolean
    suspend fun toggleSaved(contentId: String): Boolean
    suspend fun markDownloaded(contentId: String)
    suspend fun addToLibrary(contentId: String)
    suspend fun recordHistory(contentId: String, progressPercent: Int = 35)
    suspend fun clearHistory()
}
