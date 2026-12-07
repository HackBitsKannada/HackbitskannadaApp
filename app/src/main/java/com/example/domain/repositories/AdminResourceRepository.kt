package com.example.domain.repositories

import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import kotlinx.coroutines.flow.Flow

data class AdminDashboardMetrics(
    val totalResources: Int = 0,
    val publishedResources: Int = 0,
    val draftResources: Int = 0,
    val totalCategories: Int = 0,
)

data class AdminResourceDraft(
    val id: String? = null,
    val categoryId: Long,
    val contentType: ContentType,
    val titleEn: String,
    val titleKn: String,
    val descriptionEn: String,
    val descriptionKn: String,
    val thumbnailUrl: String?,
    val contentUrl: String?,
    val priceInr: Double,
    val isPublished: Boolean,
)

interface AdminResourceRepository {
    fun observeAdminResources(): Flow<List<ContentItem>>
    fun observeAdminCategories(): Flow<List<CategoryRecord>>
    fun observeLoadState(): Flow<ResourceLoadState>
    suspend fun refreshAdminCatalog(): Result<List<ContentItem>>
    suspend fun saveResource(draft: AdminResourceDraft): Result<ContentItem>
    suspend fun setPublished(resourceId: String, isPublished: Boolean): Result<ContentItem>
    suspend fun deleteResource(resourceId: String): Result<Unit>
}
