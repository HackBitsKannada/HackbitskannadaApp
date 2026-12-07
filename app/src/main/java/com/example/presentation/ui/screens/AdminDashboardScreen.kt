package com.example.presentation.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.BackendFailure
import com.example.domain.models.CategoryRecord
import com.example.domain.models.ContentItem
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EditorialPrimaryButton
import com.example.presentation.ui.components.EditorialSearchField
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.ResourceThumbnailImage
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.viewmodels.AdminDashboardEvent
import com.example.presentation.viewmodels.AdminDashboardViewModel
import com.example.presentation.viewmodels.AdminPublishFilter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminDashboardViewModel,
    isKannada: Boolean,
    onBack: () -> Unit,
    onCreateResource: () -> Unit,
    onEditResource: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val msgPublished = stringResource(R.string.admin_msg_published)
    val msgUnpublished = stringResource(R.string.admin_msg_unpublished)
    val msgDeleted = stringResource(R.string.admin_msg_deleted)
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgUnauthorized = stringResource(R.string.admin_msg_unauthorized)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AdminDashboardEvent.PublishToggled -> {
                    onShowMessage(if (event.isPublished) msgPublished else msgUnpublished)
                }
                AdminDashboardEvent.ResourceDeleted -> onShowMessage(msgDeleted)
                AdminDashboardEvent.Offline -> onShowMessage(msgOffline)
                AdminDashboardEvent.Unauthorized -> onShowMessage(msgUnauthorized)
                is AdminDashboardEvent.Error -> onShowMessage(event.message)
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
                        modifier = Modifier.testTag("admin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.admin_dashboard_title),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (state.isAdmin) {
                        IconButton(
                            onClick = viewModel::refresh,
                            modifier = Modifier.testTag("admin_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                            )
                        }
                        IconButton(
                            onClick = onCreateResource,
                            modifier = Modifier.testTag("admin_top_create_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.admin_action_create_resource),
                            )
                        }
                    }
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
            if (!state.isAuthenticated || !state.isAdmin) {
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
                        modifier = Modifier.testTag("admin_unauthorized_view"),
                    )
                }
            } else {
                val categoriesById = state.categories.associateBy { it.id }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                        .testTag("admin_dashboard_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (state.loadState is ResourceLoadState.Offline && state.allResources.isNotEmpty()) {
                        item {
                            InlineStatusBanner(
                                message = stringResource(R.string.state_offline_banner),
                                actionLabel = stringResource(R.string.action_retry),
                                onAction = viewModel::refresh,
                            )
                        }
                    }

                    // Overview Metrics Grid
                    item {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val fourColumns = maxWidth >= 600.dp
                            if (fourColumns) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AdminMetricCard(
                                        label = stringResource(R.string.admin_metric_total_resources),
                                        value = state.metrics.totalResources.toString(),
                                        accentSecondary = false,
                                        modifier = Modifier.weight(1f).testTag("metric_total_resources"),
                                    )
                                    AdminMetricCard(
                                        label = stringResource(R.string.admin_metric_published),
                                        value = state.metrics.publishedResources.toString(),
                                        accentSecondary = true,
                                        modifier = Modifier.weight(1f).testTag("metric_published_resources"),
                                    )
                                    AdminMetricCard(
                                        label = stringResource(R.string.admin_metric_drafts),
                                        value = state.metrics.draftResources.toString(),
                                        accentSecondary = false,
                                        modifier = Modifier.weight(1f).testTag("metric_draft_resources"),
                                    )
                                    AdminMetricCard(
                                        label = stringResource(R.string.admin_metric_categories),
                                        value = state.metrics.totalCategories.toString(),
                                        accentSecondary = true,
                                        modifier = Modifier.weight(1f).testTag("metric_total_categories"),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AdminMetricCard(
                                            label = stringResource(R.string.admin_metric_total_resources),
                                            value = state.metrics.totalResources.toString(),
                                            accentSecondary = false,
                                            modifier = Modifier.weight(1f).testTag("metric_total_resources"),
                                        )
                                        AdminMetricCard(
                                            label = stringResource(R.string.admin_metric_published),
                                            value = state.metrics.publishedResources.toString(),
                                            accentSecondary = true,
                                            modifier = Modifier.weight(1f).testTag("metric_published_resources"),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AdminMetricCard(
                                            label = stringResource(R.string.admin_metric_drafts),
                                            value = state.metrics.draftResources.toString(),
                                            accentSecondary = false,
                                            modifier = Modifier.weight(1f).testTag("metric_draft_resources"),
                                        )
                                        AdminMetricCard(
                                            label = stringResource(R.string.admin_metric_categories),
                                            value = state.metrics.totalCategories.toString(),
                                            accentSecondary = true,
                                            modifier = Modifier.weight(1f).testTag("metric_total_categories"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick Actions
                    item {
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
                                Text(
                                    text = stringResource(R.string.admin_quick_actions).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                EditorialPrimaryButton(
                                    label = stringResource(R.string.admin_action_create_resource),
                                    icon = Icons.Outlined.Add,
                                    onClick = onCreateResource,
                                    modifier = Modifier.testTag("admin_quick_create_button"),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.onSelectPublishFilter(AdminPublishFilter.PUBLISHED) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("admin_quick_published_button"),
                                    ) {
                                        Text(stringResource(R.string.admin_action_view_published))
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.onSelectPublishFilter(AdminPublishFilter.DRAFT) },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("admin_quick_drafts_button"),
                                    ) {
                                        Text(stringResource(R.string.admin_action_review_drafts))
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::refresh,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("admin_quick_sync_button"),
                                    ) {
                                        Text(stringResource(R.string.admin_action_sync))
                                    }
                                }
                            }
                        }
                    }

                    // Resource Management Search & Filters
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.admin_section_resources),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            EditorialSearchField(
                                query = state.searchQuery,
                                onQueryChange = viewModel::onSearchQueryChange,
                                placeholder = stringResource(R.string.admin_search_placeholder),
                                testTag = "admin_search_input",
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EditorialFilterChip(
                                    label = stringResource(R.string.admin_filter_status_all),
                                    selected = state.selectedPublishFilter == AdminPublishFilter.ALL,
                                    onClick = { viewModel.onSelectPublishFilter(AdminPublishFilter.ALL) },
                                    useSecondaryAccent = true,
                                    modifier = Modifier.testTag("admin_status_all"),
                                )
                                EditorialFilterChip(
                                    label = stringResource(R.string.admin_filter_status_published),
                                    selected = state.selectedPublishFilter == AdminPublishFilter.PUBLISHED,
                                    onClick = { viewModel.onSelectPublishFilter(AdminPublishFilter.PUBLISHED) },
                                    useSecondaryAccent = true,
                                    modifier = Modifier.testTag("admin_status_published"),
                                )
                                EditorialFilterChip(
                                    label = stringResource(R.string.admin_filter_status_draft),
                                    selected = state.selectedPublishFilter == AdminPublishFilter.DRAFT,
                                    onClick = { viewModel.onSelectPublishFilter(AdminPublishFilter.DRAFT) },
                                    useSecondaryAccent = true,
                                    modifier = Modifier.testTag("admin_status_draft"),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EditorialFilterChip(
                                    label = stringResource(R.string.admin_filter_all_types),
                                    selected = state.selectedTypeFilter == null,
                                    onClick = { viewModel.onSelectTypeFilter(null) },
                                    modifier = Modifier.testTag("admin_type_all"),
                                )
                                ContentType.entries.forEach { contentType ->
                                    EditorialFilterChip(
                                        label = contentType.localizedLabel(),
                                        selected = state.selectedTypeFilter == contentType,
                                        onClick = { viewModel.onSelectTypeFilter(contentType) },
                                        modifier = Modifier.testTag("admin_type_${contentType.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // States & Resource List
                    val loadState = state.loadState
                    when {
                        loadState is ResourceLoadState.NotConfigured && state.allResources.isEmpty() -> {
                            item { SupabaseNotConfiguredView(onRetry = viewModel::refresh) }
                        }
                        loadState is ResourceLoadState.Loading && state.allResources.isEmpty() -> {
                            item {
                                LoadingStateView(
                                    message = stringResource(R.string.admin_loading_catalog),
                                )
                            }
                        }
                        loadState is ResourceLoadState.Offline && state.allResources.isEmpty() -> {
                            item { OfflineStateView(onRetry = viewModel::refresh) }
                        }
                        loadState is ResourceLoadState.Error && state.allResources.isEmpty() -> {
                            item {
                                val errorSubtitle = if (loadState.failure is BackendFailure.Unauthorized) {
                                    stringResource(R.string.admin_msg_unauthorized)
                                } else {
                                    loadState.failure.localizedMessage
                                        ?: stringResource(R.string.state_error_subtitle)
                                }
                                ErrorStateView(
                                    subtitle = errorSubtitle,
                                    onAction = viewModel::refresh,
                                )
                            }
                        }
                        state.allResources.isEmpty() -> {
                            item {
                                EmptyStateView(
                                    title = stringResource(R.string.admin_empty_catalog_title),
                                    subtitle = stringResource(R.string.admin_empty_catalog_subtitle),
                                    actionLabel = stringResource(R.string.admin_action_create_resource),
                                    onAction = onCreateResource,
                                )
                            }
                        }
                        state.filteredResources.isEmpty() -> {
                            item {
                                EmptyStateView(
                                    title = stringResource(R.string.state_empty_title),
                                    subtitle = stringResource(R.string.state_empty_subtitle),
                                    actionLabel = stringResource(R.string.action_reset_filters),
                                    onAction = viewModel::resetFilters,
                                )
                            }
                        }
                        else -> {
                            if (loadState is ResourceLoadState.Loading) {
                                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                            }
                            items(state.filteredResources, key = { it.id }) { item ->
                                val category = item.categoryId?.let { categoriesById[it] }
                                AdminResourceRowCard(
                                    item = item,
                                    category = category,
                                    isKannada = isKannada,
                                    isMutating = state.mutatingResourceIds.contains(item.id),
                                    onEdit = { onEditResource(item.id) },
                                    onTogglePublish = { viewModel.togglePublishStatus(item) },
                                    onDelete = { viewModel.requestDelete(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.admin_delete_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.admin_delete_dialog_body,
                        item.localizedTitle(isKannada),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmDelete,
                    enabled = !state.isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("admin_confirm_delete_button"),
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(stringResource(R.string.admin_action_delete))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDelete,
                    enabled = !state.isDeleting,
                    modifier = Modifier.testTag("admin_cancel_delete_button"),
                ) {
                    Text(stringResource(R.string.admin_action_cancel))
                }
            },
        )
    }
}

@Composable
private fun AdminMetricCard(
    label: String,
    value: String,
    accentSecondary: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = if (accentSecondary) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AdminResourceRowCard(
    item: ContentItem,
    category: CategoryRecord?,
    isKannada: Boolean,
    isMutating: Boolean,
    onEdit: () -> Unit,
    onTogglePublish: () -> Unit,
    onDelete: () -> Unit,
) {
    val categoryLabel = category?.localizedTitle(isKannada) ?: item.type.localizedLabel()
    val priceText = if (item.isFree) {
        stringResource(R.string.filter_free)
    } else {
        stringResource(R.string.detail_price_label, item.formatInrAmount())
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_resource_card_${item.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ResourceThumbnailImage(
                    item = item,
                    contentDescription = item.localizedTitle(isKannada),
                    modifier = Modifier
                        .size(width = 76.dp, height = 64.dp)
                        .clip(MaterialTheme.shapes.small),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (item.isPublished) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (item.isPublished) R.string.admin_status_published else R.string.admin_status_draft,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isPublished) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = "${item.type.localizedLabel()} • $priceText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = item.localizedTitle(isKannada),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onTogglePublish,
                    enabled = !isMutating,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_publish_toggle_${item.id}"),
                ) {
                    if (isMutating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (item.isPublished) Icons.Outlined.VisibilityOff else Icons.Outlined.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (item.isPublished) R.string.admin_action_unpublish else R.string.admin_action_publish,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onEdit,
                    enabled = !isMutating,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("admin_edit_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.admin_action_edit))
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isMutating,
                    modifier = Modifier.testTag("admin_delete_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.admin_action_delete),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
