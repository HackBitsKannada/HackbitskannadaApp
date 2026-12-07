package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.LibraryRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryOverview(
    val type: ContentType,
    val count: Int,
    val featuredItem: ContentItem?,
    val categoryMeta: CategoryRecord? = null,
)

data class ExploreUiState(
    val loadState: ResourceLoadState = ResourceLoadState.Loading,
    val searchQuery: String = "",
    val selectedCategory: ContentType? = null,
    val categories: List<CategoryOverview> = emptyList(),
    val filteredItems: List<ContentItem> = emptyList(),
    val searchResults: List<ContentItem> = emptyList(),
    val spotlightItems: List<ContentItem> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
)

class ExploreViewModel(
    private val contentRepository: ContentRepository,
    private val categoryRepository: CategoryRepository,
    private val libraryRepository: LibraryRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<ContentType?>(null)
    private val _events = MutableSharedFlow<UiFeedbackEvent>()
    val events: SharedFlow<UiFeedbackEvent> = _events

    private data class RemoteCatalogSlice(
        val items: List<ContentItem>,
        val publishedCategories: List<CategoryRecord>,
        val loadState: ResourceLoadState,
    )

    private val remoteSlice = combine(
        contentRepository.observeAllContent(),
        categoryRepository.observeCategories(),
        contentRepository.observeLoadState(),
    ) { items, categories, loadState ->
        RemoteCatalogSlice(items, categories, loadState)
    }

    val uiState: StateFlow<ExploreUiState> = combine(
        remoteSlice,
        libraryRepository.observeLibraryState(),
        bookmarkRepository.observeBookmarkedIds(),
        searchQuery,
        selectedCategory,
    ) { remote, library, bookmarkedIds, query, category ->
        val items = remote.items
        val metaByType = remote.publishedCategories.associateBy { it.contentType }
        val overviews = ContentType.entries.map { type ->
            val typeItems = items.filter { it.type == type }
            CategoryOverview(
                type = type,
                count = typeItems.size,
                featuredItem = typeItems.firstOrNull { it.isPopular } ?: typeItems.firstOrNull(),
                categoryMeta = metaByType[type],
            )
        }

        val categoryScoped = if (category == null) items else items.filter { it.type == category }
        val trimmed = query.trim().lowercase()
        val matching = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            categoryScoped.filter { item ->
                item.titleEn.lowercase().contains(trimmed) ||
                    item.titleKn.lowercase().contains(trimmed) ||
                    item.summaryEn.lowercase().contains(trimmed) ||
                    item.summaryKn.lowercase().contains(trimmed) ||
                    item.author.lowercase().contains(trimmed) ||
                    item.tags.any { it.lowercase().contains(trimmed) }
            }
        }

        ExploreUiState(
            loadState = remote.loadState,
            searchQuery = query,
            selectedCategory = category,
            categories = overviews,
            filteredItems = categoryScoped,
            searchResults = matching,
            spotlightItems = items.filter { it.isPopular }.take(4),
            bookmarkedIds = bookmarkedIds,
            savedIds = library.savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            categoryRepository.refreshPublishedCategories()
            contentRepository.refreshCatalog()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(category: ContentType?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun toggleBookmark(contentId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(contentId).fold(
                onSuccess = { added ->
                    _events.emit(if (added) UiFeedbackEvent.Bookmarked else UiFeedbackEvent.Unbookmarked)
                },
                onFailure = { error ->
                    val failure = error as? BackendFailure
                    _events.emit(failure?.toFeedbackEvent() ?: UiFeedbackEvent.Error(error.localizedMessage ?: "Failed"))
                },
            )
        }
    }

    fun toggleSaved(contentId: String) {
        viewModelScope.launch { libraryRepository.toggleSaved(contentId) }
    }

    class Factory(
        private val contentRepository: ContentRepository,
        private val categoryRepository: CategoryRepository,
        private val libraryRepository: LibraryRepository,
        private val bookmarkRepository: BookmarkRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExploreViewModel(
                contentRepository = contentRepository,
                categoryRepository = categoryRepository,
                libraryRepository = libraryRepository,
                bookmarkRepository = bookmarkRepository,
            ) as T
    }
}
