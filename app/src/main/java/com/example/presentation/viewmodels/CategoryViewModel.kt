package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentLanguage
import com.example.domain.models.ContentType
import com.example.domain.models.DifficultyLevel
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.BookmarkRepository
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

enum class PriceFilter { ALL, FREE, PRO }
enum class LanguageFilter { ALL, KANNADA, ENGLISH }

data class CategoryUiState(
    val category: ContentType = ContentType.VIDEO,
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val isNotConfigured: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val priceFilter: PriceFilter = PriceFilter.ALL,
    val languageFilter: LanguageFilter = LanguageFilter.ALL,
    val levelFilter: DifficultyLevel? = null,
    val items: List<ContentItem> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
)

class CategoryViewModel(
    private val category: ContentType,
    private val contentRepository: ContentRepository,
    private val libraryRepository: LibraryRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val isLoading = MutableStateFlow(true)
    private val isOffline = MutableStateFlow(false)
    private val isNotConfigured = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val priceFilter = MutableStateFlow(PriceFilter.ALL)
    private val languageFilter = MutableStateFlow(LanguageFilter.ALL)
    private val levelFilter = MutableStateFlow<DifficultyLevel?>(null)

    private val _events = MutableSharedFlow<UiFeedbackEvent>()
    val events: SharedFlow<UiFeedbackEvent> = _events

    private data class StatusFlags(
        val loading: Boolean,
        val offline: Boolean,
        val notConfigured: Boolean,
        val error: String?,
    )

    private data class FilterParams(
        val status: StatusFlags,
        val query: String,
        val price: PriceFilter,
        val language: LanguageFilter,
        val level: DifficultyLevel?,
    )

    private val statusFlags = combine(
        isLoading,
        isOffline,
        isNotConfigured,
        errorMessage,
    ) { loading, offline, notConfigured, error ->
        StatusFlags(loading, offline, notConfigured, error)
    }

    private val queryAndFilters = combine(
        searchQuery,
        priceFilter,
        languageFilter,
        levelFilter,
    ) { query, price, lang, level ->
        FilterParams(
            status = StatusFlags(false, false, false, null),
            query = query,
            price = price,
            language = lang,
            level = level,
        )
    }

    private val filterParams = combine(statusFlags, queryAndFilters) { status, params ->
        params.copy(status = status)
    }

    private val userLists = combine(
        libraryRepository.observeLibraryState(),
        bookmarkRepository.observeBookmarkedIds(),
    ) { library, bookmarks ->
        library.savedIds to bookmarks
    }

    val uiState: StateFlow<CategoryUiState> = combine(
        contentRepository.observeByCategory(category),
        userLists,
        filterParams,
    ) { allItems, (savedIds, bookmarkedIds), params ->
        val q = params.query.trim().lowercase()
        val filtered = allItems.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.titleEn.lowercase().contains(q) ||
                item.titleKn.lowercase().contains(q) ||
                item.summaryEn.lowercase().contains(q) ||
                item.summaryKn.lowercase().contains(q) ||
                item.author.lowercase().contains(q) ||
                item.tags.any { it.lowercase().contains(q) }

            val matchesPrice = when (params.price) {
                PriceFilter.ALL -> true
                PriceFilter.FREE -> item.isFree
                PriceFilter.PRO -> !item.isFree
            }

            val matchesLanguage = when (params.language) {
                LanguageFilter.ALL -> true
                LanguageFilter.KANNADA -> item.language == ContentLanguage.KANNADA || item.language == ContentLanguage.BILINGUAL
                LanguageFilter.ENGLISH -> item.language == ContentLanguage.ENGLISH || item.language == ContentLanguage.BILINGUAL
            }

            val matchesLevel = params.level == null || item.level == params.level

            matchesQuery && matchesPrice && matchesLanguage && matchesLevel
        }

        CategoryUiState(
            category = category,
            isLoading = params.status.loading,
            isOffline = params.status.offline,
            isNotConfigured = params.status.notConfigured,
            errorMessage = params.status.error,
            searchQuery = params.query,
            priceFilter = params.price,
            languageFilter = params.language,
            levelFilter = params.level,
            items = filtered,
            bookmarkedIds = bookmarkedIds,
            savedIds = savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoryUiState(category = category, isLoading = true),
    )

    init {
        loadCategory()
    }

    fun loadCategory() {
        viewModelScope.launch {
            isLoading.value = true
            isOffline.value = false
            isNotConfigured.value = false
            errorMessage.value = null
            val result = contentRepository.refreshCatalog()
            if (result.isFailure) {
                when (val ex = result.exceptionOrNull()) {
                    BackendFailure.Offline -> isOffline.value = true
                    BackendFailure.NotConfigured -> isNotConfigured.value = true
                    else -> errorMessage.value = ex?.localizedMessage ?: "Failed to load"
                }
            }
            isLoading.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectPriceFilter(filter: PriceFilter) {
        priceFilter.value = filter
    }

    fun selectLanguageFilter(filter: LanguageFilter) {
        languageFilter.value = filter
    }

    fun selectLevelFilter(level: DifficultyLevel?) {
        levelFilter.value = if (levelFilter.value == level) null else level
    }

    fun resetFilters() {
        searchQuery.value = ""
        priceFilter.value = PriceFilter.ALL
        languageFilter.value = LanguageFilter.ALL
        levelFilter.value = null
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
        private val category: ContentType,
        private val contentRepository: ContentRepository,
        private val libraryRepository: LibraryRepository,
        private val bookmarkRepository: BookmarkRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CategoryViewModel(category, contentRepository, libraryRepository, bookmarkRepository) as T
    }
}
