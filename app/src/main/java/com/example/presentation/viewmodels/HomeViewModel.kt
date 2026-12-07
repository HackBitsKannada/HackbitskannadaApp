package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.domain.models.TechTrack
import com.example.domain.models.UserProfile
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.AuthSessionState
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val userName: String? = null,
    val isAuthenticated: Boolean = false,
    val loadState: ResourceLoadState = ResourceLoadState.Loading,
    val categoryLoadState: ResourceLoadState = ResourceLoadState.Loading,
    val categories: List<CategoryRecord> = emptyList(),
    val categoryCounts: Map<ContentType, Int> = emptyMap(),
    val featuredEditorial: ContentItem? = null,
    val selectedTrack: TechTrack? = null,
    val searchQuery: String = "",
    val searchResults: List<ContentItem> = emptyList(),
    val latestResources: List<ContentItem> = emptyList(),
    val recentResources: List<ContentItem> = emptyList(),
    val popularTools: List<ContentItem> = emptyList(),
    val featuredEbooks: List<ContentItem> = emptyList(),
    val recommendedVideos: List<ContentItem> = emptyList(),
    val latestApplications: List<ContentItem> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
)

class HomeViewModel(
    private val contentRepository: ContentRepository,
    private val categoryRepository: CategoryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedTrack = MutableStateFlow<TechTrack?>(null)
    private val _events = MutableSharedFlow<UiFeedbackEvent>()
    val events: SharedFlow<UiFeedbackEvent> = _events

    private data class UserContext(
        val session: AuthSessionState,
        val profile: UserProfile?,
        val bookmarkedIds: Set<String>,
    )

    private data class CatalogContext(
        val items: List<ContentItem>,
        val categories: List<CategoryRecord>,
        val loadState: ResourceLoadState,
        val categoryLoadState: ResourceLoadState,
    )

    private val userFlow = combine(
        authRepository.observeSession(),
        profileRepository.observeProfile(),
        bookmarkRepository.observeBookmarkedIds(),
    ) { session, profile, bookmarkedIds ->
        UserContext(session, profile, bookmarkedIds)
    }

    private val catalogFlow = combine(
        contentRepository.observeAllContent(),
        categoryRepository.observeCategories(),
        contentRepository.observeLoadState(),
        categoryRepository.observeLoadState(),
    ) { items, categories, loadState, categoryLoadState ->
        CatalogContext(items, categories, loadState, categoryLoadState)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        catalogFlow,
        userFlow,
        searchQuery,
        selectedTrack,
    ) { catalog, user, query, track ->
        val items = catalog.items
        val trackFiltered = if (track == null) items else items.filter { it.track == track }
        val normalizedQuery = query.trim().lowercase()
        val matchingSearch = if (normalizedQuery.isEmpty()) {
            emptyList()
        } else {
            trackFiltered.filter { item ->
                item.titleEn.lowercase().contains(normalizedQuery) ||
                    item.titleKn.lowercase().contains(normalizedQuery) ||
                    item.summaryEn.lowercase().contains(normalizedQuery) ||
                    item.summaryKn.lowercase().contains(normalizedQuery) ||
                    item.tags.any { it.lowercase().contains(normalizedQuery) }
            }
        }

        val featured = items.firstOrNull { it.isFeaturedEditorial }
        val latest = trackFiltered.take(10)
        val recent = trackFiltered.filter { it.id != featured?.id }.take(5)
        val tools = trackFiltered.filter { it.type == ContentType.TOOL }
        val ebooks = trackFiltered.filter { it.type == ContentType.EBOOK && !it.isFeaturedEditorial }
        val videos = trackFiltered.filter { it.type == ContentType.VIDEO }
        val apps = trackFiltered.filter { it.type == ContentType.APPLICATION }

        val resolvedName = user.profile?.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() }
            ?: user.session.email?.substringBefore("@")?.takeIf { user.session.isAuthenticated && it.isNotBlank() }

        val publishedSortedCategories = catalog.categories
            .filter { it.isPublished }
            .sortedBy { it.sortOrder }
        val categoryCounts = ContentType.entries.associateWith { type ->
            items.count { it.type == type }
        }

        HomeUiState(
            userName = resolvedName,
            isAuthenticated = user.session.isAuthenticated,
            loadState = catalog.loadState,
            categoryLoadState = catalog.categoryLoadState,
            categories = publishedSortedCategories,
            categoryCounts = categoryCounts,
            featuredEditorial = featured,
            selectedTrack = track,
            searchQuery = query,
            searchResults = matchingSearch,
            latestResources = latest,
            recentResources = recent,
            popularTools = tools,
            featuredEbooks = ebooks.ifEmpty { trackFiltered.filter { it.type == ContentType.EBOOK } },
            recommendedVideos = videos,
            latestApplications = apps,
            bookmarkedIds = user.bookmarkedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            coroutineScope {
                launch { categoryRepository.refreshPublishedCategories() }
                launch { contentRepository.refreshCatalog() }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTrack(track: TechTrack?) {
        selectedTrack.value = if (selectedTrack.value == track) null else track
    }

    fun toggleBookmark(contentId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(contentId).fold(
                onSuccess = { added ->
                    _events.emit(if (added) UiFeedbackEvent.Bookmarked else UiFeedbackEvent.Unbookmarked)
                },
                onFailure = { error ->
                    val failure = error as? com.example.domain.models.BackendFailure
                    _events.emit(failure?.toFeedbackEvent() ?: UiFeedbackEvent.Error(error.localizedMessage ?: "Failed"))
                },
            )
        }
    }

    class Factory(
        private val contentRepository: ContentRepository,
        private val categoryRepository: CategoryRepository,
        private val bookmarkRepository: BookmarkRepository,
        private val profileRepository: ProfileRepository,
        private val authRepository: AuthRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(
                contentRepository = contentRepository,
                categoryRepository = categoryRepository,
                bookmarkRepository = bookmarkRepository,
                profileRepository = profileRepository,
                authRepository = authRepository,
            ) as T
    }
}
