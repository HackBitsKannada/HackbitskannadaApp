package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentItem
import com.example.domain.models.LibrarySection
import com.example.domain.models.ResourceLoadState
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.LibraryRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryItemUi(
    val item: ContentItem,
    val progressPercent: Int,
)

data class LibraryUiState(
    val selectedSection: LibrarySection = LibrarySection.BOOKMARKS,
    val isAuthenticated: Boolean = false,
    val isBookmarkSyncing: Boolean = false,
    val loadState: ResourceLoadState = ResourceLoadState.Idle,
    val bookmarkError: BackendFailure? = null,
    val purchases: List<ContentItem> = emptyList(),
    val downloads: List<ContentItem> = emptyList(),
    val saved: List<ContentItem> = emptyList(),
    val bookmarks: List<ContentItem> = emptyList(),
    val history: List<HistoryItemUi> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
)

class LibraryViewModel(
    initialSection: LibrarySection,
    private val contentRepository: ContentRepository,
    private val libraryRepository: LibraryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val selectedSection = MutableStateFlow(initialSection)
    private val isBookmarkSyncing = MutableStateFlow(false)
    private val _events = MutableSharedFlow<UiFeedbackEvent>()
    val events: SharedFlow<UiFeedbackEvent> = _events

    init {
        refresh()
    }

    private val authBookmarkState = combine(
        authRepository.observeSession(),
        bookmarkRepository.observeBookmarkedIds(),
        bookmarkRepository.observeLastError(),
        isBookmarkSyncing,
    ) { session, bookmarkedIds, error, syncing ->
        AuthBookmarkSlice(session.isAuthenticated, bookmarkedIds, error, syncing)
    }

    private data class AuthBookmarkSlice(
        val isAuthenticated: Boolean,
        val bookmarkedIds: Set<String>,
        val error: BackendFailure?,
        val isSyncing: Boolean,
    )

    private val catalogState = combine(
        contentRepository.observeAllContent(),
        contentRepository.observeLoadState(),
    ) { catalog, loadState ->
        catalog to loadState
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        catalogState,
        libraryRepository.observeLibraryState(),
        authBookmarkState,
        selectedSection,
    ) { (catalog, loadState), library, authSlice, section ->
        val byId = catalog.associateBy { it.id }
        LibraryUiState(
            selectedSection = section,
            isAuthenticated = authSlice.isAuthenticated,
            isBookmarkSyncing = authSlice.isSyncing,
            loadState = loadState,
            bookmarkError = authSlice.error,
            purchases = library.purchasedIds.mapNotNull { byId[it] },
            downloads = library.downloadedIds.mapNotNull { byId[it] },
            saved = library.savedIds.mapNotNull { byId[it] },
            bookmarks = authSlice.bookmarkedIds.mapNotNull { byId[it] },
            history = library.history.mapNotNull { entry ->
                byId[entry.contentId]?.let { HistoryItemUi(it, entry.progressPercent) }
            },
            bookmarkedIds = authSlice.bookmarkedIds,
            savedIds = library.savedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(selectedSection = initialSection),
    )

    fun selectSection(section: LibrarySection) {
        selectedSection.value = section
    }

    fun refresh() {
        viewModelScope.launch {
            isBookmarkSyncing.value = true
            try {
                contentRepository.refreshCatalog()
                if (authRepository.observeSession().first().isAuthenticated) {
                    bookmarkRepository.syncBookmarks()
                }
            } finally {
                isBookmarkSyncing.value = false
            }
        }
    }

    fun syncBookmarks() {
        refresh()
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

    fun clearHistory() {
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    class Factory(
        private val initialSection: LibrarySection,
        private val contentRepository: ContentRepository,
        private val libraryRepository: LibraryRepository,
        private val bookmarkRepository: BookmarkRepository,
        private val authRepository: AuthRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(
                initialSection = initialSection,
                contentRepository = contentRepository,
                libraryRepository = libraryRepository,
                bookmarkRepository = bookmarkRepository,
                authRepository = authRepository,
            ) as T
    }
}
