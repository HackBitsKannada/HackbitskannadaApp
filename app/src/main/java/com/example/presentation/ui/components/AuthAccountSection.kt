package com.example.presentation.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.models.UserProfile
import com.example.presentation.viewmodels.AuthFormError

@Composable
fun AuthAccountCard(
    isSupabaseConfigured: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    formError: AuthFormError?,
    confirmationNoticeEmail: String?,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (email: String, password: String, fullName: String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val resolvedErrorMessage = when (formError) {
        AuthFormError.InvalidEmail -> stringResource(R.string.auth_err_invalid_email)
        AuthFormError.ShortPassword -> stringResource(R.string.auth_err_password_short)
        AuthFormError.EmptyFullName -> stringResource(R.string.auth_err_fullname_empty)
        AuthFormError.HandleContainsSpaces -> stringResource(R.string.auth_err_handle_spaces)
        AuthFormError.Offline -> stringResource(R.string.msg_offline_action)
        AuthFormError.NotConfigured -> stringResource(R.string.msg_supabase_not_configured)
        is AuthFormError.Remote -> formError.message
        null -> errorMessage
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_account_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.auth_guest_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = if (isRegisterMode) {
                    stringResource(R.string.auth_card_title_signup)
                } else {
                    stringResource(R.string.auth_card_title_signin)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.auth_card_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isSupabaseConfigured) {
                InlineStatusBanner(
                    message = stringResource(R.string.state_not_configured_subtitle),
                )
            }

            if (!confirmationNoticeEmail.isNullOrBlank()) {
                InlineStatusBanner(
                    message = stringResource(R.string.auth_msg_check_email, confirmationNoticeEmail),
                )
            }

            if (isRegisterMode) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        onClearError()
                    },
                    label = { Text(stringResource(R.string.auth_field_full_name)) },
                    leadingIcon = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                    isError = formError == AuthFormError.EmptyFullName,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_fullname_input"),
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    onClearError()
                },
                label = { Text(stringResource(R.string.auth_field_email)) },
                leadingIcon = { Icon(Icons.Outlined.MailOutline, contentDescription = null) },
                isError = formError == AuthFormError.InvalidEmail,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_email_input"),
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    onClearError()
                },
                label = { Text(stringResource(R.string.auth_field_password)) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                        )
                    }
                },
                isError = formError == AuthFormError.ShortPassword,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_password_input"),
            )

            if (!resolvedErrorMessage.isNullOrBlank()) {
                Text(
                    text = resolvedErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("auth_error_text"),
                )
            }

            Button(
                onClick = {
                    if (isRegisterMode) {
                        onSignUp(email, password, fullName)
                    } else {
                        onSignIn(email, password)
                    }
                },
                enabled = !isBusy && email.isNotBlank() && password.isNotBlank() && (!isRegisterMode || fullName.isNotBlank()),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("auth_submit_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(
                        text = if (isRegisterMode) {
                            stringResource(R.string.auth_action_signup)
                        } else {
                            stringResource(R.string.auth_action_signin)
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(
                    onClick = {
                        isRegisterMode = !isRegisterMode
                        onClearError()
                    },
                    modifier = Modifier.testTag("auth_toggle_mode_button"),
                ) {
                    Text(
                        text = if (isRegisterMode) {
                            stringResource(R.string.auth_switch_to_signin)
                        } else {
                            stringResource(R.string.auth_switch_to_signup)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun EditProfileDialog(
    profile: UserProfile,
    isKannada: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (displayName: String, handle: String, bioEn: String, bioKn: String) -> Unit,
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var handle by remember { mutableStateOf(profile.handle) }
    var bio by remember { mutableStateOf(if (isKannada) profile.bioKn else profile.bioEn) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val errEmptyName = stringResource(R.string.auth_err_fullname_empty)
    val errHandleSpaces = stringResource(R.string.auth_err_handle_spaces)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.auth_edit_profile),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.auth_field_full_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input"),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = {
                        handle = it
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.auth_field_handle)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_handle_input"),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(stringResource(R.string.auth_field_bio)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_bio_input"),
                )
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = displayName.trim()
                    val cleanHandleBody = handle.trim().removePrefix("@").trim()
                    when {
                        cleanName.isEmpty() -> validationError = errEmptyName
                        cleanHandleBody.contains(" ") -> validationError = errHandleSpaces
                        else -> {
                            val nextBioEn = if (isKannada) profile.bioEn else bio
                            val nextBioKn = if (isKannada) bio else profile.bioKn
                            onSave(cleanName, handle, nextBioEn, nextBioKn)
                            onDismiss()
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("edit_profile_save_button"),
            ) {
                Text(stringResource(R.string.auth_save_profile))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
