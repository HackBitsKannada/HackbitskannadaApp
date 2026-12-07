package com.example.domain.repositories

import com.example.domain.models.BackendFailure
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {
    fun observeBookmarkedIds(): Flow<Set<String>>
    fun observeLastError(): Flow<BackendFailure?>
    suspend fun syncBookmarks(): Result<Set<String>>
    suspend fun toggleBookmark(contentId: String): Result<Boolean>
}
