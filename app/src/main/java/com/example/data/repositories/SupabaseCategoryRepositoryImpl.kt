package com.example.data.repositories

import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.toDomain
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SupabaseCategoryRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val networkStatus: NetworkStatusProvider,
) : CategoryRepository {

    private val categoriesFlow = MutableStateFlow<List<CategoryRecord>>(emptyList())
    private val loadStateFlow = MutableStateFlow<ResourceLoadState>(
        if (client.config.isConfigured) ResourceLoadState.Idle else ResourceLoadState.NotConfigured,
    )
    private val refreshMutex = Mutex()

    override fun observeCategories(): Flow<List<CategoryRecord>> = categoriesFlow

    override fun observeLoadState(): Flow<ResourceLoadState> = loadStateFlow

    override suspend fun refreshPublishedCategories(): Result<List<CategoryRecord>> = refreshMutex.withLock {
        val api = client.postgrestApi ?: run {
            loadStateFlow.value = ResourceLoadState.NotConfigured
            return@withLock Result.failure(BackendFailure.NotConfigured)
        }
        if (!networkStatus.isOnline()) {
            loadStateFlow.value = ResourceLoadState.Offline(hasCachedData = categoriesFlow.value.isNotEmpty())
            return@withLock Result.failure(BackendFailure.Offline)
        }

        loadStateFlow.value = ResourceLoadState.Loading
        return@withLock try {
            val response = api.getPublishedCategories()
            if (!response.isSuccessful) {
                val failure = client.parseError(response.code(), response.errorBody())
                loadStateFlow.value = ResourceLoadState.Error(failure, categoriesFlow.value.isNotEmpty())
                return@withLock Result.failure(failure)
            }
            val mapped = response.body().orEmpty()
                .map { it.toDomain() }
                .filter { it.isPublished }
                .sortedBy { it.sortOrder }
            categoriesFlow.value = mapped
            loadStateFlow.value = ResourceLoadState.Ready
            Result.success(mapped)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            loadStateFlow.value = ResourceLoadState.Error(failure, categoriesFlow.value.isNotEmpty())
            Result.failure(failure)
        }
    }
}
