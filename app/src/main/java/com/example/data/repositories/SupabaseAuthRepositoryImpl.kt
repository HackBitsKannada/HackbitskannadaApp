package com.example.data.repositories

import com.example.data.local.AuthSessionStore
import com.example.data.local.PersistedAuthSession
import com.example.data.remote.AuthRefreshRequestDto
import com.example.data.remote.AuthSignInRequestDto
import com.example.data.remote.AuthSignUpDataDto
import com.example.data.remote.AuthSignUpRequestDto
import com.example.data.remote.NetworkStatusProvider
import com.example.data.remote.SupabaseClientBundle
import com.example.domain.models.BackendFailure
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.AuthSessionState
import com.example.domain.repositories.AuthSignUpResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SupabaseAuthRepositoryImpl(
    private val client: SupabaseClientBundle,
    private val sessionStore: AuthSessionStore,
    private val networkStatus: NetworkStatusProvider,
    private val currentTimeSec: () -> Long = { System.currentTimeMillis() / 1000L },
) : AuthRepository {

    private val refreshMutex = Mutex()

    override fun observeSession(): Flow<AuthSessionState> =
        sessionStore.authSessionFlow.map { persisted ->
            if (persisted == null) {
                AuthSessionState(isAuthenticated = false)
            } else {
                AuthSessionState(
                    isAuthenticated = true,
                    userId = persisted.userId,
                    email = persisted.email,
                    expiresAtEpochSec = persisted.expiresAtEpochSec,
                )
            }
        }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        fullName: String,
    ): Result<AuthSignUpResult> {
        val cleanEmail = email.trim()
        val cleanName = fullName.trim()
        if (!isValidEmail(cleanEmail)) {
            return Result.failure(BackendFailure.Validation("Please enter a valid email address."))
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(BackendFailure.Validation("Password must be at least 6 characters."))
        }
        val authApi = client.authApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            return Result.failure(BackendFailure.Offline)
        }

        return try {
            val response = authApi.signUp(
                AuthSignUpRequestDto(
                    email = cleanEmail,
                    password = password,
                    data = cleanName.takeIf { it.isNotEmpty() }?.let { AuthSignUpDataDto(it) },
                ),
            )
            if (!response.isSuccessful) {
                return Result.failure(mapFriendlyAuthFailure(client.parseError(response.code(), response.errorBody())))
            }
            val body = response.body()
                ?: return Result.failure(BackendFailure.Server(response.code(), "Empty signup response"))

            val accessToken = body.accessToken
            val refreshToken = body.refreshToken
            val userId = body.user?.id
            val resolvedEmail = body.user?.email ?: cleanEmail

            if (!accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank() && !userId.isNullOrBlank()) {
                val expiresAt = body.expiresAt ?: (currentTimeSec() + (body.expiresIn ?: 3600L))
                val persisted = PersistedAuthSession(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    userId = userId,
                    email = resolvedEmail,
                    expiresAtEpochSec = expiresAt,
                )
                sessionStore.saveAuthSession(persisted)
                Result.success(
                    AuthSignUpResult(
                        session = AuthSessionState(
                            isAuthenticated = true,
                            userId = userId,
                            email = resolvedEmail,
                            expiresAtEpochSec = expiresAt,
                        ),
                        emailConfirmationRequired = false,
                        email = resolvedEmail,
                    ),
                )
            } else {
                Result.success(
                    AuthSignUpResult(
                        session = null,
                        emailConfirmationRequired = true,
                        email = resolvedEmail,
                    ),
                )
            }
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthSessionState> {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            return Result.failure(BackendFailure.Validation("Please enter a valid email address."))
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(BackendFailure.Validation("Password must be at least 6 characters."))
        }
        val authApi = client.authApi ?: return Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            return Result.failure(BackendFailure.Offline)
        }

        return try {
            val response = authApi.signInWithPassword(
                AuthSignInRequestDto(email = cleanEmail, password = password),
            )
            if (!response.isSuccessful) {
                return Result.failure(mapFriendlyAuthFailure(client.parseError(response.code(), response.errorBody())))
            }
            val body = response.body()
                ?: return Result.failure(BackendFailure.Server(response.code(), "Empty sign-in response"))
            val accessToken = body.accessToken
            val refreshToken = body.refreshToken
            val userId = body.user?.id
            val resolvedEmail = body.user?.email ?: cleanEmail
            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank() || userId.isNullOrBlank()) {
                return Result.failure(BackendFailure.Unauthorized("Supabase did not return a valid session."))
            }

            val expiresAt = body.expiresAt ?: (currentTimeSec() + (body.expiresIn ?: 3600L))
            sessionStore.saveAuthSession(
                PersistedAuthSession(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    userId = userId,
                    email = resolvedEmail,
                    expiresAtEpochSec = expiresAt,
                ),
            )
            Result.success(
                AuthSessionState(
                    isAuthenticated = true,
                    userId = userId,
                    email = resolvedEmail,
                    expiresAtEpochSec = expiresAt,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    private fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email)

    private fun mapFriendlyAuthFailure(failure: BackendFailure): BackendFailure {
        val raw = failure.message.orEmpty().lowercase()
        val friendly = when {
            raw.contains("invalid login credentials") || raw.contains("invalid_grant") ->
                "Incorrect email or password. Please try again."
            raw.contains("email not confirmed") ->
                "Please verify your email address before signing in."
            raw.contains("user already registered") || raw.contains("already been registered") ->
                "An account with this email already exists. Please sign in instead."
            raw.contains("rate limit") || raw.contains("too many requests") ->
                "Too many attempts. Please wait a moment and try again."
            else -> null
        } ?: return failure

        return when (failure) {
            is BackendFailure.Unauthorized -> BackendFailure.Unauthorized(friendly)
            is BackendFailure.Validation -> BackendFailure.Validation(friendly)
            else -> failure
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    override suspend fun signOut(): Result<Unit> {
        val persisted = sessionStore.authSessionFlow.first()
        var remoteError: BackendFailure? = null
        val authApi = client.authApi
        if (persisted != null && authApi != null && networkStatus.isOnline()) {
            runCatching {
                val resp = authApi.signOut("Bearer ${persisted.accessToken}")
                if (!resp.isSuccessful && resp.code() !in listOf(401, 403, 404)) {
                    remoteError = client.parseError(resp.code(), resp.errorBody())
                }
            }.onFailure { t ->
                remoteError = client.mapException(t)
            }
        }
        sessionStore.clearAuthSession()
        return if (remoteError == null) Result.success(Unit) else Result.success(Unit)
    }

    override suspend fun refreshSessionIfNeeded(): Result<AuthSessionState?> = refreshMutex.withLock {
        val persisted = sessionStore.authSessionFlow.first() ?: return@withLock Result.success(null)
        val now = currentTimeSec()
        val needsRefresh = persisted.expiresAtEpochSec <= 0L || (now + 60L) >= persisted.expiresAtEpochSec
        if (!needsRefresh) {
            return@withLock Result.success(
                AuthSessionState(
                    isAuthenticated = true,
                    userId = persisted.userId,
                    email = persisted.email,
                    expiresAtEpochSec = persisted.expiresAtEpochSec,
                ),
            )
        }

        val authApi = client.authApi ?: return@withLock Result.failure(BackendFailure.NotConfigured)
        if (!networkStatus.isOnline()) {
            return@withLock Result.failure(BackendFailure.Offline)
        }

        return@withLock try {
            val response = authApi.refreshSession(AuthRefreshRequestDto(persisted.refreshToken))
            if (!response.isSuccessful) {
                if (response.code() in listOf(400, 401, 403)) {
                    sessionStore.clearAuthSession()
                }
                return@withLock Result.failure(client.parseError(response.code(), response.errorBody()))
            }
            val body = response.body()
                ?: return@withLock Result.failure(BackendFailure.Server(response.code(), "Empty refresh response"))
            val accessToken = body.accessToken
            val refreshToken = body.refreshToken ?: persisted.refreshToken
            val userId = body.user?.id ?: persisted.userId
            val email = body.user?.email ?: persisted.email
            if (accessToken.isNullOrBlank()) {
                sessionStore.clearAuthSession()
                return@withLock Result.failure(BackendFailure.Unauthorized("Session expired. Please sign in again."))
            }
            val expiresAt = body.expiresAt ?: (currentTimeSec() + (body.expiresIn ?: 3600L))
            sessionStore.saveAuthSession(
                PersistedAuthSession(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    userId = userId,
                    email = email,
                    expiresAtEpochSec = expiresAt,
                ),
            )
            Result.success(
                AuthSessionState(
                    isAuthenticated = true,
                    userId = userId,
                    email = email,
                    expiresAtEpochSec = expiresAt,
                ),
            )
        } catch (t: Throwable) {
            Result.failure(client.mapException(t))
        }
    }

    override suspend fun currentAccessToken(): String? {
        refreshSessionIfNeeded()
        return sessionStore.authSessionFlow.first()?.accessToken
    }
}
