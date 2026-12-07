package com.example.presentation.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.BackendFailure
import com.example.domain.models.ContentItem
import com.example.domain.models.LibrarySection
import com.example.domain.models.ResourceLoadState
import com.example.presentation.ui.components.CatalogListingCard
import com.example.presentation.ui.components.CollectFeedbackEvents
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EditorialPageHeader
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.viewmodels.LibraryViewModel

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    isKannada: Boolean,
    onOpenContent: (String) -> Unit,
    onNavigateExplore: () -> Unit,
    onNavigateProfile: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onShowAuthRequired: ((String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CollectFeedbackEvents(
        events = viewModel.events,
        onShowMessage = onShowMessage,
        onShowAuthRequired = onShowAuthRequired,
    )

    val activeSection = when (state.selectedSection) {
        LibrarySection.PURCHASES, LibrarySection.DOWNLOADS -> LibrarySection.BOOKMARKS
        else -> state.selectedSection
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val useTwoColumns = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .testTag("library_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                EditorialPageHeader(
                    title = stringResource(R.string.library_title),
                    subtitle = stringResource(R.string.library_subtitle),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorialFilterChip(
                        label = "${stringResource(R.string.library_tab_bookmarks)} (${state.bookmarks.size})",
                        selected = activeSection == LibrarySection.BOOKMARKS,
                        onClick = { viewModel.selectSection(LibrarySection.BOOKMARKS) },
                        modifier = Modifier.testTag("library_tab_bookmarks"),
                    )
                    EditorialFilterChip(
                        label = "${stringResource(R.string.library_tab_saved)} (${state.saved.size})",
                        selected = activeSection == LibrarySection.SAVED,
                        onClick = { viewModel.selectSection(LibrarySection.SAVED) },
                        modifier = Modifier.testTag("library_tab_saved"),
                    )
                    EditorialFilterChip(
                        label = "${stringResource(R.string.library_tab_history)} (${state.history.size})",
                        selected = activeSection == LibrarySection.HISTORY,
                        onClick = { viewModel.selectSection(LibrarySection.HISTORY) },
                        modifier = Modifier.testTag("library_tab_history"),
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            when (activeSection) {
                LibrarySection.BOOKMARKS,
                LibrarySection.PURCHASES,
                LibrarySection.DOWNLOADS -> {
                    val isBusy = state.isBookmarkSyncing ||
                        state.loadState is ResourceLoadState.Loading ||
                        state.loadState is ResourceLoadState.Idle
                    val isOffline = state.bookmarkError == BackendFailure.Offline ||
                        state.loadState is ResourceLoadState.Offline
                    val isNotConfigured = state.bookmarkError == BackendFailure.NotConfigured ||
                        state.loadState is ResourceLoadState.NotConfigured
                    val errorMsg = state.bookmarkError?.localizedMessage
                        ?: (state.loadState as? ResourceLoadState.Error)?.failure?.localizedMessage

                    when {
                        !state.isAuthenticated -> {
                            item {
                                EmptyStateView(
                                    title = stringResource(R.string.library_tab_bookmarks),
                                    subtitle = stringResource(R.string.auth_required_bookmarks),
                                    icon = Icons.Outlined.Bookmarks,
                                    actionLabel = stringResource(R.string.auth_action_signin),
                                    onAction = onNavigateProfile,
                                    modifier = Modifier.testTag("library_auth_required"),
                                )
                            }
                        }

                        isBusy && state.bookmarks.isEmpty() -> {
                            item {
                                LoadingStateView(
                                    message = stringResource(R.string.library_loading_bookmarks),
                                    modifier = Modifier.testTag("library_loading"),
                                )
                            }
                        }

                        isNotConfigured && state.bookmarks.isEmpty() -> {
                            item { SupabaseNotConfiguredView(onRetry = viewModel::refresh) }
                        }

                        isOffline && state.bookmarks.isEmpty() -> {
                            item { OfflineStateView(onRetry = viewModel::refresh) }
                        }

                        errorMsg != null && state.bookmarks.isEmpty() -> {
                            item {
                                ErrorStateView(
                                    subtitle = errorMsg.ifBlank { stringResource(R.string.state_error_subtitle) },
                                    onAction = viewModel::refresh,
                                )
                            }
                        }

                        state.bookmarks.isEmpty() -> {
                            item {
                                EmptyStateView(
                                    title = stringResource(R.string.library_tab_bookmarks),
                                    subtitle = stringResource(R.string.library_empty_bookmarks),
                                    icon = Icons.Outlined.Bookmarks,
                                    actionLabel = stringResource(R.string.library_action_explore),
                                    onAction = onNavigateExplore,
                                )
                            }
                        }

                        else -> {
                            if (isOffline) {
                                item {
                                    InlineStatusBanner(
                                        message = stringResource(R.string.state_offline_banner),
                                        actionLabel = stringResource(R.string.action_retry),
                                        onAction = viewModel::refresh,
                                    )
                                }
                            } else if (errorMsg != null) {
                                item {
                                    InlineStatusBanner(
                                        message = errorMsg.ifBlank { stringResource(R.string.state_error_subtitle) },
                                        actionLabel = stringResource(R.string.action_retry),
                                        onAction = viewModel::refresh,
                                    )
                                }
                            }

                            libraryItemsGridOrList(
                                items = state.bookmarks,
                                keyPrefix = "b",
                                useTwoColumns = useTwoColumns,
                                isKannada = isKannada,
                                bookmarkedIds = state.bookmarkedIds,
                                savedIds = state.savedIds,
                                onOpenContent = onOpenContent,
                                onToggleBookmark = viewModel::toggleBookmark,
                                onToggleSaved = viewModel::toggleSaved,
                            )
                        }
                    }
                }

                LibrarySection.SAVED -> {
                    if (state.saved.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = stringResource(R.string.library_tab_saved),
                                subtitle = stringResource(R.string.library_empty_saved),
                                icon = Icons.Outlined.LibraryBooks,
                                actionLabel = stringResource(R.string.library_action_explore),
                                onAction = onNavigateExplore,
                            )
                        }
                    } else {
                        libraryItemsGridOrList(
                            items = state.saved,
                            keyPrefix = "s",
                            useTwoColumns = useTwoColumns,
                            isKannada = isKannada,
                            bookmarkedIds = state.bookmarkedIds,
                            savedIds = state.savedIds,
                            onOpenContent = onOpenContent,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onToggleSaved = viewModel::toggleSaved,
                        )
                    }
                }

                LibrarySection.HISTORY -> {
                    if (state.history.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = stringResource(R.string.library_tab_history),
                                subtitle = stringResource(R.string.library_empty_history),
                                icon = Icons.Outlined.History,
                                actionLabel = stringResource(R.string.library_action_explore),
                                onAction = onNavigateExplore,
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = viewModel::clearHistory,
                                    modifier = Modifier.testTag("library_clear_history_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.library_clear_history),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        items(state.history, key = { "h_${it.item.id}" }) { entry ->
                            CatalogListingCard(
                                item = entry.item,
                                isKannada = isKannada,
                                isBookmarked = state.bookmarkedIds.contains(entry.item.id),
                                isSaved = state.savedIds.contains(entry.item.id),
                                onOpen = { onOpenContent(entry.item.id) },
                                onToggleBookmark = { viewModel.toggleBookmark(entry.item.id) },
                                onToggleSaved = { viewModel.toggleSaved(entry.item.id) },
                                progressPercent = entry.progressPercent,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.libraryItemsGridOrList(
    items: List<ContentItem>,
    keyPrefix: String,
    useTwoColumns: Boolean,
    isKannada: Boolean,
    bookmarkedIds: Set<String>,
    savedIds: Set<String>,
    onOpenContent: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleSaved: (String) -> Unit,
) {
    if (useTwoColumns) {
        val rows = items.chunked(2)
        items(rows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEach { item ->
                    CatalogListingCard(
                        item = item,
                        isKannada = isKannada,
                        isBookmarked = bookmarkedIds.contains(item.id),
                        isSaved = savedIds.contains(item.id),
                        onOpen = { onOpenContent(item.id) },
                        onToggleBookmark = { onToggleBookmark(item.id) },
                        onToggleSaved = { onToggleSaved(item.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        items(items, key = { "${keyPrefix}_${it.id}" }) { item ->
            CatalogListingCard(
                item = item,
                isKannada = isKannada,
                isBookmarked = bookmarkedIds.contains(item.id),
                isSaved = savedIds.contains(item.id),
                onOpen = { onOpenContent(item.id) },
                onToggleBookmark = { onToggleBookmark(item.id) },
                onToggleSaved = { onToggleSaved(item.id) },
            )
        }
    }
}
