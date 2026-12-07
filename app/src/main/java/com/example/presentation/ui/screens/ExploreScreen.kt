package com.example.presentation.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.presentation.ui.components.AppUtilityRow
import com.example.presentation.ui.components.CatalogListingCard
import com.example.presentation.ui.components.CategoryGatewayTile
import com.example.presentation.ui.components.CollectFeedbackEvents
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EditorialPageHeader
import com.example.presentation.ui.components.EditorialSearchField
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.SectionHeader
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.viewmodels.ExploreViewModel

@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    isKannada: Boolean,
    onOpenCategory: (ContentType) -> Unit,
    onOpenContent: (String) -> Unit,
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

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val useTwoColumns = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .testTag("explore_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialPageHeader(
                        title = stringResource(R.string.explore_title),
                        subtitle = stringResource(R.string.explore_subtitle),
                    )
                    EditorialSearchField(
                        query = state.searchQuery,
                        onQueryChange = viewModel::updateSearchQuery,
                        placeholder = stringResource(R.string.search_home_placeholder),
                        testTag = "explore_search_input",
                    )

                    // Category filter pills across all 4 core categories
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EditorialFilterChip(
                            label = stringResource(R.string.filter_all),
                            selected = state.selectedCategory == null,
                            onClick = { viewModel.selectCategory(null) },
                            modifier = Modifier.testTag("explore_filter_all"),
                            useSecondaryAccent = true,
                        )
                        ContentType.entries.forEach { category ->
                            EditorialFilterChip(
                                label = category.localizedLabel(),
                                selected = state.selectedCategory == category,
                                onClick = { viewModel.selectCategory(category) },
                                modifier = Modifier.testTag("explore_filter_${category.name.lowercase()}"),
                                useSecondaryAccent = true,
                            )
                        }
                    }
                }
            }

            val totalCatalogItems = state.categories.sumOf { it.count }
            if (state.loadState is ResourceLoadState.Offline && totalCatalogItems > 0) {
                item {
                    InlineStatusBanner(
                        message = stringResource(R.string.state_offline_banner),
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = viewModel::refresh,
                    )
                }
            }

            if (totalCatalogItems == 0 && state.searchQuery.isBlank() && state.selectedCategory == null) {
                item {
                    when (val load = state.loadState) {
                        ResourceLoadState.Idle,
                        ResourceLoadState.Loading -> LoadingStateView()
                        ResourceLoadState.NotConfigured -> SupabaseNotConfiguredView(onRetry = viewModel::refresh)
                        is ResourceLoadState.Offline -> OfflineStateView(onRetry = viewModel::refresh)
                        is ResourceLoadState.Error -> ErrorStateView(
                            subtitle = load.failure.localizedMessage ?: stringResource(R.string.state_error_subtitle),
                            onAction = viewModel::refresh,
                        )
                        ResourceLoadState.Ready -> EmptyStateView(
                            title = stringResource(R.string.state_empty_published_title),
                            subtitle = stringResource(R.string.state_empty_published_subtitle),
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = viewModel::refresh,
                        )
                    }
                }
            } else if (state.searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = stringResource(R.string.search_results_header, state.searchResults.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (state.searchResults.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = stringResource(R.string.search_no_results, state.searchQuery),
                            subtitle = stringResource(R.string.state_empty_subtitle),
                            actionLabel = stringResource(R.string.action_reset_filters),
                            onAction = {
                                viewModel.updateSearchQuery("")
                                viewModel.selectCategory(null)
                            },
                        )
                    }
                } else {
                    items(state.searchResults, key = { it.id }) { item ->
                        CatalogListingCard(
                            item = item,
                            isKannada = isKannada,
                            isBookmarked = state.bookmarkedIds.contains(item.id),
                            isSaved = state.savedIds.contains(item.id),
                            onOpen = { onOpenContent(item.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(item.id) },
                            onToggleSaved = { viewModel.toggleSaved(item.id) },
                        )
                    }
                }
            } else if (state.selectedCategory != null) {
                val activeCategory = state.selectedCategory!!
                item {
                    SectionHeader(
                        title = activeCategory.localizedLabel(),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = { onOpenCategory(activeCategory) },
                    )
                }
                if (useTwoColumns) {
                    val rows = state.filteredItems.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { item ->
                                CatalogListingCard(
                                    item = item,
                                    isKannada = isKannada,
                                    isBookmarked = state.bookmarkedIds.contains(item.id),
                                    isSaved = state.savedIds.contains(item.id),
                                    onOpen = { onOpenContent(item.id) },
                                    onToggleBookmark = { viewModel.toggleBookmark(item.id) },
                                    onToggleSaved = { viewModel.toggleSaved(item.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(state.filteredItems, key = { "filtered_${it.id}" }) { item ->
                        CatalogListingCard(
                            item = item,
                            isKannada = isKannada,
                            isBookmarked = state.bookmarkedIds.contains(item.id),
                            isSaved = state.savedIds.contains(item.id),
                            onOpen = { onOpenContent(item.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(item.id) },
                            onToggleSaved = { viewModel.toggleSaved(item.id) },
                        )
                    }
                }
            } else {
                if (useTwoColumns) {
                    val rows = state.categories.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { overview ->
                                CategoryGatewayTile(
                                    type = overview.type,
                                    count = overview.count,
                                    spotlightTitle = overview.featuredItem?.localizedTitle(isKannada),
                                    onClick = { onOpenCategory(overview.type) },
                                    titleOverride = overview.categoryMeta?.localizedTitle(isKannada),
                                    descriptionOverride = overview.categoryMeta?.localizedDescription(isKannada),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(state.categories, key = { it.type.name }) { overview ->
                        CategoryGatewayTile(
                            type = overview.type,
                            count = overview.count,
                            spotlightTitle = overview.featuredItem?.localizedTitle(isKannada),
                            onClick = { onOpenCategory(overview.type) },
                            titleOverride = overview.categoryMeta?.localizedTitle(isKannada),
                            descriptionOverride = overview.categoryMeta?.localizedDescription(isKannada),
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SectionHeader(title = stringResource(R.string.section_recent_resources))
                    }
                }

                items(state.spotlightItems, key = { "spotlight_${it.id}" }) { item ->
                    AppUtilityRow(
                        item = item,
                        isKannada = isKannada,
                        onOpen = { onOpenContent(item.id) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(4.dp)) }
        }
    }
}
