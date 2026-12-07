package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.models.UserPreferences
import com.example.domain.models.UserProfile
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.AuthSessionState
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.LibraryRepository
import com.example.domain.repositories.ProfileRepository
import com.example.domain.repositories.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthFormError {
    data object InvalidEmail : AuthFormError
    data object ShortPassword : AuthFormError
    data object EmptyFullName : AuthFormError
    data object HandleContainsSpaces : AuthFormError
    data object Offline : AuthFormError
    data object NotConfigured : AuthFormError
    data class Remote(val message: String) : AuthFormError
}

data class ProfileUiState(
    val isSupabaseConfigured: Boolean = false,
    val session: AuthSessionState = AuthSessionState(isAuthenticated = false),
    val profile: UserProfile? = null,
    val profileError: BackendFailure? = null,
    val isProfileLoading: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val savedCount: Int = 0,
    val downloadsCount: Int = 0,
    val bookmarksCount: Int = 0,
    val historyCount: Int = 0,
    val purchasesCount: Int = 0,
    val isAuthBusy: Boolean = false,
    val authErrorMessage: String? = null,
    val authFormError: AuthFormError? = null,
)

sealed interface ProfileEvent {
    data object SignedIn : ProfileEvent
    data object SignedOut : ProfileEvent
    data class CheckConfirmationEmail(val email: String) : ProfileEvent
    data object ProfileSaved : ProfileEvent
    data object Offline : ProfileEvent
    data object NotConfigured : ProfileEvent
    data class Error(val message: String) : ProfileEvent
}

class ProfileViewModel(
    private val isSupabaseConfigured: Boolean,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val libraryRepository: LibraryRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val isAuthBusy = MutableStateFlow(false)
    private val isProfileLoading = MutableStateFlow(false)
    private val authErrorMessage = MutableStateFlow<String?>(null)
    private val authFormError = MutableStateFlow<AuthFormError?>(null)
    private val _events = MutableSharedFlow<ProfileEvent>()
    val events: SharedFlow<ProfileEvent> = _events

    private val formErrorState = combine(
        isAuthBusy,
        isProfileLoading,
        authErrorMessage,
        authFormError,
    ) { busy, profileBusy, msg, formErr ->
        FormStateSlice(busy, profileBusy, msg, formErr)
    }

    private val authAndProfile = combine(
        authRepository.observeSession(),
        profileRepository.observeProfile(),
        profileRepository.observeProfileError(),
        formErrorState,
    ) { session, profile, profileError, form ->
        AuthAndProfileSlice(session, profile, profileError, form.busy, form.profileBusy, form.msg, form.formError)
    }

    private data class FormStateSlice(
        val busy: Boolean,
        val profileBusy: Boolean,
        val msg: String?,
        val formError: AuthFormError?,
    )

    private data class AuthAndProfileSlice(
        val session: AuthSessionState,
        val profile: UserProfile?,
        val profileError: BackendFailure?,
        val busy: Boolean,
        val profileBusy: Boolean,
        val authError: String?,
        val formError: AuthFormError?,
    )

    val uiState: StateFlow<ProfileUiState> = combine(
        authAndProfile,
        userPreferencesRepository.observePreferences(),
        libraryRepository.observeLibraryState(),
        bookmarkRepository.observeBookmarkedIds(),
    ) { authSlice, prefs, library, bookmarks ->
        ProfileUiState(
            isSupabaseConfigured = isSupabaseConfigured,
            session = authSlice.session,
            profile = authSlice.profile,
            profileError = authSlice.profileError,
            isProfileLoading = authSlice.profileBusy,
            preferences = prefs,
            savedCount = library.savedIds.size,
            downloadsCount = library.downloadedIds.size,
            bookmarksCount = bookmarks.size,
            historyCount = library.history.size,
            purchasesCount = library.purchasedIds.size,
            isAuthBusy = authSlice.busy,
            authErrorMessage = authSlice.authError,
            authFormError = authSlice.formError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(isSupabaseConfigured = isSupabaseConfigured),
    )

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            clearAuthError()
            val cleanEmail = email.trim()
            if (!EMAIL_REGEX.matches(cleanEmail)) {
                setValidationError(AuthFormError.InvalidEmail, "Please enter a valid email address.")
                return@launch
            }
            if (password.length < MIN_PASSWORD_LENGTH) {
                setValidationError(AuthFormError.ShortPassword, "Password must be at least 6 characters.")
                return@launch
            }
            isAuthBusy.value = true
            authRepository.signInWithEmail(cleanEmail, password).fold(
                onSuccess = {
                    isProfileLoading.value = true
                    profileRepository.refreshProfile()
                    bookmarkRepository.syncBookmarks()
                    isProfileLoading.value = false
                    _events.emit(ProfileEvent.SignedIn)
                },
                onFailure = { error ->
                    emitFailure(error)
                },
            )
            isAuthBusy.value = false
        }
    }

    fun signUp(email: String, password: String, fullName: String) {
        viewModelScope.launch {
            clearAuthError()
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()
            if (cleanName.isEmpty()) {
                setValidationError(AuthFormError.EmptyFullName, "Please enter your full name.")
                return@launch
            }
            if (!EMAIL_REGEX.matches(cleanEmail)) {
                setValidationError(AuthFormError.InvalidEmail, "Please enter a valid email address.")
                return@launch
            }
            if (password.length < MIN_PASSWORD_LENGTH) {
                setValidationError(AuthFormError.ShortPassword, "Password must be at least 6 characters.")
                return@launch
            }
            isAuthBusy.value = true
            authRepository.signUpWithEmail(cleanEmail, password, cleanName).fold(
                onSuccess = { result ->
                    if (result.emailConfirmationRequired) {
                        _events.emit(ProfileEvent.CheckConfirmationEmail(result.email))
                    } else {
                        isProfileLoading.value = true
                        profileRepository.refreshProfile()
                        bookmarkRepository.syncBookmarks()
                        isProfileLoading.value = false
                        _events.emit(ProfileEvent.SignedIn)
                    }
                },
                onFailure = { error ->
                    emitFailure(error)
                },
            )
            isAuthBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearAuthError()
            authRepository.signOut()
            isAuthBusy.value = false
            _events.emit(ProfileEvent.SignedOut)
        }
    }

    fun refreshProfile() {
        viewModelScope.launch {
            isProfileLoading.value = true
            profileRepository.refreshProfile()
            bookmarkRepository.syncBookmarks()
            isProfileLoading.value = false
        }
    }

    fun updateProfile(displayName: String, handle: String, bioEn: String, bioKn: String) {
        viewModelScope.launch {
            clearAuthError()
            val cleanName = displayName.trim()
            val rawHandle = handle.trim().removePrefix("@").trim()
            if (cleanName.isEmpty()) {
                setValidationError(AuthFormError.EmptyFullName, "Display name cannot be empty.")
                return@launch
            }
            if (rawHandle.contains(" ")) {
                setValidationError(AuthFormError.HandleContainsSpaces, "Handle cannot contain spaces.")
                return@launch
            }
            isAuthBusy.value = true
            profileRepository.updateProfile(cleanName, handle, bioEn, bioKn).fold(
                onSuccess = {
                    _events.emit(ProfileEvent.ProfileSaved)
                },
                onFailure = { error ->
                    emitFailure(error)
                },
            )
            isAuthBusy.value = false
        }
    }

    fun clearAuthError() {
        authErrorMessage.value = null
        authFormError.value = null
    }

    private fun setValidationError(formErr: AuthFormError, fallbackMessage: String) {
        authFormError.value = formErr
        authErrorMessage.value = fallbackMessage
    }

    private suspend fun emitFailure(error: Throwable) {
        val failure = error as? BackendFailure
        when (failure) {
            BackendFailure.Offline -> {
                authFormError.value = AuthFormError.Offline
                authErrorMessage.value = "You are offline. Reconnect and try again."
                _events.emit(ProfileEvent.Offline)
            }
            BackendFailure.NotConfigured -> {
                authFormError.value = AuthFormError.NotConfigured
                authErrorMessage.value = "Configure PROJECT_URL and PUBLISHABLE_KEY in SupabaseConfig.kt first."
                _events.emit(ProfileEvent.NotConfigured)
            }
            else -> {
                val msg = error.localizedMessage ?: "Authentication request failed"
                authFormError.value = AuthFormError.Remote(msg)
                authErrorMessage.value = msg
                _events.emit(ProfileEvent.Error(msg))
            }
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    class Factory(
        private val isSupabaseConfigured: Boolean,
        private val authRepository: AuthRepository,
        private val profileRepository: ProfileRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val libraryRepository: LibraryRepository,
        private val bookmarkRepository: BookmarkRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProfileViewModel(
                isSupabaseConfigured = isSupabaseConfigured,
                authRepository = authRepository,
                profileRepository = profileRepository,
                userPreferencesRepository = userPreferencesRepository,
                libraryRepository = libraryRepository,
                bookmarkRepository = bookmarkRepository,
            ) as T
    }
}
