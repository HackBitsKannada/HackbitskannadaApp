package com.example.domain.repositories

import com.example.domain.models.CategoryRecord
import com.example.domain.models.ResourceLoadState
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeCategories(): Flow<List<CategoryRecord>>
    fun observeLoadState(): Flow<ResourceLoadState>
    suspend fun refreshPublishedCategories(): Result<List<CategoryRecord>>
}
