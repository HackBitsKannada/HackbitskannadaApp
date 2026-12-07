package com.example.presentation.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.ContentType
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.viewmodels.AdminEditorEvent
import com.example.presentation.viewmodels.AdminEditorFieldError
import com.example.presentation.viewmodels.AdminResourceEditorViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminResourceEditorScreen(
    viewModel: AdminResourceEditorViewModel,
    isKannada: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val msgCreated = stringResource(R.string.admin_msg_created)
    val msgUpdated = stringResource(R.string.admin_msg_updated)
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgUnauthorized = stringResource(R.string.admin_msg_unauthorized)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AdminEditorEvent.Saved -> {
                    onShowMessage(if (event.isEdit) msgUpdated else msgCreated)
                    onSaved()
                }
                AdminEditorEvent.Offline -> onShowMessage(msgOffline)
                AdminEditorEvent.Unauthorized -> onShowMessage(msgUnauthorized)
                is AdminEditorEvent.Error -> onShowMessage(event.message)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(
                            if (state.isEditMode) R.string.admin_editor_edit_title else R.string.admin_editor_create_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                !state.isAuthenticated || !state.isAdmin -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(20.dp),
                    ) {
                        EmptyStateView(
                            title = stringResource(R.string.admin_access_required_title),
                            subtitle = stringResource(R.string.admin_access_required_subtitle),
                            icon = Icons.Outlined.AdminPanelSettings,
                            actionLabel = stringResource(R.string.action_go_back),
                            onAction = onBack,
                        )
                    }
                }
                state.isInitialLoading -> {
                    LoadingStateView(message = stringResource(R.string.admin_loading_catalog))
                }
                state.loadErrorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(20.dp),
                    ) {
                        ErrorStateView(
                            subtitle = state.loadErrorMessage.orEmpty(),
                            onAction = viewModel::reload,
                        )
                    }
                }
                state.isNotFound -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(20.dp),
                    ) {
                        EmptyStateView(
                            title = stringResource(R.string.state_not_found_title),
                            subtitle = stringResource(R.string.state_not_found_subtitle),
                            actionLabel = stringResource(R.string.action_go_back),
                            onAction = onBack,
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .verticalScroll(rememberScrollState())
                            .imePadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .testTag("admin_editor_form"),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        state.saveErrorMessage?.let { err ->
                            InlineStatusBanner(message = err)
                        }

                        // Localized Titles
                        EditorSectionCard(title = stringResource(R.string.admin_editor_section_titles)) {
                            OutlinedTextField(
                                value = state.titleEn,
                                onValueChange = viewModel::onTitleEnChange,
                                label = { Text(stringResource(R.string.admin_editor_field_title_en)) },
                                singleLine = true,
                                isError = state.fieldErrors.contains(AdminEditorFieldError.TITLE_EN_EMPTY),
                                supportingText = if (state.fieldErrors.contains(AdminEditorFieldError.TITLE_EN_EMPTY)) {
                                    { Text(stringResource(R.string.admin_editor_err_title_en)) }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_en_input"),
                            )
                            OutlinedTextField(
                                value = state.titleKn,
                                onValueChange = viewModel::onTitleKnChange,
                                label = { Text(stringResource(R.string.admin_editor_field_title_kn)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_kn_input"),
                            )
                        }

                        // Localized Descriptions
                        EditorSectionCard(title = stringResource(R.string.admin_editor_section_descriptions)) {
                            OutlinedTextField(
                                value = state.descriptionEn,
                                onValueChange = viewModel::onDescriptionEnChange,
                                label = { Text(stringResource(R.string.admin_editor_field_desc_en)) },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_desc_en_input"),
                            )
                            OutlinedTextField(
                                value = state.descriptionKn,
                                onValueChange = viewModel::onDescriptionKnChange,
                                label = { Text(stringResource(R.string.admin_editor_field_desc_kn)) },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_desc_kn_input"),
                            )
                        }

                        // Category & Content Type
                        EditorSectionCard(title = stringResource(R.string.admin_editor_section_classification)) {
                            Text(
                                text = stringResource(R.string.admin_editor_field_category),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (state.categories.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.admin_no_categories_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    state.categories.forEach { category ->
                                        EditorialFilterChip(
                                            label = category.localizedTitle(isKannada),
                                            selected = state.selectedCategoryId == category.id,
                                            onClick = { viewModel.onSelectCategory(category) },
                                            useSecondaryAccent = true,
                                            modifier = Modifier.testTag("editor_category_${category.id}"),
                                        )
                                    }
                                }
                            }
                            if (state.fieldErrors.contains(AdminEditorFieldError.INVALID_CATEGORY)) {
                                Text(
                                    text = stringResource(R.string.admin_editor_err_category),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            Text(
                                text = stringResource(R.string.admin_editor_field_content_type),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ContentType.entries.forEach { contentType ->
                                    EditorialFilterChip(
                                        label = contentType.localizedLabel(),
                                        selected = state.selectedContentType == contentType,
                                        onClick = { viewModel.onSelectContentType(contentType) },
                                        modifier = Modifier.testTag("editor_type_${contentType.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        // URLs
                        EditorSectionCard(title = stringResource(R.string.admin_editor_section_urls)) {
                            OutlinedTextField(
                                value = state.thumbnailUrl,
                                onValueChange = viewModel::onThumbnailUrlChange,
                                label = { Text(stringResource(R.string.admin_editor_field_thumbnail_url)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                isError = state.fieldErrors.contains(AdminEditorFieldError.INVALID_THUMBNAIL_URL),
                                supportingText = if (state.fieldErrors.contains(AdminEditorFieldError.INVALID_THUMBNAIL_URL)) {
                                    { Text(stringResource(R.string.admin_editor_err_thumb_url)) }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_thumbnail_url_input"),
                            )
                            OutlinedTextField(
                                value = state.contentUrl,
                                onValueChange = viewModel::onContentUrlChange,
                                label = { Text(stringResource(R.string.admin_editor_field_content_url)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                isError = state.fieldErrors.contains(AdminEditorFieldError.INVALID_CONTENT_URL),
                                supportingText = if (state.fieldErrors.contains(AdminEditorFieldError.INVALID_CONTENT_URL)) {
                                    { Text(stringResource(R.string.admin_editor_err_content_url)) }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_content_url_input"),
                            )
                        }

                        // Pricing & Publishing
                        EditorSectionCard(title = stringResource(R.string.admin_editor_section_pricing)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.admin_editor_free_toggle),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.admin_editor_free_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.isFree,
                                    onCheckedChange = viewModel::onFreeToggle,
                                    modifier = Modifier.testTag("editor_free_switch"),
                                )
                            }

                            if (!state.isFree) {
                                val priceError = when {
                                    state.fieldErrors.contains(AdminEditorFieldError.INVALID_PRICE) ->
                                        stringResource(R.string.admin_editor_err_price)
                                    state.fieldErrors.contains(AdminEditorFieldError.PAID_NEEDS_POSITIVE_PRICE) ->
                                        stringResource(R.string.admin_editor_err_paid_positive)
                                    else -> null
                                }
                                OutlinedTextField(
                                    value = state.priceInput,
                                    onValueChange = viewModel::onPriceInputChange,
                                    label = { Text(stringResource(R.string.admin_editor_field_price_inr)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = priceError != null,
                                    supportingText = priceError?.let { msg -> { Text(msg) } },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_price_input"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.admin_editor_publish_toggle),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.admin_editor_publish_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.isPublished,
                                    onCheckedChange = viewModel::onPublishedToggle,
                                    modifier = Modifier.testTag("editor_published_switch"),
                                )
                            }
                        }

                        Button(
                            onClick = viewModel::save,
                            enabled = !state.isSaving,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("editor_save_button"),
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (state.isEditMode) R.string.admin_editor_save_update else R.string.admin_editor_save_create,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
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
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
    }
}
