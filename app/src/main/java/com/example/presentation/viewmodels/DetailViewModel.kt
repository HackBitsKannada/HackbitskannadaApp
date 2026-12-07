package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ContentRepository
import com.example.domain.repositories.LibraryRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val isNotConfigured: Boolean = false,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
    val item: ContentItem? = null,
    val category: CategoryRecord? = null,
    val isBookmarked: Boolean = false,
    val isSaved: Boolean = false,
)

sealed interface DetailMessage {
    data object Bookmarked : DetailMessage
    data object Unbookmarked : DetailMessage
    data object Saved : DetailMessage
    data object Unsaved : DetailMessage
    data object AuthRequired : DetailMessage
    data object Offline : DetailMessage
    data object NotConfigured : DetailMessage
    data class Error(val message: String) : DetailMessage
}

class DetailViewModel(
    private val contentId: String,
    private val contentRepository: ContentRepository,
    private val libraryRepository: LibraryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val categoryRepository: CategoryRepository? = null,
) : ViewModel() {

    private val normalizedId = contentId.trim()
    private val _messages = MutableSharedFlow<DetailMessage>()
    val messages: SharedFlow<DetailMessage> = _messages

    private val fetchLoading = MutableStateFlow(true)
    private val fetchOffline = MutableStateFlow(false)
    private val fetchNotConfigured = MutableStateFlow(false)
    private val fetchError = MutableStateFlow<String?>(null)
    private val fetchNotFound = MutableStateFlow(false)

    private data class FetchStatus(
        val loading: Boolean,
        val offline: Boolean,
        val notConfigured: Boolean,
        val notFound: Boolean,
        val error: String?,
    )

    private val fetchStatus = combine(
        fetchLoading,
        fetchOffline,
        fetchNotConfigured,
        fetchNotFound,
        fetchError,
    ) { loading, offline, notConfigured, notFound, error ->
        FetchStatus(loading, offline, notConfigured, notFound, error)
    }

    private val categoriesFlow = categoryRepository?.observeCategories() ?: flowOf(emptyList())

    val uiState: StateFlow<DetailUiState> = combine(
        contentRepository.observeContentById(normalizedId),
        categoriesFlow,
        libraryRepository.observeLibraryState(),
        bookmarkRepository.observeBookmarkedIds(),
        fetchStatus,
    ) { item, categories, library, bookmarkedIds, status ->
        val matchedCategory = item?.let { resource ->
            resource.categoryId?.let { cid -> categories.firstOrNull { it.id == cid } }
                ?: categories.firstOrNull { it.contentType == resource.type }
        }
        DetailUiState(
            isLoading = status.loading && item == null,
            isOffline = status.offline && item == null,
            isNotConfigured = status.notConfigured && item == null,
            isNotFound = status.notFound && item == null,
            errorMessage = if (item == null) status.error else null,
            item = item,
            category = matchedCategory,
            isBookmarked = normalizedId.isNotEmpty() && bookmarkedIds.contains(normalizedId),
            isSaved = normalizedId.isNotEmpty() && library.savedIds.contains(normalizedId),
        )
    }.catch { error ->
        emit(
            DetailUiState(
                isLoading = false,
                isNotFound = false,
                errorMessage = error.localizedMessage ?: "Error loading content",
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DetailUiState(isLoading = true),
    )

    init {
        refreshDetail()
    }

    fun refreshDetail() {
        viewModelScope.launch {
            if (normalizedId.isEmpty()) {
                fetchOffline.value = false
                fetchNotConfigured.value = false
                fetchError.value = null
                fetchNotFound.value = true
                fetchLoading.value = false
                return@launch
            }

            fetchLoading.value = true
            fetchOffline.value = false
            fetchNotConfigured.value = false
            fetchNotFound.value = false
            fetchError.value = null

            val categoryJob = categoryRepository?.let { repo ->
                launch { repo.refreshPublishedCategories() }
            }

            val result = contentRepository.fetchResourceById(normalizedId)
            result.fold(
                onSuccess = {
                    libraryRepository.recordHistory(normalizedId, progressPercent = 45)
                },
                onFailure = { error ->
                    when (error) {
                        BackendFailure.Offline -> fetchOffline.value = true
                        BackendFailure.NotConfigured -> fetchNotConfigured.value = true
                        is BackendFailure.NotFound -> fetchNotFound.value = true
                        else -> fetchError.value = error.localizedMessage ?: "Failed to load resource"
                    }
                },
            )
            categoryJob?.join()
            fetchLoading.value = false
        }
    }

    fun toggleBookmark() {
        if (normalizedId.isEmpty()) return
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(normalizedId).fold(
                onSuccess = { added ->
                    _messages.emit(if (added) DetailMessage.Bookmarked else DetailMessage.Unbookmarked)
                },
                onFailure = { error ->
                    val message = when (error) {
                        BackendFailure.AuthRequired -> DetailMessage.AuthRequired
                        BackendFailure.Offline -> DetailMessage.Offline
                        BackendFailure.NotConfigured -> DetailMessage.NotConfigured
                        else -> DetailMessage.Error(error.localizedMessage ?: "Bookmark update failed")
                    }
                    _messages.emit(message)
                },
            )
        }
    }

    fun toggleSaved() {
        if (normalizedId.isEmpty()) return
        viewModelScope.launch {
            val added = libraryRepository.toggleSaved(normalizedId)
            _messages.emit(if (added) DetailMessage.Saved else DetailMessage.Unsaved)
        }
    }

    class Factory(
        private val contentId: String,
        private val contentRepository: ContentRepository,
        private val libraryRepository: LibraryRepository,
        private val bookmarkRepository: BookmarkRepository,
        private val categoryRepository: CategoryRepository? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailViewModel(
                contentId = contentId,
                contentRepository = contentRepository,
                libraryRepository = libraryRepository,
                bookmarkRepository = bookmarkRepository,
                categoryRepository = categoryRepository,
            ) as T
    }
}
