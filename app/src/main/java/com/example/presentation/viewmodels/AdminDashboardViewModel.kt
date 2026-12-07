package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.AdminDashboardMetrics
import com.example.domain.repositories.AdminResourceRepository
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminPublishFilter {
    ALL,
    PUBLISHED,
    DRAFT,
}

data class AdminDashboardUiState(
    val isAuthenticated: Boolean = false,
    val isAdmin: Boolean = false,
    val metrics: AdminDashboardMetrics = AdminDashboardMetrics(),
    val allResources: List<ContentItem> = emptyList(),
    val filteredResources: List<ContentItem> = emptyList(),
    val categories: List<CategoryRecord> = emptyList(),
    val loadState: ResourceLoadState = ResourceLoadState.Idle,
    val searchQuery: String = "",
    val selectedTypeFilter: ContentType? = null,
    val selectedPublishFilter: AdminPublishFilter = AdminPublishFilter.ALL,
    val mutatingResourceIds: Set<String> = emptySet(),
    val pendingDeleteItem: ContentItem? = null,
    val isDeleting: Boolean = false,
)

sealed interface AdminDashboardEvent {
    data class PublishToggled(val isPublished: Boolean) : AdminDashboardEvent
    data object ResourceDeleted : AdminDashboardEvent
    data object Offline : AdminDashboardEvent
    data object Unauthorized : AdminDashboardEvent
    data class Error(val message: String) : AdminDashboardEvent
}

class AdminDashboardViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val adminResourceRepository: AdminResourceRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedTypeFilter = MutableStateFlow<ContentType?>(null)
    private val selectedPublishFilter = MutableStateFlow(AdminPublishFilter.ALL)
    private val mutatingResourceIds = MutableStateFlow<Set<String>>(emptySet())
    private val pendingDeleteItem = MutableStateFlow<ContentItem?>(null)
    private val isDeleting = MutableStateFlow(false)

    private val _events = MutableSharedFlow<AdminDashboardEvent>()
    val events: SharedFlow<AdminDashboardEvent> = _events

    private data class FilterSlice(
        val query: String,
        val typeFilter: ContentType?,
        val publishFilter: AdminPublishFilter,
    )

    private data class MutationSlice(
        val mutatingIds: Set<String>,
        val pendingDelete: ContentItem?,
        val deleting: Boolean,
    )

    private data class AuthSlice(
        val isAuthenticated: Boolean,
        val isAdmin: Boolean,
    )

    private val filterFlow = combine(
        searchQuery,
        selectedTypeFilter,
        selectedPublishFilter,
    ) { query, typeFilter, publishFilter ->
        FilterSlice(query, typeFilter, publishFilter)
    }

    private val mutationFlow = combine(
        mutatingResourceIds,
        pendingDeleteItem,
        isDeleting,
    ) { mutatingIds, pendingDelete, deleting ->
        MutationSlice(mutatingIds, pendingDelete, deleting)
    }

    private val authFlow = combine(
        authRepository.observeSession(),
        profileRepository.observeProfile(),
    ) { session, profile ->
        AuthSlice(
            isAuthenticated = session.isAuthenticated,
            isAdmin = session.isAuthenticated && (profile?.isAdmin == true),
        )
    }.distinctUntilChanged()

    private val dataFlow = combine(
        adminResourceRepository.observeAdminResources(),
        adminResourceRepository.observeAdminCategories(),
        categoryRepository.observeCategories(),
        adminResourceRepository.observeLoadState(),
    ) { resources, adminCats, publicCats, loadState ->
        DataSlice(
            resources = resources,
            categories = adminCats.ifEmpty { publicCats },
            loadState = loadState,
        )
    }

    private data class DataSlice(
        val resources: List<ContentItem>,
        val categories: List<CategoryRecord>,
        val loadState: ResourceLoadState,
    )

    val uiState: StateFlow<AdminDashboardUiState> = combine(
        authFlow,
        dataFlow,
        filterFlow,
        mutationFlow,
    ) { auth, data, filter, mutation ->
        val filtered = if (!auth.isAdmin) {
            emptyList()
        } else {
            filterAdminResources(
                items = data.resources,
                categories = data.categories,
                query = filter.query,
                typeFilter = filter.typeFilter,
                publishFilter = filter.publishFilter,
            )
        }
        val metrics = if (!auth.isAdmin) {
            AdminDashboardMetrics()
        } else {
            val published = data.resources.count { it.isPublished }
            AdminDashboardMetrics(
                totalResources = data.resources.size,
                publishedResources = published,
                draftResources = (data.resources.size - published).coerceAtLeast(0),
                totalCategories = data.categories.size,
            )
        }
        AdminDashboardUiState(
            isAuthenticated = auth.isAuthenticated,
            isAdmin = auth.isAdmin,
            metrics = metrics,
            allResources = if (auth.isAdmin) data.resources else emptyList(),
            filteredResources = filtered,
            categories = if (auth.isAdmin) data.categories else emptyList(),
            loadState = data.loadState,
            searchQuery = filter.query,
            selectedTypeFilter = filter.typeFilter,
            selectedPublishFilter = filter.publishFilter,
            mutatingResourceIds = mutation.mutatingIds,
            pendingDeleteItem = mutation.pendingDelete,
            isDeleting = mutation.deleting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AdminDashboardUiState(),
    )

    init {
        viewModelScope.launch {
            authFlow.collect { auth ->
                if (auth.isAdmin) {
                    adminResourceRepository.refreshAdminCatalog()
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            profileRepository.refreshProfile()
            val result = adminResourceRepository.refreshAdminCatalog()
            result.onFailure { emitFailure(it) }
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSelectTypeFilter(type: ContentType?) {
        selectedTypeFilter.value = type
    }

    fun onSelectPublishFilter(filter: AdminPublishFilter) {
        selectedPublishFilter.value = filter
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedTypeFilter.value = null
        selectedPublishFilter.value = AdminPublishFilter.ALL
    }

    fun togglePublishStatus(item: ContentItem) {
        if (mutatingResourceIds.value.contains(item.id)) return
        viewModelScope.launch {
            mutatingResourceIds.update { it + item.id }
            val nextPublished = !item.isPublished
            adminResourceRepository.setPublished(item.id, nextPublished).fold(
                onSuccess = {
                    _events.emit(AdminDashboardEvent.PublishToggled(nextPublished))
                },
                onFailure = { err ->
                    emitFailure(err)
                },
            )
            mutatingResourceIds.update { it - item.id }
        }
    }

    fun requestDelete(item: ContentItem) {
        pendingDeleteItem.value = item
    }

    fun dismissDelete() {
        if (!isDeleting.value) {
            pendingDeleteItem.value = null
        }
    }

    fun confirmDelete() {
        val target = pendingDeleteItem.value ?: return
        if (isDeleting.value) return
        viewModelScope.launch {
            isDeleting.value = true
            adminResourceRepository.deleteResource(target.id).fold(
                onSuccess = {
                    pendingDeleteItem.value = null
                    _events.emit(AdminDashboardEvent.ResourceDeleted)
                },
                onFailure = { err ->
                    pendingDeleteItem.value = null
                    emitFailure(err)
                },
            )
            isDeleting.value = false
        }
    }

    private suspend fun emitFailure(error: Throwable) {
        when (error) {
            BackendFailure.Offline -> _events.emit(AdminDashboardEvent.Offline)
            BackendFailure.AuthRequired,
            is BackendFailure.Unauthorized,
            -> _events.emit(AdminDashboardEvent.Unauthorized)
            else -> _events.emit(
                AdminDashboardEvent.Error(error.localizedMessage ?: "Admin request failed."),
            )
        }
    }

    private fun filterAdminResources(
        items: List<ContentItem>,
        categories: List<CategoryRecord>,
        query: String,
        typeFilter: ContentType?,
        publishFilter: AdminPublishFilter,
    ): List<ContentItem> {
        val cleanQuery = query.trim().lowercase()
        val categoriesById = categories.associateBy { it.id }
        return items.filter { item ->
            val matchesPublish = when (publishFilter) {
                AdminPublishFilter.ALL -> true
                AdminPublishFilter.PUBLISHED -> item.isPublished
                AdminPublishFilter.DRAFT -> !item.isPublished
            }
            val matchesType = typeFilter == null || item.type == typeFilter
            val cat = item.categoryId?.let { categoriesById[it] }
            val matchesQuery = cleanQuery.isEmpty() ||
                item.titleEn.lowercase().contains(cleanQuery) ||
                item.titleKn.lowercase().contains(cleanQuery) ||
                item.descriptionEn.lowercase().contains(cleanQuery) ||
                item.descriptionKn.lowercase().contains(cleanQuery) ||
                item.type.name.lowercase().contains(cleanQuery) ||
                (cat?.titleEn?.lowercase()?.contains(cleanQuery) == true) ||
                (cat?.titleKn?.lowercase()?.contains(cleanQuery) == true)

            matchesPublish && matchesType && matchesQuery
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val profileRepository: ProfileRepository,
        private val adminResourceRepository: AdminResourceRepository,
        private val categoryRepository: CategoryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AdminDashboardViewModel(
                authRepository = authRepository,
                profileRepository = profileRepository,
                adminResourceRepository = adminResourceRepository,
                categoryRepository = categoryRepository,
            ) as T
    }
}
