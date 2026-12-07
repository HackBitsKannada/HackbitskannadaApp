package com.example.data.repositories

import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.ProfileUpsertDto
import com.example.data.remote.SupabaseClientBundle
import com.example.data.remote.toDomain
import com.example.domain.models.BackendFailure
import com.example.domain.models.UserProfile
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SupabaseProfileRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val authRepository: AuthRepository,
    private val networkStatus: NetworkStatusProvider,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : ProfileRepository {

    private val profileFlow = MutableStateFlow<UserProfile?>(null)
    private val errorFlow = MutableStateFlow<BackendFailure?>(null)

    init {
        scope.launch {
            authRepository.observeSession().collectLatest { session ->
                if (!session.isAuthenticated || session.userId.isNullOrBlank()) {
                    profileFlow.value = null
                    errorFlow.value = null
                } else {
                    refreshProfile()
                }
            }
        }
    }

    override fun observeProfile(): Flow<UserProfile?> = profileFlow

    override fun observeProfileError(): Flow<BackendFailure?> = errorFlow

    override suspend fun refreshProfile(): Result<UserProfile?> {
        val session = authRepository.observeSession().first()
        val userId = session.userId
        if (!session.isAuthenticated || userId.isNullOrBlank()) {
            profileFlow.value = null
            errorFlow.value = null
            return Result.success(null)
        }
        val api = client.postgrestApi ?: run {
            errorFlow.value = BackendFailure.NotConfigured
            return Result.failure(BackendFailure.NotConfigured)
        }
        if (!networkStatus.isOnline()) {
            errorFlow.value = BackendFailure.Offline
            return Result.failure(BackendFailure.Offline)
        }
        val token = authRepository.currentAccessToken() ?: run {
            errorFlow.value = BackendFailure.AuthRequired
            return Result.failure(BackendFailure.AuthRequired)
        }

        return try {
            val response = api.getProfile(
                bearer = "Bearer $token",
                idFilter = "eq.$userId",
            )
            if (!response.isSuccessful) {
                val failure = client.parseError(response.code(), response.errorBody())
                errorFlow.value = failure
                return Result.failure(failure)
            }
            val row = response.body().orEmpty().firstOrNull()
            val resolved = row?.toDomain(session.email) ?: UserProfile(
                id = userId,
                displayName = session.email?.substringBefore("@").orEmpty().ifBlank { "HackBits Learner" },
                handle = "@${session.email?.substringBefore("@")?.lowercase().orEmpty().ifBlank { "learner" }}",
                email = session.email.orEmpty(),
                roleLabelEn = "",
                roleLabelKn = "",
                bioEn = "",
                bioKn = "",
            )
            profileFlow.value = resolved
            errorFlow.value = null
            Result.success(resolved)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            errorFlow.value = failure
            Result.failure(failure)
        }
    }

    override suspend fun updateProfile(
        displayName: String,
        handle: String,
        bioEn: String,
        bioKn: String,
    ): Result<UserProfile> {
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

        val cleanName = displayName.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(BackendFailure.Validation("Display name cannot be empty."))
        }
        val rawHandle = handle.trim().removePrefix("@").trim()
        if (rawHandle.contains(" ")) {
            return Result.failure(BackendFailure.Validation("Handle cannot contain spaces."))
        }
        val cleanHandle = if (rawHandle.isEmpty()) "" else "@$rawHandle"

        return try {
            val response = api.upsertProfile(
                bearer = "Bearer $token",
                body = ProfileUpsertDto(
                    id = userId,
                    displayName = cleanName,
                    handle = cleanHandle,
                    email = session.email.orEmpty(),
                    bioEn = bioEn.trim(),
                    bioKn = bioKn.trim(),
                ),
            )
            if (!response.isSuccessful) {
                val failure = client.parseError(response.code(), response.errorBody())
                errorFlow.value = failure
                return Result.failure(failure)
            }
            val updated = response.body().orEmpty().firstOrNull()?.toDomain(session.email)
                ?: UserProfile(
                    id = userId,
                    displayName = cleanName,
                    handle = cleanHandle,
                    email = session.email.orEmpty(),
                    roleLabelEn = profileFlow.value?.roleLabelEn.orEmpty(),
                    roleLabelKn = profileFlow.value?.roleLabelKn.orEmpty(),
                    bioEn = bioEn.trim(),
                    bioKn = bioKn.trim(),
                    role = profileFlow.value?.role ?: "learner",
                )
            profileFlow.value = updated
            errorFlow.value = null
            Result.success(updated)
        } catch (t: Throwable) {
            val failure = client.mapException(t)
            errorFlow.value = failure
            Result.failure(failure)
        }
    }
}
