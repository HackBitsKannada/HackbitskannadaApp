package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.SupabaseConfig
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.formatInrPrice
import com.example.domain.repositories.AdminResourceDraft
import com.example.domain.repositories.AdminResourceRepository
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.CategoryRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminEditorFieldError {
    TITLE_EN_EMPTY,
    INVALID_CATEGORY,
    INVALID_PRICE,
    PAID_NEEDS_POSITIVE_PRICE,
    INVALID_THUMBNAIL_URL,
    INVALID_CONTENT_URL,
}

data class AdminResourceEditorUiState(
    val isAuthenticated: Boolean = false,
    val isAdmin: Boolean = false,
    val isEditMode: Boolean = false,
    val resourceId: String? = null,
    val isInitialLoading: Boolean = false,
    val isNotFound: Boolean = false,
    val categories: List<CategoryRecord> = emptyList(),
    val selectedCategoryId: Long? = null,
    val selectedContentType: ContentType = ContentType.EBOOK,
    val titleEn: String = "",
    val titleKn: String = "",
    val descriptionEn: String = "",
    val descriptionKn: String = "",
    val thumbnailUrl: String = "",
    val contentUrl: String = "",
    val isFree: Boolean = true,
    val priceInput: String = "0",
    val isPublished: Boolean = false,
    val fieldErrors: Set<AdminEditorFieldError> = emptySet(),
    val isSaving: Boolean = false,
    val loadErrorMessage: String? = null,
    val saveErrorMessage: String? = null,
)

sealed interface AdminEditorEvent {
    data class Saved(val isEdit: Boolean) : AdminEditorEvent
    data object Offline : AdminEditorEvent
    data object Unauthorized : AdminEditorEvent
    data class Error(val message: String) : AdminEditorEvent
}

class AdminResourceEditorViewModel(
    private val resourceId: String?,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val adminResourceRepository: AdminResourceRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    private val cleanResourceId = resourceId?.trim()?.takeIf { it.isNotEmpty() }
    private var formInitialized = false
    private var contentTypeManuallyPicked = false

    private val _uiState = MutableStateFlow(
        AdminResourceEditorUiState(
            isEditMode = cleanResourceId != null,
            resourceId = cleanResourceId,
            isInitialLoading = true,
        ),
    )
    val uiState: StateFlow<AdminResourceEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AdminEditorEvent>()
    val events: SharedFlow<AdminEditorEvent> = _events

    init {
        viewModelScope.launch {
            combine(
                authRepository.observeSession(),
                profileRepository.observeProfile(),
            ) { session, profile ->
                session.isAuthenticated to (session.isAuthenticated && (profile?.isAdmin == true))
            }.collect { (authenticated, isAdmin) ->
                _uiState.update {
                    it.copy(
                        isAuthenticated = authenticated,
                        isAdmin = isAdmin,
                    )
                }
                if (isAdmin) {
                    loadEditorData()
                } else {
                    _uiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    fun reload() {
        viewModelScope.launch {
            profileRepository.refreshProfile()
            if (_uiState.value.isAdmin) {
                formInitialized = false
                loadEditorData()
            }
        }
    }

    private suspend fun loadEditorData() {
        _uiState.update { it.copy(isInitialLoading = true, loadErrorMessage = null, isNotFound = false) }

        var categories = adminResourceRepository.observeAdminCategories().first()
            .ifEmpty { categoryRepository.observeCategories().first() }
        var resources = adminResourceRepository.observeAdminResources().first()

        val needsRefresh = categories.isEmpty() ||
            (cleanResourceId != null && resources.none { it.id == cleanResourceId })

        if (needsRefresh) {
            val refreshResult = adminResourceRepository.refreshAdminCatalog()
            refreshResult.onFailure { failure ->
                if (categories.isEmpty() && cleanResourceId != null) {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            loadErrorMessage = failure.localizedMessage ?: "Failed to load resource.",
                        )
                    }
                    return
                }
            }
            categories = adminResourceRepository.observeAdminCategories().first()
                .ifEmpty { categoryRepository.observeCategories().first() }
            resources = adminResourceRepository.observeAdminResources().first()
        }

        val existingItem: ContentItem? = cleanResourceId?.let { targetId ->
            resources.firstOrNull { it.id == targetId }
        }

        if (cleanResourceId != null && existingItem == null) {
            _uiState.update {
                it.copy(
                    isInitialLoading = false,
                    isNotFound = true,
                    categories = categories,
                )
            }
            return
        }

        _uiState.update { current ->
            if (formInitialized) {
                current.copy(
                    isInitialLoading = false,
                    categories = categories,
                    selectedCategoryId = current.selectedCategoryId ?: categories.firstOrNull()?.id,
                )
            } else if (existingItem != null) {
                formInitialized = true
                contentTypeManuallyPicked = true
                current.copy(
                    isInitialLoading = false,
                    categories = categories,
                    selectedCategoryId = existingItem.categoryId
                        ?: categories.firstOrNull { it.contentType == existingItem.type }?.id
                        ?: categories.firstOrNull()?.id,
                    selectedContentType = existingItem.type,
                    titleEn = existingItem.titleEn,
                    titleKn = existingItem.titleKn,
                    descriptionEn = existingItem.descriptionEn,
                    descriptionKn = existingItem.descriptionKn,
                    thumbnailUrl = existingItem.thumbnailUrl.orEmpty(),
                    contentUrl = existingItem.externalUrl,
                    isFree = existingItem.isFree,
                    priceInput = if (existingItem.isFree) "0" else existingItem.priceInr.formatInrPrice(),
                    isPublished = existingItem.isPublished,
                    fieldErrors = emptySet(),
                )
            } else {
                formInitialized = true
                val defaultCategory = categories.firstOrNull()
                current.copy(
                    isInitialLoading = false,
                    categories = categories,
                    selectedCategoryId = defaultCategory?.id,
                    selectedContentType = defaultCategory?.contentType ?: ContentType.EBOOK,
                    isFree = true,
                    priceInput = "0",
                    isPublished = false,
                    fieldErrors = emptySet(),
                )
            }
        }
    }

    fun onTitleEnChange(value: String) {
        _uiState.update {
            it.copy(
                titleEn = value,
                fieldErrors = it.fieldErrors - AdminEditorFieldError.TITLE_EN_EMPTY,
                saveErrorMessage = null,
            )
        }
    }

    fun onTitleKnChange(value: String) {
        _uiState.update { it.copy(titleKn = value, saveErrorMessage = null) }
    }

    fun onDescriptionEnChange(value: String) {
        _uiState.update { it.copy(descriptionEn = value, saveErrorMessage = null) }
    }

    fun onDescriptionKnChange(value: String) {
        _uiState.update { it.copy(descriptionKn = value, saveErrorMessage = null) }
    }

    fun onSelectCategory(category: CategoryRecord) {
        _uiState.update {
            it.copy(
                selectedCategoryId = category.id,
                selectedContentType = if (contentTypeManuallyPicked) it.selectedContentType else category.contentType,
                fieldErrors = it.fieldErrors - AdminEditorFieldError.INVALID_CATEGORY,
                saveErrorMessage = null,
            )
        }
    }

    fun onSelectContentType(type: ContentType) {
        contentTypeManuallyPicked = true
        _uiState.update { it.copy(selectedContentType = type, saveErrorMessage = null) }
    }

    fun onThumbnailUrlChange(value: String) {
        _uiState.update {
            it.copy(
                thumbnailUrl = value,
                fieldErrors = it.fieldErrors - AdminEditorFieldError.INVALID_THUMBNAIL_URL,
                saveErrorMessage = null,
            )
        }
    }

    fun onContentUrlChange(value: String) {
        _uiState.update {
            it.copy(
                contentUrl = value,
                fieldErrors = it.fieldErrors - AdminEditorFieldError.INVALID_CONTENT_URL,
                saveErrorMessage = null,
            )
        }
    }

    fun onFreeToggle(isFree: Boolean) {
        _uiState.update {
            it.copy(
                isFree = isFree,
                priceInput = if (isFree) "0" else it.priceInput.takeIf { p -> (p.toDoubleOrNull() ?: 0.0) > 0.0 } ?: "",
                fieldErrors = it.fieldErrors - AdminEditorFieldError.INVALID_PRICE - AdminEditorFieldError.PAID_NEEDS_POSITIVE_PRICE,
                saveErrorMessage = null,
            )
        }
    }

    fun onPriceInputChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        _uiState.update {
            it.copy(
                priceInput = filtered,
                fieldErrors = it.fieldErrors - AdminEditorFieldError.INVALID_PRICE - AdminEditorFieldError.PAID_NEEDS_POSITIVE_PRICE,
                saveErrorMessage = null,
            )
        }
    }

    fun onPublishedToggle(isPublished: Boolean) {
        _uiState.update { it.copy(isPublished = isPublished, saveErrorMessage = null) }
    }

    fun save() {
        val current = _uiState.value
        if (current.isSaving || !current.isAdmin) return

        val errors = mutableSetOf<AdminEditorFieldError>()
        if (current.titleEn.trim().isEmpty()) {
            errors.add(AdminEditorFieldError.TITLE_EN_EMPTY)
        }
        val categoryId = current.selectedCategoryId
        if (categoryId == null || categoryId <= 0L) {
            errors.add(AdminEditorFieldError.INVALID_CATEGORY)
        }
        val parsedPrice = if (current.isFree) {
            0.0
        } else {
            val p = current.priceInput.trim().toDoubleOrNull()
            if (p == null || p < 0.0 || p.isNaN() || p.isInfinite()) {
                errors.add(AdminEditorFieldError.INVALID_PRICE)
                null
            } else if (p <= 0.0) {
                errors.add(AdminEditorFieldError.PAID_NEEDS_POSITIVE_PRICE)
                null
            } else {
                p
            }
        }
        val cleanThumb = current.thumbnailUrl.trim()
        if (cleanThumb.isNotEmpty() && SupabaseConfig.sanitizeExternalUrl(cleanThumb) == null) {
            errors.add(AdminEditorFieldError.INVALID_THUMBNAIL_URL)
        }
        val cleanContent = current.contentUrl.trim()
        if (cleanContent.isNotEmpty() && SupabaseConfig.sanitizeExternalUrl(cleanContent) == null) {
            errors.add(AdminEditorFieldError.INVALID_CONTENT_URL)
        }

        if (errors.isNotEmpty() || categoryId == null || parsedPrice == null) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveErrorMessage = null) }
            val draft = AdminResourceDraft(
                id = current.resourceId,
                categoryId = categoryId,
                contentType = current.selectedContentType,
                titleEn = current.titleEn,
                titleKn = current.titleKn,
                descriptionEn = current.descriptionEn,
                descriptionKn = current.descriptionKn,
                thumbnailUrl = cleanThumb.ifEmpty { null },
                contentUrl = cleanContent.ifEmpty { null },
                priceInr = parsedPrice,
                isPublished = current.isPublished,
            )
            adminResourceRepository.saveResource(draft).fold(
                onSuccess = {
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(AdminEditorEvent.Saved(isEdit = current.isEditMode))
                },
                onFailure = { failure ->
                    val message = failure.localizedMessage ?: "Could not save resource."
                    _uiState.update { it.copy(isSaving = false, saveErrorMessage = message) }
                    when (failure) {
                        BackendFailure.Offline -> _events.emit(AdminEditorEvent.Offline)
                        BackendFailure.AuthRequired,
                        is BackendFailure.Unauthorized,
                        -> _events.emit(AdminEditorEvent.Unauthorized)
                        else -> _events.emit(AdminEditorEvent.Error(message))
                    }
                },
            )
        }
    }

    class Factory(
        private val resourceId: String?,
        private val authRepository: AuthRepository,
        private val profileRepository: ProfileRepository,
        private val adminResourceRepository: AdminResourceRepository,
        private val categoryRepository: CategoryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AdminResourceEditorViewModel(
                resourceId = resourceId,
                authRepository = authRepository,
                profileRepository = profileRepository,
                adminResourceRepository = adminResourceRepository,
                categoryRepository = categoryRepository,
            ) as T
    }
}
