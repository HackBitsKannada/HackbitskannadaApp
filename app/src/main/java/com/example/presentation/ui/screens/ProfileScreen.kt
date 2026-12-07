package com.example.presentation.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.AppLanguage
import com.example.domain.models.ThemePreference
import com.example.domain.models.UserProfile
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.presentation.ui.components.EditProfileDialog
import com.example.presentation.ui.components.InfoDocumentDialog
import com.example.presentation.ui.components.InfoDocumentType
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.viewmodels.ProfileEvent
import com.example.presentation.viewmodels.ProfileViewModel

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    isKannada: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLogin: () -> Unit = {},
    onOpenRegister: () -> Unit = {},
    onOpenForgotPassword: () -> Unit = {},
    onOpenAdminDashboard: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val noBrowserMessage = stringResource(R.string.msg_no_browser)
    val msgSignedIn = stringResource(R.string.auth_msg_signed_in)
    val msgSignedOut = stringResource(R.string.auth_msg_signed_out)
    val msgProfileSaved = stringResource(R.string.auth_profile_updated)
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgNotConfigured = stringResource(R.string.msg_supabase_not_configured)

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var confirmationEmail by remember { mutableStateOf<String?>(null) }
    var activeDocument by remember { mutableStateOf<InfoDocumentType?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.SignedIn -> {
                    confirmationEmail = null
                    onShowMessage(msgSignedIn)
                }
                ProfileEvent.SignedOut -> {
                    confirmationEmail = null
                    onShowMessage(msgSignedOut)
                }
                is ProfileEvent.CheckConfirmationEmail -> {
                    confirmationEmail = event.email
                }
                ProfileEvent.ProfileSaved -> onShowMessage(msgProfileSaved)
                ProfileEvent.Offline -> onShowMessage(msgOffline)
                ProfileEvent.NotConfigured -> onShowMessage(msgNotConfigured)
                is ProfileEvent.Error -> onShowMessage(event.message)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("profile_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Account / User Card
            item {
                if (!state.session.isAuthenticated) {
                    GuestAccountCard(
                        isSupabaseConfigured = state.isSupabaseConfigured,
                        onSignInClick = onOpenLogin,
                        onCreateAccountClick = onOpenRegister,
                        onForgotPasswordClick = onOpenForgotPassword,
                    )
                } else {
                    val activeProfile = state.profile
                    val fallbackName = state.session.email?.substringBefore("@").orEmpty().ifBlank {
                        stringResource(R.string.auth_guest_name)
                    }
                    val displayName = activeProfile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
                    val emailText = activeProfile?.email?.takeIf { it.isNotBlank() } ?: state.session.email.orEmpty()
                    val handleText = activeProfile?.handle?.trim().orEmpty()
                    val roleLabel = activeProfile?.let {
                        if (isKannada) it.roleLabelKn else it.roleLabelEn
                    }?.trim().orEmpty()
                    val bioText = activeProfile?.let {
                        if (isKannada) it.bioKn.ifBlank { it.bioEn } else it.bioEn.ifBlank { it.bioKn }
                    }?.trim().orEmpty()
                    val sublineText = listOfNotNull(
                        handleText.takeIf { it.isNotBlank() },
                        emailText.takeIf { it.isNotBlank() },
                    ).joinToString(" • ")

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("authenticated_profile_card"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (state.isProfileLoading) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = displayName
                                            .split(" ")
                                            .take(2)
                                            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                            .joinToString("")
                                            .ifBlank { "HB" },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (activeProfile?.isAdmin == true) {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.testTag("profile_admin_badge"),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.admin_badge_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (roleLabel.isNotBlank()) {
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (sublineText.isNotBlank()) {
                                        Text(
                                            text = sublineText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showEditProfileDialog = true },
                                    modifier = Modifier.testTag("profile_edit_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.auth_edit_profile),
                                    )
                                }
                                IconButton(
                                    onClick = viewModel::refreshProfile,
                                    modifier = Modifier.testTag("profile_refresh_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = stringResource(R.string.action_retry),
                                    )
                                }
                            }

                            if (state.profileError != null) {
                                InlineStatusBanner(
                                    message = state.profileError?.localizedMessage
                                        ?: stringResource(R.string.state_error_subtitle),
                                    actionLabel = stringResource(R.string.action_retry),
                                    onAction = viewModel::refreshProfile,
                                )
                            }

                            if (bioText.isNotBlank()) {
                                Text(
                                    text = bioText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                ProfileStatColumn(
                                    value = state.bookmarksCount.toString(),
                                    label = stringResource(R.string.profile_stats_bookmarks),
                                )
                                ProfileStatColumn(
                                    value = state.savedCount.toString(),
                                    label = stringResource(R.string.profile_stats_saved),
                                )
                                ProfileStatColumn(
                                    value = state.historyCount.toString(),
                                    label = stringResource(R.string.profile_stats_history),
                                )
                            }

                            OutlinedButton(
                                onClick = viewModel::signOut,
                                enabled = !state.isAuthBusy,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_signout_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.auth_action_signout),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (!state.session.isAuthenticated || state.profile?.isAdmin == true) {
                item {
                    ProfileSectionGroup(title = stringResource(R.string.admin_profile_section)) {
                        ProfileMenuRow(
                            icon = Icons.Outlined.AdminPanelSettings,
                            title = if (state.session.isAuthenticated) {
                                stringResource(R.string.admin_dashboard_title)
                            } else {
                                stringResource(R.string.auth_profile_admin_signin_title)
                            },
                            subtitle = if (state.session.isAuthenticated) {
                                stringResource(R.string.admin_profile_row_subtitle)
                            } else {
                                stringResource(R.string.auth_profile_admin_signin_subtitle)
                            },
                            onClick = onOpenAdminDashboard,
                            testTag = "profile_admin_dashboard_row",
                        )
                    }
                }
            }

            // Preferences
            item {
                ProfileSectionGroup(title = stringResource(R.string.profile_section_preferences)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.Translate,
                        title = stringResource(R.string.profile_language),
                        subtitle = if (state.preferences.language == AppLanguage.KANNADA) {
                            stringResource(R.string.lang_kannada)
                        } else {
                            stringResource(R.string.lang_english)
                        },
                        onClick = { showLanguageDialog = true },
                        testTag = "profile_language_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.profile_theme),
                        subtitle = when (state.preferences.theme) {
                            ThemePreference.SYSTEM -> stringResource(R.string.theme_system)
                            ThemePreference.LIGHT -> stringResource(R.string.theme_light)
                            ThemePreference.DARK -> stringResource(R.string.theme_dark)
                        },
                        onClick = { showThemeDialog = true },
                        testTag = "profile_theme_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.Settings,
                        title = stringResource(R.string.profile_all_settings),
                        subtitle = null,
                        onClick = onOpenSettings,
                        testTag = "profile_settings_row",
                    )
                }
            }

            // Account / Library & Alerts
            item {
                ProfileSectionGroup(title = stringResource(R.string.profile_section_account)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.Bookmarks,
                        title = stringResource(R.string.profile_my_bookmarks),
                        subtitle = stringResource(R.string.items_count, state.bookmarksCount),
                        onClick = onOpenBookmarks,
                        testTag = "profile_bookmarks_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.Notifications,
                        title = stringResource(R.string.profile_notifications),
                        subtitle = null,
                        onClick = onOpenNotifications,
                        testTag = "profile_notifications_row",
                    )
                }
            }

            // Publication & Legal
            item {
                ProfileSectionGroup(title = stringResource(R.string.profile_section_info)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.SupportAgent,
                        title = stringResource(R.string.profile_support),
                        subtitle = null,
                        onClick = { activeDocument = InfoDocumentType.SUPPORT },
                        testTag = "profile_support_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.profile_about),
                        subtitle = null,
                        onClick = { activeDocument = InfoDocumentType.ABOUT },
                        testTag = "profile_about_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = stringResource(R.string.profile_privacy),
                        subtitle = null,
                        onClick = { activeDocument = InfoDocumentType.PRIVACY },
                        testTag = "profile_privacy_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileMenuRow(
                        icon = Icons.Outlined.Description,
                        title = stringResource(R.string.profile_terms),
                        subtitle = null,
                        onClick = { activeDocument = InfoDocumentType.TERMS },
                        testTag = "profile_terms_row",
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.profile_language),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column {
                    LanguageChoiceRow(
                        label = stringResource(R.string.lang_english),
                        selected = state.preferences.language == AppLanguage.ENGLISH,
                        onClick = {
                            onSelectLanguage(AppLanguage.ENGLISH)
                            showLanguageDialog = false
                        },
                        testTag = "dialog_lang_en",
                    )
                    LanguageChoiceRow(
                        label = stringResource(R.string.lang_kannada),
                        selected = state.preferences.language == AppLanguage.KANNADA,
                        onClick = {
                            onSelectLanguage(AppLanguage.KANNADA)
                            showLanguageDialog = false
                        },
                        testTag = "dialog_lang_kn",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.profile_theme),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column {
                    LanguageChoiceRow(
                        label = stringResource(R.string.theme_system),
                        selected = state.preferences.theme == ThemePreference.SYSTEM,
                        onClick = {
                            onSelectTheme(ThemePreference.SYSTEM)
                            showThemeDialog = false
                        },
                        testTag = "dialog_theme_system",
                    )
                    LanguageChoiceRow(
                        label = stringResource(R.string.theme_light),
                        selected = state.preferences.theme == ThemePreference.LIGHT,
                        onClick = {
                            onSelectTheme(ThemePreference.LIGHT)
                            showThemeDialog = false
                        },
                        testTag = "dialog_theme_light",
                    )
                    LanguageChoiceRow(
                        label = stringResource(R.string.theme_dark),
                        selected = state.preferences.theme == ThemePreference.DARK,
                        onClick = {
                            onSelectTheme(ThemePreference.DARK)
                            showThemeDialog = false
                        },
                        testTag = "dialog_theme_dark",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    activeDocument?.let { doc ->
        InfoDocumentDialog(
            documentType = doc,
            onDismiss = { activeDocument = null },
            onContactSupport = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:support@hackbitskannada.in")
                    putExtra(Intent.EXTRA_SUBJECT, "HackBitsKannada App Support")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                } catch (_: Exception) {
                    onShowMessage(noBrowserMessage)
                }
                activeDocument = null
            },
        )
    }

    if (showEditProfileDialog && state.session.isAuthenticated) {
        val editableProfile = state.profile ?: UserProfile(
            id = state.session.userId.orEmpty(),
            displayName = state.session.email?.substringBefore("@").orEmpty(),
            handle = "",
            email = state.session.email.orEmpty(),
            roleLabelEn = "",
            roleLabelKn = "",
            bioEn = "",
            bioKn = "",
        )
        EditProfileDialog(
            profile = editableProfile,
            isKannada = isKannada,
            isBusy = state.isAuthBusy,
            onDismiss = { showEditProfileDialog = false },
            onSave = viewModel::updateProfile,
        )
    }
}

@Composable
private fun GuestAccountCard(
    isSupabaseConfigured: Boolean,
    onSignInClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guest_profile_card"),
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
                text = stringResource(R.string.auth_card_title_signin),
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

            Button(
                onClick = onSignInClick,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_open_login_button"),
            ) {
                Text(stringResource(R.string.auth_action_signin))
            }

            OutlinedButton(
                onClick = onCreateAccountClick,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_open_register_button"),
            ) {
                Text(stringResource(R.string.auth_login_create_account))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(
                    onClick = onForgotPasswordClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("profile_open_forgot_button"),
                ) {
                    Text(
                        text = stringResource(R.string.auth_login_forgot_password),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProfileSectionGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LanguageChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
