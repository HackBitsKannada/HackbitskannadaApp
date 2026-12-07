package com.example.domain.repositories

import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.EditorialNotification
import com.example.domain.models.ResourceLoadState
import com.example.domain.models.TechTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface ContentRepository {
    fun observeAllContent(): Flow<List<ContentItem>>
    fun observeByCategory(type: ContentType): Flow<List<ContentItem>>
    fun observeByTrack(track: TechTrack): Flow<List<ContentItem>>
    fun observeContentById(id: String): Flow<ContentItem?>
    fun searchContent(query: String): Flow<List<ContentItem>>
    fun observeNotifications(): Flow<List<EditorialNotification>>
    fun observeLoadState(): Flow<ResourceLoadState> = flowOf(ResourceLoadState.Ready)
    suspend fun markAllNotificationsRead()
    suspend fun refreshCatalog(): Result<Unit>
    suspend fun fetchResourceById(id: String): Result<ContentItem> = Result.failure(UnsupportedOperationException())
    suspend fun resolveDownloadUrl(item: ContentItem): Result<String> = Result.success(item.externalUrl)
}
