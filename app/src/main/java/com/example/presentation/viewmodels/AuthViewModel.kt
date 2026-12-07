package com.example.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.BackendFailure
import com.example.domain.repositories.AuthRepository
import com.example.domain.repositories.BookmarkRepository
import com.example.domain.repositories.ProfileRepository
import kotlinx.coroutines.delay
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

enum class SubmitVisualState {
    IDLE,
    LOADING,
    SUCCESS,
    ERROR,
}

data class PasswordStrengthResult(
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasDigit: Boolean,
    val hasSymbol: Boolean,
) {
    val score: Int
        get() = listOf(hasMinLength, hasUppercase, hasDigit, hasSymbol).count { it }
}

data class AuthUiState(
    val isSupabaseConfigured: Boolean = false,
    val redirectToAdmin: Boolean = false,
    val isBusy: Boolean = false,
    val submitState: SubmitVisualState = SubmitVisualState.IDLE,
    val validationShakeKey: Int = 0,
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
    private val successHoldMs: Long = DEFAULT_SUCCESS_HOLD_MS,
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
        _uiState.update {
            it.copy(
                formError = null,
                submitState = if (it.submitState == SubmitVisualState.ERROR) SubmitVisualState.IDLE else it.submitState,
            )
        }
    }

    fun signIn(email: String, password: String) {
        if (_uiState.value.isBusy || _uiState.value.submitState == SubmitVisualState.SUCCESS) return
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            triggerValidationError(AuthScreenError.InvalidEmail)
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            triggerValidationError(AuthScreenError.ShortPassword)
            return
        }

        val rememberSession = _uiState.value.rememberSession
        val redirectToAdmin = _uiState.value.redirectToAdmin
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    submitState = SubmitVisualState.LOADING,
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
                    runCatching { bookmarkRepository.syncBookmarks() }
                    val isAdmin = profile?.isAdmin == true
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            submitState = SubmitVisualState.SUCCESS,
                        )
                    }
                    if (successHoldMs > 0L) {
                        delay(successHoldMs)
                    }
                    _events.emit(AuthEvent.SignedIn(isAdmin = isAdmin, redirectToAdmin = redirectToAdmin))
                },
                onFailure = { failure ->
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
        if (_uiState.value.isBusy || _uiState.value.submitState == SubmitVisualState.SUCCESS) return
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        if (cleanName.isEmpty()) {
            triggerValidationError(AuthScreenError.EmptyFullName)
            return
        }
        if (!isValidEmail(cleanEmail)) {
            triggerValidationError(AuthScreenError.InvalidEmail)
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            triggerValidationError(AuthScreenError.ShortPassword)
            return
        }
        if (password != confirmPassword) {
            triggerValidationError(AuthScreenError.PasswordsDoNotMatch)
            return
        }

        val redirectToAdmin = _uiState.value.redirectToAdmin
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    submitState = SubmitVisualState.LOADING,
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
                                submitState = SubmitVisualState.SUCCESS,
                                confirmationNoticeEmail = result.email,
                            )
                        }
                        _events.emit(AuthEvent.CheckConfirmationEmail(result.email))
                    } else {
                        val profile = profileRepository.refreshProfile().getOrNull()
                        runCatching { bookmarkRepository.syncBookmarks() }
                        val isAdmin = profile?.isAdmin == true
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                submitState = SubmitVisualState.SUCCESS,
                            )
                        }
                        if (successHoldMs > 0L) {
                            delay(successHoldMs)
                        }
                        _events.emit(AuthEvent.SignedIn(isAdmin = isAdmin, redirectToAdmin = redirectToAdmin))
                    }
                },
                onFailure = { failure ->
                    handleFailure(failure)
                },
            )
        }
    }

    fun sendPasswordReset(email: String) {
        if (_uiState.value.isBusy) return
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            triggerValidationError(AuthScreenError.InvalidEmail)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    submitState = SubmitVisualState.LOADING,
                    formError = null,
                    passwordResetSentEmail = null,
                )
            }
            authRepository.sendPasswordReset(cleanEmail).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            submitState = SubmitVisualState.SUCCESS,
                            passwordResetSentEmail = cleanEmail,
                        )
                    }
                    _events.emit(AuthEvent.PasswordResetSent(cleanEmail))
                },
                onFailure = { failure ->
                    handleFailure(failure)
                },
            )
        }
    }

    private fun triggerValidationError(error: AuthScreenError) {
        _uiState.update {
            it.copy(
                formError = error,
                submitState = SubmitVisualState.ERROR,
                validationShakeKey = it.validationShakeKey + 1,
            )
        }
    }

    private suspend fun handleFailure(error: Throwable) {
        when (error) {
            BackendFailure.Offline -> {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        submitState = SubmitVisualState.ERROR,
                        validationShakeKey = it.validationShakeKey + 1,
                        formError = AuthScreenError.Offline,
                    )
                }
                _events.emit(AuthEvent.Offline)
            }
            BackendFailure.NotConfigured -> {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        submitState = SubmitVisualState.ERROR,
                        validationShakeKey = it.validationShakeKey + 1,
                        formError = AuthScreenError.NotConfigured,
                    )
                }
                _events.emit(AuthEvent.NotConfigured)
            }
            else -> {
                val message = error.localizedMessage ?: "Authentication failed. Please try again."
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        submitState = SubmitVisualState.ERROR,
                        validationShakeKey = it.validationShakeKey + 1,
                        formError = AuthScreenError.Remote(message),
                    )
                }
                _events.emit(AuthEvent.Error(message))
            }
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val DEFAULT_SUCCESS_HOLD_MS = 650L
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

        fun evaluatePasswordStrength(password: String): PasswordStrengthResult = PasswordStrengthResult(
            hasMinLength = password.length >= 8,
            hasUppercase = password.any { it.isUpperCase() },
            hasDigit = password.any { it.isDigit() },
            hasSymbol = password.any { !it.isLetterOrDigit() },
        )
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
