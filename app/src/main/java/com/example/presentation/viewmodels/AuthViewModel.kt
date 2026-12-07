package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthScreenError {
    data object EmptyFullName : AuthScreenError
    data object InvalidEmail : AuthScreenError
    data object ShortPassword : AuthScreenError
    data object PasswordsDoNotMatch : AuthScreenError
    data object Offline : AuthScreenError
    data object NotConfigured : AuthScreenError
    data class Remote(val message: String) : AuthScreenError
}

data class AuthUiState(
    val isSupabaseConfigured: Boolean = false,
    val redirectToAdmin: Boolean = false,
    val isBusy: Boolean = false,
    val rememberSession: Boolean = true,
    val formError: AuthScreenError? = null,
    val confirmationNoticeEmail: String? = null,
    val passwordResetSentEmail: String? = null,
)

sealed interface AuthEvent {
    data class SignedIn(
        val isAdmin: Boolean,
        val redirectToAdmin: Boolean,
    ) : AuthEvent

    data class CheckConfirmationEmail(val email: String) : AuthEvent
    data class PasswordResetSent(val email: String) : AuthEvent
    data object Offline : AuthEvent
    data object NotConfigured : AuthEvent
    data class Error(val message: String) : AuthEvent
}

class AuthViewModel(
    isSupabaseConfigured: Boolean,
    redirectToAdmin: Boolean,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            isSupabaseConfigured = isSupabaseConfigured,
            redirectToAdmin = redirectToAdmin,
        ),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>()
    val events: SharedFlow<AuthEvent> = _events

    fun setRememberSession(remember: Boolean) {
        _uiState.update { it.copy(rememberSession = remember, formError = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(formError = null) }
    }

    fun signIn(email: String, password: String) {
        if (_uiState.value.isBusy) return
        val cleanEmail = email.trim()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            _uiState.update { it.copy(formError = AuthScreenError.InvalidEmail) }
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            _uiState.update { it.copy(formError = AuthScreenError.ShortPassword) }
            return
        }

        val rememberSession = _uiState.value.rememberSession
        val redirectToAdmin = _uiState.value.redirectToAdmin
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    formError = null,
                    confirmationNoticeEmail = null,
                )
            }
            authRepository.signInWithEmail(
                email = cleanEmail,
                password = password,
                rememberSession = rememberSession,
            ).fold(
                onSuccess = {
                    val profile = profileRepository.refreshProfile().getOrNull()
                    bookmarkRepository.syncBookmarks()
                    val isAdmin = profile?.isAdmin == true
                    _uiState.update { it.copy(isBusy = false) }
                    _events.emit(AuthEvent.SignedIn(isAdmin = isAdmin, redirectToAdmin = redirectToAdmin))
                },
                onFailure = { failure ->
                    _uiState.update { it.copy(isBusy = false) }
                    handleFailure(failure)
                },
            )
        }
    }

    fun signUp(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
    ) {
        if (_uiState.value.isBusy) return
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(formError = AuthScreenError.EmptyFullName) }
            return
        }
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            _uiState.update { it.copy(formError = AuthScreenError.InvalidEmail) }
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            _uiState.update { it.copy(formError = AuthScreenError.ShortPassword) }
            return
        }
        if (password != confirmPassword) {
            _uiState.update { it.copy(formError = AuthScreenError.PasswordsDoNotMatch) }
            return
        }

        val redirectToAdmin = _uiState.value.redirectToAdmin
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    formError = null,
                    confirmationNoticeEmail = null,
                )
            }
            authRepository.signUpWithEmail(
                email = cleanEmail,
                password = password,
                fullName = cleanName,
            ).fold(
                onSuccess = { result ->
                    if (result.emailConfirmationRequired) {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                confirmationNoticeEmail = result.email,
                            )
                        }
                        _events.emit(AuthEvent.CheckConfirmationEmail(result.email))
                    } else {
                        val profile = profileRepository.refreshProfile().getOrNull()
                        bookmarkRepository.syncBookmarks()
                        val isAdmin = profile?.isAdmin == true
                        _uiState.update { it.copy(isBusy = false) }
                        _events.emit(AuthEvent.SignedIn(isAdmin = isAdmin, redirectToAdmin = redirectToAdmin))
                    }
                },
                onFailure = { failure ->
                    _uiState.update { it.copy(isBusy = false) }
                    handleFailure(failure)
                },
            )
        }
    }

    fun sendPasswordReset(email: String) {
        if (_uiState.value.isBusy) return
        val cleanEmail = email.trim()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            _uiState.update { it.copy(formError = AuthScreenError.InvalidEmail) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    formError = null,
                    passwordResetSentEmail = null,
                )
            }
            authRepository.sendPasswordReset(cleanEmail).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            passwordResetSentEmail = cleanEmail,
                        )
                    }
                    _events.emit(AuthEvent.PasswordResetSent(cleanEmail))
                },
                onFailure = { failure ->
                    _uiState.update { it.copy(isBusy = false) }
                    handleFailure(failure)
                },
            )
        }
    }

    private suspend fun handleFailure(error: Throwable) {
        when (error) {
            BackendFailure.Offline -> {
                _uiState.update { it.copy(formError = AuthScreenError.Offline) }
                _events.emit(AuthEvent.Offline)
            }
            BackendFailure.NotConfigured -> {
                _uiState.update { it.copy(formError = AuthScreenError.NotConfigured) }
                _events.emit(AuthEvent.NotConfigured)
            }
            else -> {
                val message = error.localizedMessage ?: "Authentication failed. Please try again."
                _uiState.update { it.copy(formError = AuthScreenError.Remote(message)) }
                _events.emit(AuthEvent.Error(message))
            }
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    class Factory(
        private val isSupabaseConfigured: Boolean,
        private val redirectToAdmin: Boolean,
        private val authRepository: AuthRepository,
        private val profileRepository: ProfileRepository,
        private val bookmarkRepository: BookmarkRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AuthViewModel(
                isSupabaseConfigured = isSupabaseConfigured,
                redirectToAdmin = redirectToAdmin,
                authRepository = authRepository,
                profileRepository = profileRepository,
                bookmarkRepository = bookmarkRepository,
            ) as T
    }
}
