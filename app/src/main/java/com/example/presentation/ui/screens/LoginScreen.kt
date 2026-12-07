package com.example.presentation.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.AppLanguage
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.HackBitsWordmark
import com.example.presentation.ui.components.InfoDocumentDialog
import com.example.presentation.ui.components.InfoDocumentType
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.auth.AnimatedBrandIllustration
import com.example.presentation.ui.components.auth.AnimatedTechTextField
import com.example.presentation.ui.components.auth.AuthAnimatedBackground
import com.example.presentation.ui.components.auth.CinematicBrandIntro
import com.example.presentation.ui.components.auth.MorphSubmitButton
import com.example.presentation.ui.theme.TechMonoFontFamily
import com.example.presentation.viewmodels.AuthEvent
import com.example.presentation.viewmodels.AuthScreenError
import com.example.presentation.viewmodels.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    isKannada: Boolean,
    showIntro: Boolean,
    onIntroFinished: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    onSignedIn: (isAdmin: Boolean, redirectToAdmin: Boolean) -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateForgotPassword: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var activeLegalDoc by remember { mutableStateOf<InfoDocumentType?>(null) }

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

    val emailError = when (val error = state.formError) {
        AuthScreenError.InvalidEmail -> stringResource(R.string.auth_err_invalid_email)
        else -> null
    }
    val passwordError = when (val error = state.formError) {
        AuthScreenError.ShortPassword -> stringResource(R.string.auth_err_password_short)
        else -> null
    }
    val generalError = when (val error = state.formError) {
        AuthScreenError.Offline -> stringResource(R.string.msg_offline_action)
        AuthScreenError.NotConfigured -> stringResource(R.string.msg_supabase_not_configured)
        is AuthScreenError.Remote -> error.message
        AuthScreenError.EmptyFullName,
        AuthScreenError.PasswordsDoNotMatch,
        AuthScreenError.InvalidEmail,
        AuthScreenError.ShortPassword,
        null,
        -> null
    }

    Box(modifier = modifier.fillMaxSize()) {
        AuthAnimatedBackground(scrollOffsetPx = scrollState.value.toFloat()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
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
                                modifier = Modifier.testTag("login_back_button"),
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
                            .testTag("login_screen_container"),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // TOP: Welcome headline + creator supporting description
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.auth_intro_tagline),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = TechMonoFontFamily,
                                ),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = stringResource(R.string.auth_login_creator_heading),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.auth_login_creator_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.auth_login_supporting_motto),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            )
                        }

                        if (state.redirectToAdmin) {
                            InlineStatusBanner(
                                message = stringResource(R.string.auth_admin_redirect_banner),
                                modifier = Modifier.testTag("login_admin_redirect_banner"),
                            )
                        }

                        if (!state.isSupabaseConfigured) {
                            InlineStatusBanner(
                                message = stringResource(R.string.state_not_configured_subtitle),
                            )
                        }

                        // CENTER: Email + Password inputs, Remember Me, Forgot Password, Morph Sign In CTA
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
                                    inputTestTag = "login_email_input",
                                    errorTestTag = "login_email_error",
                                )

                                AnimatedTechTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        viewModel.clearError()
                                    },
                                    label = stringResource(R.string.auth_field_password),
                                    leadingIcon = Icons.Outlined.Lock,
                                    errorText = passwordError,
                                    isValid = password.length >= AuthViewModel.MIN_PASSWORD_LENGTH,
                                    shakeKey = state.validationShakeKey,
                                    isPassword = true,
                                    passwordVisible = showPassword,
                                    onTogglePasswordVisibility = { showPassword = !showPassword },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { viewModel.signIn(email, password) },
                                    ),
                                    inputTestTag = "login_password_input",
                                    errorTestTag = "login_password_error",
                                    toggleTestTag = "login_toggle_password",
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(enabled = !state.isBusy) {
                                                viewModel.setRememberSession(!state.rememberSession)
                                            }
                                            .padding(end = 8.dp)
                                            .testTag("login_remember_row"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = state.rememberSession,
                                            onCheckedChange = viewModel::setRememberSession,
                                            enabled = !state.isBusy,
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MaterialTheme.colorScheme.secondary,
                                                checkmarkColor = MaterialTheme.colorScheme.onSecondary,
                                            ),
                                            modifier = Modifier.testTag("login_remember_checkbox"),
                                        )
                                        Text(
                                            text = stringResource(R.string.auth_login_remember_session),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }

                                    TextButton(
                                        onClick = onNavigateForgotPassword,
                                        enabled = !state.isBusy,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("login_forgot_password_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.auth_login_forgot_password),
                                            color = MaterialTheme.colorScheme.secondary,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }

                                if (!generalError.isNullOrBlank()) {
                                    Text(
                                        text = generalError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.testTag("login_error_text"),
                                    )
                                }

                                MorphSubmitButton(
                                    visualState = state.submitState,
                                    shakeKey = state.validationShakeKey,
                                    enabled = email.isNotBlank() && password.isNotBlank(),
                                    idleLabel = stringResource(R.string.auth_action_signin),
                                    loadingLabel = stringResource(R.string.auth_btn_signing_in),
                                    successLabel = stringResource(R.string.auth_btn_access_granted),
                                    onClick = { viewModel.signIn(email, password) },
                                    modifier = Modifier.testTag("login_signin_button"),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // BOTTOM: Create Account, Kannada/English Switch, Privacy & Terms Links
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.auth_login_no_account_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onNavigateRegister,
                                enabled = !state.isBusy,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("login_create_account_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_login_create_account),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }

                            // Kannada / English switcher + Privacy & Terms
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Translate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    EditorialFilterChip(
                                        label = stringResource(R.string.auth_switch_lang_en),
                                        selected = !isKannada,
                                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                                        useSecondaryAccent = true,
                                        modifier = Modifier.testTag("login_lang_en"),
                                    )
                                    EditorialFilterChip(
                                        label = stringResource(R.string.auth_switch_lang_kn),
                                        selected = isKannada,
                                        onClick = { onSelectLanguage(AppLanguage.KANNADA) },
                                        useSecondaryAccent = true,
                                        modifier = Modifier.testTag("login_lang_kn"),
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { activeLegalDoc = InfoDocumentType.PRIVACY },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("login_privacy_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.auth_legal_privacy),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = { activeLegalDoc = InfoDocumentType.TERMS },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("login_terms_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.auth_legal_terms),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        CinematicBrandIntro(
            visible = showIntro,
            onFinished = onIntroFinished,
        )
    }

    activeLegalDoc?.let { doc ->
        InfoDocumentDialog(
            documentType = doc,
            onDismiss = { activeLegalDoc = null },
        )
    }
}
