package com.example.presentation.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.presentation.ui.components.HackBitsWordmark
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.auth.AnimatedBrandIllustration
import com.example.presentation.ui.components.auth.AnimatedTechTextField
import com.example.presentation.ui.components.auth.AuthAnimatedBackground
import com.example.presentation.ui.components.auth.MorphSubmitButton
import com.example.presentation.ui.components.auth.PasswordStrengthMeter
import com.example.presentation.viewmodels.AuthEvent
import com.example.presentation.viewmodels.AuthScreenError
import com.example.presentation.viewmodels.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onSignedIn: (isAdmin: Boolean, redirectToAdmin: Boolean) -> Unit,
    onNavigateLogin: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgNotConfigured = stringResource(R.string.msg_supabase_not_configured)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthEvent.SignedIn -> onSignedIn(event.isAdmin, event.redirectToAdmin)
                AuthEvent.Offline -> onShowMessage(msgOffline)
                AuthEvent.NotConfigured -> onShowMessage(msgNotConfigured)
                is AuthEvent.Error -> onShowMessage(event.message)
                is AuthEvent.CheckConfirmationEmail,
                is AuthEvent.PasswordResetSent,
                -> Unit
            }
        }
    }

    val nameError = if (state.formError == AuthScreenError.EmptyFullName) {
        stringResource(R.string.auth_err_fullname_empty)
    } else null

    val emailError = if (state.formError == AuthScreenError.InvalidEmail) {
        stringResource(R.string.auth_err_invalid_email)
    } else null

    val passwordError = if (state.formError == AuthScreenError.ShortPassword) {
        stringResource(R.string.auth_err_password_short)
    } else null

    val confirmError = if (state.formError == AuthScreenError.PasswordsDoNotMatch) {
        stringResource(R.string.auth_err_passwords_mismatch)
    } else null

    val generalError = when (val error = state.formError) {
        AuthScreenError.Offline -> stringResource(R.string.msg_offline_action)
        AuthScreenError.NotConfigured -> stringResource(R.string.msg_supabase_not_configured)
        is AuthScreenError.Remote -> error.message
        AuthScreenError.EmptyFullName,
        AuthScreenError.InvalidEmail,
        AuthScreenError.ShortPassword,
        AuthScreenError.PasswordsDoNotMatch,
        null,
        -> null
    }

    AuthAnimatedBackground(scrollOffsetPx = scrollState.value.toFloat()) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("register_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    },
                    title = { HackBitsWordmark() },
                    actions = {
                        AnimatedBrandIllustration(
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .testTag("register_screen_container"),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.auth_register_heading),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.auth_register_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (!state.isSupabaseConfigured) {
                        InlineStatusBanner(
                            message = stringResource(R.string.state_not_configured_subtitle),
                        )
                    }

                    val confirmationEmail = state.confirmationNoticeEmail
                    if (!confirmationEmail.isNullOrBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            InlineStatusBanner(
                                message = stringResource(R.string.auth_msg_check_email, confirmationEmail),
                                modifier = Modifier.testTag("register_confirmation_banner"),
                            )
                            OutlinedButton(
                                onClick = onNavigateLogin,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("register_confirmation_login_button"),
                            ) {
                                Text(stringResource(R.string.auth_back_to_signin))
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AnimatedTechTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    viewModel.clearError()
                                },
                                label = stringResource(R.string.auth_field_full_name),
                                leadingIcon = Icons.Outlined.PersonOutline,
                                errorText = nameError,
                                isValid = fullName.trim().length >= 2,
                                shakeKey = state.validationShakeKey,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                inputTestTag = "register_fullname_input",
                                errorTestTag = "register_fullname_error",
                            )

                            AnimatedTechTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    viewModel.clearError()
                                },
                                label = stringResource(R.string.auth_field_email),
                                leadingIcon = Icons.Outlined.MailOutline,
                                errorText = emailError,
                                isValid = AuthViewModel.isValidEmail(email),
                                shakeKey = state.validationShakeKey,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                ),
                                inputTestTag = "register_email_input",
                                errorTestTag = "register_email_error",
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimatedTechTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        viewModel.clearError()
                                    },
                                    label = stringResource(R.string.auth_field_password),
                                    leadingIcon = Icons.Outlined.Lock,
                                    errorText = passwordError,
                                    isValid = AuthViewModel.evaluatePasswordStrength(password).score >= 3,
                                    shakeKey = state.validationShakeKey,
                                    isPassword = true,
                                    passwordVisible = showPassword,
                                    onTogglePasswordVisibility = { showPassword = !showPassword },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Next,
                                    ),
                                    inputTestTag = "register_password_input",
                                    errorTestTag = "register_password_error",
                                    toggleTestTag = "register_toggle_password",
                                )

                                AnimatedVisibility(
                                    visible = password.isNotEmpty(),
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    PasswordStrengthMeter(password = password)
                                }
                            }

                            AnimatedTechTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    viewModel.clearError()
                                },
                                label = stringResource(R.string.auth_field_confirm_password),
                                leadingIcon = Icons.Outlined.Lock,
                                errorText = confirmError,
                                isValid = confirmPassword.isNotEmpty() && confirmPassword == password,
                                shakeKey = state.validationShakeKey,
                                isPassword = true,
                                passwordVisible = showConfirmPassword,
                                onTogglePasswordVisibility = { showConfirmPassword = !showConfirmPassword },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { viewModel.signUp(fullName, email, password, confirmPassword) },
                                ),
                                inputTestTag = "register_confirm_password_input",
                                errorTestTag = "register_confirm_password_error",
                                toggleTestTag = "register_toggle_confirm_password",
                            )

                            if (!generalError.isNullOrBlank()) {
                                Text(
                                    text = generalError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("register_error_text"),
                                )
                            }

                            MorphSubmitButton(
                                visualState = state.submitState,
                                shakeKey = state.validationShakeKey,
                                enabled = fullName.isNotBlank() &&
                                    email.isNotBlank() &&
                                    password.isNotBlank() &&
                                    confirmPassword.isNotBlank(),
                                idleLabel = stringResource(R.string.auth_login_create_account),
                                loadingLabel = stringResource(R.string.auth_btn_creating_account),
                                successLabel = stringResource(R.string.auth_btn_account_created),
                                onClick = { viewModel.signUp(fullName, email, password, confirmPassword) },
                                modifier = Modifier.testTag("register_submit_button"),
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(
                            onClick = onNavigateLogin,
                            enabled = !state.isBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("register_signin_link_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.auth_switch_to_signin),
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
