package com.example.data.repositories

import com.example.data.local.SampleCatalogDataSource
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.EditorialNotification
import com.example.domain.models.TechTrack
import com.example.domain.repositories.ContentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class ContentRepositoryImpl : ContentRepository {

    private val catalogFlow = MutableStateFlow(SampleCatalogDataSource.items)
    private val notificationsFlow = MutableStateFlow(SampleCatalogDataSource.initialNotifications)

    override fun observeAllContent(): Flow<List<ContentItem>> = catalogFlow

    override fun observeByCategory(type: ContentType): Flow<List<ContentItem>> =
        catalogFlow.map { list -> list.filter { it.type == type } }

    override fun observeByTrack(track: TechTrack): Flow<List<ContentItem>> =
        catalogFlow.map { list -> list.filter { it.track == track } }

    override fun observeContentById(id: String): Flow<ContentItem?> =
        catalogFlow.map { list -> list.firstOrNull { it.id == id } }

    override fun searchContent(query: String): Flow<List<ContentItem>> =
        catalogFlow.map { list ->
            val trimmed = query.trim().lowercase()
            if (trimmed.isEmpty()) {
                list
            } else {
                list.filter { item ->
                    item.titleEn.lowercase().contains(trimmed) ||
                        item.titleKn.lowercase().contains(trimmed) ||
                        item.summaryEn.lowercase().contains(trimmed) ||
                        item.summaryKn.lowercase().contains(trimmed) ||
                        item.author.lowercase().contains(trimmed) ||
                        item.tags.any { it.lowercase().contains(trimmed) }
                }
            }
        }

    override fun observeNotifications(): Flow<List<EditorialNotification>> = notificationsFlow

    override suspend fun markAllNotificationsRead() {
        notificationsFlow.update { current ->
            current.map { it.copy(isUnread = false) }
        }
    }

    override suspend fun refreshCatalog(): Result<Unit> = Result.success(Unit)
}
