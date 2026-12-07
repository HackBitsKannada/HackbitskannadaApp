package com.example.data.repositories

import com.example.data.remote.BookmarkInsertDto
import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.SupabaseClientBundle
import com.example.domain.models.BackendFailure
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.BookmarkRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SupabaseBookmarkRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val authRepository: AuthRepository,
    private val networkStatus: NetworkStatusProvider,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : BookmarkRepository {

    private val bookmarkedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val lastErrorFlow = MutableStateFlow<BackendFailure?>(null)

    init {
        scope.launch {
            authRepository.observeSession().collectLatest { session ->
                if (!session.isAuthenticated || session.userId.isNullOrBlank()) {
                    bookmarkedIdsFlow.value = emptySet()
                    lastErrorFlow.value = null
                } else {
                    syncBookmarks()
                }
            }
        }
    }

    override fun observeBookmarkedIds(): Flow<Set<String>> = bookmarkedIdsFlow

    override fun observeLastError(): Flow<BackendFailure?> = lastErrorFlow

    override suspend fun syncBookmarks(): Result<Set<String>> {
        val session = authRepository.observeSession().first()
        val userId = session.userId
        if (!session.isAuthenticated || userId.isNullOrBlank()) {
            bookmarkedIdsFlow.value = emptySet()
            lastErrorFlow.value = null
            return Result.success(emptySet())
        }
        val api = client.postgrestApi ?: run {
            lastErrorFlow.value = BackendFailure.NotConfigured
            return Result.failure(BackendFailure.NotConfigured)
        }
        if (!networkStatus.isOnline()) {
            lastErrorFlow.value = BackendFailure.Offline
            return Result.failure(BackendFailure.Offline)
        }
        val token = authRepository.currentAccessToken() ?: run {
            lastErrorFlow.value = BackendFailure.AuthRequired
            return Result.failure(BackendFailure.AuthRequired)
        }

        return try {
            val response = api.getBookmarks(
                bearer = "Bearer $token",
                userIdFilter = "eq.$userId",
            )
            if (!response.isSuccessful) {
                val failure = client.parseError(response.code(), response.errorBody())
                lastErrorFlow.value = failure
                return Result.failure(failure)
            }
            val ids = response.body().orEmpty().map { it.resourceId }.toSet()
            bookmarkedIdsFlow.value = ids
            lastErrorFlow.value = null
            Result.success(ids)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            lastErrorFlow.value = failure
            Result.failure(failure)
        }
    }

    override suspend fun toggleBookmark(contentId: String): Result<Boolean> {
        val cleanId = contentId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(BackendFailure.Validation("Invalid resource ID."))
        }
        val session = authRepository.observeSession().first()
        val userId = session.userId
        if (!session.isAuthenticated || userId.isNullOrBlank()) {
            return Result.failure(BackendFailure.AuthRequired)
        }
        val api = client.postgrestApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            return Result.failure(BackendFailure.Offline)
        }
        val token = authRepository.currentAccessToken()
            ?: return Result.failure(BackendFailure.AuthRequired)

        val currentlyBookmarked = bookmarkedIdsFlow.value.contains(cleanId)
        return try {
            if (currentlyBookmarked) {
                val response = api.removeBookmark(
                    bearer = "Bearer $token",
                    userIdFilter = "eq.$userId",
                    resourceIdFilter = "eq.$cleanId",
                )
                if (!response.isSuccessful) {
                    val failure = client.parseError(response.code(), response.errorBody())
                    lastErrorFlow.value = failure
                    return Result.failure(failure)
                }
                bookmarkedIdsFlow.value = bookmarkedIdsFlow.value - cleanId
                lastErrorFlow.value = null
                Result.success(false)
            } else {
                val response = api.addBookmark(
                    bearer = "Bearer $token",
                    body = BookmarkInsertDto(
                        userId = userId,
                        resourceId = cleanId,
                    ),
                )
                if (!response.isSuccessful) {
                    val failure = client.parseError(response.code(), response.errorBody())
                    lastErrorFlow.value = failure
                    return Result.failure(failure)
                }
                bookmarkedIdsFlow.value = bookmarkedIdsFlow.value + cleanId
                lastErrorFlow.value = null
                Result.success(true)
            }
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            lastErrorFlow.value = failure
            Result.failure(failure)
        }
    }
}
