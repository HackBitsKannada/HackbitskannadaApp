package com.example.domain.repositories

import kotlinx.coroutines.flow.Flow

data class AuthSessionState(
    val isAuthenticated: Boolean,
    val userId: String? = null,
    val email: String? = null,
    val expiresAtEpochSec: Long? = null,
)

data class AuthSignUpResult(
    val session: AuthSessionState?,
    val emailConfirmationRequired: Boolean,
    val email: String,
)

interface AuthRepository {
    fun observeSession(): Flow<AuthSessionState>
    suspend fun signUpWithEmail(
        email: String,
        password: String,
        fullName: String,
    ): Result<AuthSignUpResult>

    suspend fun signInWithEmail(
        email: String,
        password: String,
        rememberSession: Boolean = true,
    ): Result<AuthSessionState>

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Password reset not implemented."))

    suspend fun signOut(): Result<Unit>
    suspend fun refreshSessionIfNeeded(): Result<AuthSessionState?>
    suspend fun currentAccessToken(): String?
}
