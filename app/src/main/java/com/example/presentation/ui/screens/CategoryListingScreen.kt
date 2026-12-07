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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterListOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.DifficultyLevel
import com.example.presentation.ui.components.CatalogListingCard
import com.example.presentation.ui.components.CollectFeedbackEvents
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EditorialSearchField
import com.example.presentation.ui.components.EditorialTopBar
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.viewmodels.CategoryViewModel
import com.example.presentation.viewmodels.LanguageFilter
import com.example.presentation.viewmodels.PriceFilter

@Composable
fun CategoryListingScreen(
    viewModel: CategoryViewModel,
    isKannada: Boolean,
    onBack: () -> Unit,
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EditorialTopBar(
                title = state.category.localizedLabel(),
                subtitle = stringResource(R.string.items_count, state.items.size),
                onBack = onBack,
                backTestTag = "category_back_button",
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val useTwoColumns = maxWidth >= 680.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
                    .testTag("category_listing_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    EditorialSearchField(
                        query = state.searchQuery,
                        onQueryChange = viewModel::updateSearchQuery,
                        placeholder = stringResource(
                            R.string.search_category_placeholder,
                            state.category.localizedLabel(),
                        ),
                        testTag = "category_search_input",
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
                            label = stringResource(R.string.filter_all),
                            selected = state.priceFilter == PriceFilter.ALL &&
                                state.languageFilter == LanguageFilter.ALL &&
                                state.levelFilter == null,
                            onClick = viewModel::resetFilters,
                            useSecondaryAccent = true,
                        )
                        EditorialFilterChip(
                            label = stringResource(R.string.filter_free),
                            selected = state.priceFilter == PriceFilter.FREE,
                            onClick = {
                                viewModel.selectPriceFilter(
                                    if (state.priceFilter == PriceFilter.FREE) PriceFilter.ALL else PriceFilter.FREE,
                                )
                            },
                            useSecondaryAccent = true,
                        )
                        EditorialFilterChip(
                            label = stringResource(R.string.filter_pro),
                            selected = state.priceFilter == PriceFilter.PRO,
                            onClick = {
                                viewModel.selectPriceFilter(
                                    if (state.priceFilter == PriceFilter.PRO) PriceFilter.ALL else PriceFilter.PRO,
                                )
                            },
                            useSecondaryAccent = true,
                        )
                        EditorialFilterChip(
                            label = stringResource(R.string.filter_kannada),
                            selected = state.languageFilter == LanguageFilter.KANNADA,
                            onClick = {
                                viewModel.selectLanguageFilter(
                                    if (state.languageFilter == LanguageFilter.KANNADA) LanguageFilter.ALL else LanguageFilter.KANNADA,
                                )
                            },
                            useSecondaryAccent = true,
                        )
                        EditorialFilterChip(
                            label = stringResource(R.string.filter_english),
                            selected = state.languageFilter == LanguageFilter.ENGLISH,
                            onClick = {
                                viewModel.selectLanguageFilter(
                                    if (state.languageFilter == LanguageFilter.ENGLISH) LanguageFilter.ALL else LanguageFilter.ENGLISH,
                                )
                            },
                            useSecondaryAccent = true,
                        )
                        DifficultyLevel.entries.forEach { level ->
                            EditorialFilterChip(
                                label = level.localizedLabel(),
                                selected = state.levelFilter == level,
                                onClick = { viewModel.selectLevelFilter(level) },
                                useSecondaryAccent = true,
                            )
                        }
                    }
                }

                when {
                    state.isLoading && state.items.isEmpty() -> {
                        item { LoadingStateView() }
                    }

                    state.isNotConfigured && state.items.isEmpty() -> {
                        item { SupabaseNotConfiguredView(onRetry = viewModel::loadCategory) }
                    }

                    state.isOffline && state.items.isEmpty() -> {
                        item { OfflineStateView(onRetry = viewModel::loadCategory) }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item {
                            ErrorStateView(
                                subtitle = state.errorMessage ?: stringResource(R.string.state_error_subtitle),
                                onAction = viewModel::loadCategory,
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        item {
                            EmptyStateView(
                                title = stringResource(R.string.state_empty_title),
                                subtitle = stringResource(R.string.state_empty_subtitle),
                                icon = Icons.Outlined.FilterListOff,
                                actionLabel = stringResource(R.string.action_reset_filters),
                                onAction = viewModel::resetFilters,
                                secondaryActionLabel = stringResource(R.string.action_retry),
                                onSecondaryAction = viewModel::loadCategory,
                            )
                        }
                    }

                    useTwoColumns -> {
                        val rows = state.items.chunked(2)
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
                    }

                    else -> {
                        items(state.items, key = { it.id }) { item ->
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
                }
            }
        }
    }
}
