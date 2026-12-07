package com.example.data.repositories

import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.StorageSignRequestDto
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.toDomain
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.EditorialNotification
import com.example.domain.models.ResourceLoadState
import com.example.domain.models.TechTrack
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.ContentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SupabaseResourceRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val authRepository: AuthRepository,
    private val networkStatus: NetworkStatusProvider,
) : ContentRepository {

    private val catalogFlow = MutableStateFlow<List<ContentItem>>(emptyList())
    private val loadStateFlow = MutableStateFlow<ResourceLoadState>(
        if (client.config.isConfigured) ResourceLoadState.Idle else ResourceLoadState.NotConfigured,
    )
    private val readNotificationIds = MutableStateFlow<Set<String>>(emptySet())
    private val refreshMutex = Mutex()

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

    override fun observeNotifications(): Flow<List<EditorialNotification>> =
        kotlinx.coroutines.flow.combine(catalogFlow, readNotificationIds) { items, readIds ->
            items.take(4).map { item ->
                val notifId = "notif_${item.id}"
                EditorialNotification(
                    id = notifId,
                    titleEn = item.titleEn,
                    titleKn = item.titleKn,
                    bodyEn = item.subtitleEn,
                    bodyKn = item.subtitleKn,
                    timestampLabel = item.publishedDate,
                    targetContentId = item.id,
                    isUnread = !readIds.contains(notifId),
                )
            }
        }

    override fun observeLoadState(): Flow<ResourceLoadState> = loadStateFlow

    override suspend fun markAllNotificationsRead() {
        val currentIds = catalogFlow.value.take(4).map { "notif_${it.id}" }.toSet()
        readNotificationIds.update { it + currentIds }
    }

    override suspend fun refreshCatalog(): Result<Unit> = refreshMutex.withLock {
        val api = client.postgrestApi ?: run {
            loadStateFlow.value = ResourceLoadState.NotConfigured
            return@withLock Result.failure(BackendFailure.NotConfigured)
        }
        if (!networkStatus.isOnline()) {
            loadStateFlow.value = ResourceLoadState.Offline(hasCachedData = catalogFlow.value.isNotEmpty())
            return@withLock Result.failure(BackendFailure.Offline)
        }

        loadStateFlow.value = ResourceLoadState.Loading
        return@withLock try {
            val response = api.getPublishedResources()
            if (!response.isSuccessful) {
                val failure = client.parseError(response.code(), response.errorBody())
                loadStateFlow.value = ResourceLoadState.Error(failure, catalogFlow.value.isNotEmpty())
                return@withLock Result.failure(failure)
            }
            val mapped = response.body().orEmpty()
                .filter { it.isPublished == true }
                .sortedWith(
                    compareByDescending { it.createdAt?.trim()?.takeIf { ts -> ts.isNotEmpty() } ?: "" },
                )
                .map { it.toDomain(client.config) }
            catalogFlow.value = mapped
            loadStateFlow.value = ResourceLoadState.Ready
            Result.success(Unit)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            loadStateFlow.value = ResourceLoadState.Error(failure, catalogFlow.value.isNotEmpty())
            Result.failure(failure)
        }
    }

    override suspend fun fetchResourceById(id: String): Result<ContentItem> {
        val api = client.postgrestApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            val cached = catalogFlow.value.firstOrNull { it.id == id }
            return if (cached != null) Result.success(cached) else Result.failure(BackendFailure.Offline)
        }
        return try {
            val response = api.getPublishedResourceById(idFilter = "eq.$id")
            if (!response.isSuccessful) {
                return Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            val dto = response.body().orEmpty().firstOrNull()
                ?: return Result.failure(BackendFailure.NotFound("Resource not found in Supabase."))
            val mapped = dto.toDomain(client.config)
            catalogFlow.update { current ->
                val without = current.filterNot { it.id == mapped.id }
                listOf(mapped) + without
            }
            Result.success(mapped)
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    override suspend fun resolveDownloadUrl(item: ContentItem): Result<String> {
        val bucket = item.storageBucket
        val path = item.storagePath
        if (bucket.isNullOrBlank() || path.isNullOrBlank()) {
            val sanitized = SupabaseConfig.sanitizeExternalUrl(item.externalUrl)
            return if (sanitized != null) {
                Result.success(sanitized)
            } else {
                Result.failure(BackendFailure.NotFound("No valid download URL is configured for this resource."))
            }
        }

        val storageApi = client.storageApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            return Result.failure(BackendFailure.Offline)
        }

        val token = authRepository.currentAccessToken()
        return try {
            val response = storageApi.createSignedUrl(
                bearer = token?.let { "Bearer $it" },
                bucket = bucket,
                path = path,
                body = StorageSignRequestDto(expiresIn = 300),
            )
            if (response.isSuccessful) {
                val signed = client.config.resolveSignedStorageUrl(response.body()?.signedUrl)
                if (signed != null) {
                    return Result.success(signed)
                }
            }
            // If bucket is public, construct public object URL cleanly without bypassing private buckets.
            if (response.code() in listOf(400, 404) && !token.isNullOrBlank()) {
                return Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            val publicFallback = client.config.resolveStoragePublicUrl(bucket, path)
            if (publicFallback != null && response.code() !in listOf(401, 403)) {
                Result.success(publicFallback)
            } else {
                Result.failure(client.parseError(response.code(), response.errorBody()))
            }
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }
}
