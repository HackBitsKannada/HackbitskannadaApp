package com.example.data.repositories

import com.example.data.remote.AdminResourcePublishPatchDto
import com.example.data.remote.AdminResourceWriteDto
import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabasePostgrestApi
import com.example.data.remote.toDomain
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.AdminResourceDraft
import com.example.domain.repositories.AdminResourceRepository
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SupabaseAdminRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val contentRepository: ContentRepository,
    private val networkStatus: NetworkStatusProvider,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AdminResourceRepository {

    private val adminResourcesFlow = MutableStateFlow<List<ContentItem>>(emptyList())
    private val adminCategoriesFlow = MutableStateFlow<List<CategoryRecord>>(emptyList())
    private val loadStateFlow = MutableStateFlow<ResourceLoadState>(
        if (client.config.isConfigured) ResourceLoadState.Idle else ResourceLoadState.NotConfigured,
    )
    private val refreshMutex = Mutex()

    init {
        scope.launch {
            combine(
                authRepository.observeSession(),
                profileRepository.observeProfile(),
            ) { session, profile ->
                session.isAuthenticated && (profile?.isAdmin == true)
            }.collect { isAuthorizedAdmin ->
                if (!isAuthorizedAdmin) {
                    adminResourcesFlow.value = emptyList()
                    adminCategoriesFlow.value = emptyList()
                    loadStateFlow.value = if (client.config.isConfigured) {
                        ResourceLoadState.Idle
                    } else {
                        ResourceLoadState.NotConfigured
                    }
                }
            }
        }
    }

    override fun observeAdminResources(): Flow<List<ContentItem>> = adminResourcesFlow

    override fun observeAdminCategories(): Flow<List<CategoryRecord>> = adminCategoriesFlow

    override fun observeLoadState(): Flow<ResourceLoadState> = loadStateFlow

    override suspend fun refreshAdminCatalog(): Result<List<ContentItem>> = refreshMutex.withLock {
        val ctxResult = resolveAdminContext()
        val ctx = ctxResult.getOrElse { failure ->
            val backendFailure = failure as? BackendFailure ?: client.mapException(failure)
            loadStateFlow.value = when (backendFailure) {
                BackendFailure.NotConfigured -> ResourceLoadState.NotConfigured
                BackendFailure.Offline -> ResourceLoadState.Offline(hasCachedData = adminResourcesFlow.value.isNotEmpty())
                else -> ResourceLoadState.Error(backendFailure, hasCachedData = adminResourcesFlow.value.isNotEmpty())
            }
            return@withLock Result.failure(backendFailure)
        }

        loadStateFlow.value = ResourceLoadState.Loading
        return@withLock try {
            val bearer = "Bearer ${ctx.token}"
            val resResponse = ctx.api.getAllResourcesForAdmin(bearer = bearer)
            if (!resResponse.isSuccessful) {
                val failure = client.parseError(resResponse.code(), resResponse.errorBody())
                loadStateFlow.value = ResourceLoadState.Error(failure, hasCachedData = adminResourcesFlow.value.isNotEmpty())
                return@withLock Result.failure(failure)
            }

            val catResponse = ctx.api.getAllCategoriesForAdmin(bearer = bearer)
            if (!catResponse.isSuccessful) {
                val failure = client.parseError(catResponse.code(), catResponse.errorBody())
                loadStateFlow.value = ResourceLoadState.Error(failure, hasCachedData = adminResourcesFlow.value.isNotEmpty())
                return@withLock Result.failure(failure)
            }

            val categories = catResponse.body().orEmpty()
                .map { it.toDomain() }
                .sortedBy { it.sortOrder }
            val resources = resResponse.body().orEmpty()
                .sortedWith(
                    compareByDescending { it.createdAt?.trim()?.takeIf { ts -> ts.isNotEmpty() } ?: "" },
                )
                .map { it.toDomain(client.config) }

            adminCategoriesFlow.value = categories
            adminResourcesFlow.value = resources
            loadStateFlow.value = ResourceLoadState.Ready
            Result.success(resources)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            loadStateFlow.value = ResourceLoadState.Error(failure, hasCachedData = adminResourcesFlow.value.isNotEmpty())
            Result.failure(failure)
        }
    }

    override suspend fun saveResource(draft: AdminResourceDraft): Result<ContentItem> {
        val ctx = resolveAdminContext().getOrElse { return Result.failure(it) }
        val writeDto = buildValidatedWriteDto(draft).getOrElse { return Result.failure(it) }

        return try {
            val bearer = "Bearer ${ctx.token}"
            val editingId = draft.id?.trim()?.takeIf { it.isNotEmpty() }
            val response = if (editingId == null) {
                ctx.api.createResource(bearer = bearer, body = writeDto)
            } else {
                ctx.api.updateResource(bearer = bearer, idFilter = "eq.$editingId", body = writeDto)
            }
            if (!response.isSuccessful) {
                return Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            val savedDto = response.body().orEmpty().firstOrNull()
                ?: return Result.failure(
                    BackendFailure.Server(
                        statusCode = response.code(),
                        details = "Supabase returned no updated resource row. Check admin RLS policies.",
                    ),
                )
            val savedItem = savedDto.toDomain(client.config)
            adminResourcesFlow.update { current ->
                if (editingId == null) {
                    listOf(savedItem) + current.filterNot { it.id == savedItem.id }
                } else {
                    val exists = current.any { it.id == savedItem.id }
                    if (exists) {
                        current.map { if (it.id == savedItem.id) savedItem else it }
                    } else {
                        listOf(savedItem) + current
                    }
                }
            }
            runCatching { contentRepository.refreshCatalog() }
            Result.success(savedItem)
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    override suspend fun setPublished(resourceId: String, isPublished: Boolean): Result<ContentItem> {
        val cleanId = resourceId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(BackendFailure.Validation("Resource ID is required."))
        }
        val ctx = resolveAdminContext().getOrElse { return Result.failure(it) }
        return try {
            val response = ctx.api.setResourcePublished(
                bearer = "Bearer ${ctx.token}",
                idFilter = "eq.$cleanId",
                body = AdminResourcePublishPatchDto(isPublished = isPublished),
            )
            if (!response.isSuccessful) {
                return Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            val updatedDto = response.body().orEmpty().firstOrNull()
                ?: return Result.failure(
                    BackendFailure.NotFound("Resource could not be updated or permission was denied."),
                )
            val updatedItem = updatedDto.toDomain(client.config)
            adminResourcesFlow.update { current ->
                current.map { if (it.id == updatedItem.id) updatedItem else it }
            }
            runCatching { contentRepository.refreshCatalog() }
            Result.success(updatedItem)
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    override suspend fun deleteResource(resourceId: String): Result<Unit> {
        val cleanId = resourceId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(BackendFailure.Validation("Resource ID is required."))
        }
        val ctx = resolveAdminContext().getOrElse { return Result.failure(it) }
        return try {
            val response = ctx.api.deleteResource(
                bearer = "Bearer ${ctx.token}",
                idFilter = "eq.$cleanId",
            )
            if (!response.isSuccessful) {
                return Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            adminResourcesFlow.update { current -> current.filterNot { it.id == cleanId } }
            runCatching { contentRepository.refreshCatalog() }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    private data class AdminRequestContext(
        val api: SupabasePostgrestApi,
        val token: String,
    )

    private suspend fun resolveAdminContext(): Result<AdminRequestContext> {
        val api = client.postgrestApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) return Result.failure(BackendFailure.Offline)

        val session = authRepository.observeSession().first()
        val token = authRepository.currentAccessToken()
        if (!session.isAuthenticated || token.isNullOrBlank()) {
            return Result.failure(BackendFailure.AuthRequired)
        }

        val currentProfile = profileRepository.observeProfile().first()
            ?: profileRepository.refreshProfile().getOrNull()
        if (currentProfile == null || !currentProfile.isAdmin) {
            return Result.failure(
                BackendFailure.Unauthorized("Administrator role in Supabase profiles is required."),
            )
        }
        return Result.success(AdminRequestContext(api = api, token = token))
    }

    private fun buildValidatedWriteDto(draft: AdminResourceDraft): Result<AdminResourceWriteDto> {
        val cleanTitleEn = draft.titleEn.trim()
        if (cleanTitleEn.isEmpty()) {
            return Result.failure(BackendFailure.Validation("English title is required."))
        }
        if (draft.categoryId <= 0L) {
            return Result.failure(BackendFailure.Validation("Please choose a valid category."))
        }
        if (draft.priceInr.isNaN() || draft.priceInr.isInfinite() || draft.priceInr < 0.0) {
            return Result.failure(BackendFailure.Validation("Price must be 0 or a positive amount in INR."))
        }

        val rawThumb = draft.thumbnailUrl?.trim().orEmpty()
        val cleanThumb = if (rawThumb.isEmpty()) {
            null
        } else {
            SupabaseConfig.sanitizeExternalUrl(rawThumb)
                ?: return Result.failure(
                    BackendFailure.Validation("Thumbnail URL must be a valid http:// or https:// URL."),
                )
        }

        val rawContentUrl = draft.contentUrl?.trim().orEmpty()
        val cleanContentUrl = if (rawContentUrl.isEmpty()) {
            null
        } else {
            SupabaseConfig.sanitizeExternalUrl(rawContentUrl)
                ?: return Result.failure(
                    BackendFailure.Validation("Content URL must be a valid http:// or https:// URL."),
                )
        }

        val cleanTitleKn = draft.titleKn.trim().ifEmpty { cleanTitleEn }
        val cleanDescEn = draft.descriptionEn.trim()
        val cleanDescKn = draft.descriptionKn.trim().ifEmpty { cleanDescEn }

        return Result.success(
            AdminResourceWriteDto(
                categoryId = draft.categoryId,
                contentType = draft.contentType.name.lowercase(),
                title = cleanTitleEn,
                titleEn = cleanTitleEn,
                titleKn = cleanTitleKn,
                description = cleanDescEn,
                descriptionEn = cleanDescEn,
                descriptionKn = cleanDescKn,
                thumbnailUrl = cleanThumb,
                externalUrl = cleanContentUrl,
                contentUrl = cleanContentUrl,
                priceInr = draft.priceInr,
                isPublished = draft.isPublished,
            ),
        )
    }
}
