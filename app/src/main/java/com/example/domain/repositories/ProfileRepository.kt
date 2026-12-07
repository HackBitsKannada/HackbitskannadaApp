package com.example.domain.repositories

import com.example.domain.models.BackendFailure
import com.example.domain.models.UserProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile?>
    fun observeProfileError(): Flow<BackendFailure?>
    suspend fun refreshProfile(): Result<UserProfile?>
    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bioEn: String,
        bioKn: String,
    ): Result<UserProfile>
}
