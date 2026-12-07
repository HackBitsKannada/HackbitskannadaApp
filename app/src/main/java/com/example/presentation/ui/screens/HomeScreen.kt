package com.example.presentation.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.ContentType
import com.example.domain.models.ResourceLoadState
import com.example.domain.models.TechTrack
import com.example.presentation.ui.components.AppUtilityRow
import com.example.presentation.ui.components.CatalogListingCard
import com.example.presentation.ui.components.CategoryGatewayTile
import com.example.presentation.ui.components.ChannelLinkTile
import com.example.presentation.ui.components.CollectFeedbackEvents
import com.example.presentation.ui.components.EbookSpineCard
import com.example.presentation.ui.components.EditorialFilterChip
import com.example.presentation.ui.components.EditorialHeroCard
import com.example.presentation.ui.components.EditorialSearchField
import com.example.presentation.ui.components.EmptyStateView
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.HackBitsWordmark
import com.example.presentation.ui.components.InlineStatusBanner
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.NumberedResourceRow
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.SectionHeader
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.ui.components.ToolTerminalCard
import com.example.presentation.ui.components.VideoShowcaseCard
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.ui.components.openExternalUrl
import com.example.presentation.viewmodels.HomeViewModel
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isKannada: Boolean,
    unreadNotificationCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenContent: (String) -> Unit,
    onOpenCategory: (ContentType) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onShowAuthRequired: ((String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val noBrowserMessage = stringResource(R.string.msg_no_browser)
    CollectFeedbackEvents(
        events = viewModel.events,
        onShowMessage = onShowMessage,
        onShowAuthRequired = onShowAuthRequired,
    )

    val displayName = state.userName ?: stringResource(R.string.auth_guest_name)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greetingText = when {
        hour < 12 -> stringResource(R.string.greeting_morning, displayName)
        hour < 17 -> stringResource(R.string.greeting_afternoon, displayName)
        else -> stringResource(R.string.greeting_evening, displayName)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .testTag("home_feed_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            HackBitsWordmark()
                            Text(
                                text = stringResource(R.string.brand_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ) {
                                            Text(text = unreadNotificationCount.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = greetingText,
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.greeting_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    EditorialSearchField(
                        query = state.searchQuery,
                        onQueryChange = viewModel::updateSearchQuery,
                        placeholder = stringResource(R.string.search_home_placeholder),
                        testTag = "home_search_input",
                    )
                }
            }

            val hasAnyCatalog = state.latestResources.isNotEmpty() ||
                state.featuredEditorial != null ||
                state.recentResources.isNotEmpty() ||
                state.popularTools.isNotEmpty() ||
                state.featuredEbooks.isNotEmpty() ||
                state.recommendedVideos.isNotEmpty() ||
                state.latestApplications.isNotEmpty()

            if (state.loadState is ResourceLoadState.Offline && hasAnyCatalog) {
                item {
                    InlineStatusBanner(
                        message = stringResource(R.string.state_offline_banner),
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = viewModel::refresh,
                    )
                }
            }

            if (state.searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = stringResource(R.string.search_results_header, state.searchResults.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (state.searchResults.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = stringResource(R.string.search_no_results, state.searchQuery),
                            subtitle = stringResource(R.string.state_empty_subtitle),
                            actionLabel = stringResource(R.string.action_reset_filters),
                            onAction = { viewModel.updateSearchQuery("") },
                        )
                    }
                } else {
                    items(state.searchResults, key = { it.id }) { item ->
                        CatalogListingCard(
                            item = item,
                            isKannada = isKannada,
                            isBookmarked = state.bookmarkedIds.contains(item.id),
                            onOpen = { onOpenContent(item.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(item.id) },
                        )
                    }
                }
            } else {
                item {
                    HomeCategoriesSection(
                        categories = state.categories,
                        categoryCounts = state.categoryCounts,
                        categoryLoadState = state.categoryLoadState,
                        isKannada = isKannada,
                        onOpenCategory = onOpenCategory,
                        onRetry = viewModel::refresh,
                    )
                }

                item {
                    HomeLatestResourcesSection(
                        resources = state.latestResources,
                        categories = state.categories,
                        loadState = state.loadState,
                        categoryLoadState = state.categoryLoadState,
                        bookmarkedIds = state.bookmarkedIds,
                        isKannada = isKannada,
                        onOpenContent = onOpenContent,
                        onOpenCategory = onOpenCategory,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onRetry = viewModel::refresh,
                    )
                }

                if (!hasAnyCatalog) {
                    item {
                        FollowHackBitsSection(
                            onOpenChannel = { url ->
                                if (!openExternalUrl(context, url)) {
                                    onShowMessage(noBrowserMessage)
                                }
                            },
                        )
                    }
                } else {
                    state.featuredEditorial?.let { featured ->
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(title = stringResource(R.string.section_featured_editorial))
                            EditorialHeroCard(
                                item = featured,
                                isKannada = isKannada,
                                isBookmarked = state.bookmarkedIds.contains(featured.id),
                                onOpen = { onOpenContent(featured.id) },
                                onToggleBookmark = { viewModel.toggleBookmark(featured.id) },
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = stringResource(R.string.section_learning_tracks))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditorialFilterChip(
                                label = stringResource(R.string.filter_all),
                                selected = state.selectedTrack == null,
                                onClick = { viewModel.selectTrack(null) },
                                modifier = Modifier.testTag("track_all"),
                            )
                            TechTrack.entries.forEach { track ->
                                EditorialFilterChip(
                                    label = track.localizedLabel(),
                                    selected = state.selectedTrack == track,
                                    onClick = { viewModel.selectTrack(track) },
                                    modifier = Modifier.testTag("track_${track.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                if (state.recentResources.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.section_recent_resources),
                            actionLabel = stringResource(R.string.action_see_all),
                            onAction = { onOpenCategory(ContentType.EBOOK) },
                        )
                    }
                    itemsIndexed(
                        items = state.recentResources,
                        key = { _, item -> "recent_${item.id}" },
                    ) { index, item ->
                        NumberedResourceRow(
                            index = index,
                            item = item,
                            isKannada = isKannada,
                            isBookmarked = state.bookmarkedIds.contains(item.id),
                            onOpen = { onOpenContent(item.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(item.id) },
                        )
                    }
                }

                if (state.popularTools.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.section_popular_tools),
                                actionLabel = stringResource(R.string.action_see_all),
                                onAction = { onOpenCategory(ContentType.TOOL) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(state.popularTools, key = { "tool_${it.id}" }) { tool ->
                                    ToolTerminalCard(
                                        item = tool,
                                        isKannada = isKannada,
                                        onOpen = { onOpenContent(tool.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.featuredEbooks.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.section_featured_ebooks),
                                actionLabel = stringResource(R.string.action_see_all),
                                onAction = { onOpenCategory(ContentType.EBOOK) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(state.featuredEbooks, key = { "ebook_${it.id}" }) { ebook ->
                                    EbookSpineCard(
                                        item = ebook,
                                        isKannada = isKannada,
                                        onOpen = { onOpenContent(ebook.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.recommendedVideos.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.section_recommended_videos),
                                actionLabel = stringResource(R.string.action_see_all),
                                onAction = { onOpenCategory(ContentType.VIDEO) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(state.recommendedVideos, key = { "video_${it.id}" }) { video ->
                                    VideoShowcaseCard(
                                        item = video,
                                        isKannada = isKannada,
                                        onOpen = { onOpenContent(video.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.latestApplications.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.section_latest_apps),
                                actionLabel = stringResource(R.string.action_see_all),
                                onAction = { onOpenCategory(ContentType.APPLICATION) },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.latestApplications.forEach { app ->
                                    AppUtilityRow(
                                        item = app,
                                        isKannada = isKannada,
                                        onOpen = { onOpenContent(app.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    FollowHackBitsSection(
                        onOpenChannel = { url ->
                            if (!openExternalUrl(context, url)) {
                                onShowMessage(noBrowserMessage)
                            }
                        },
                    )
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun HomeCategoriesSection(
    categories: List<com.example.domain.models.CategoryRecord>,
    categoryCounts: Map<ContentType, Int>,
    categoryLoadState: ResourceLoadState,
    isKannada: Boolean,
    onOpenCategory: (ContentType) -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_categories_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = stringResource(R.string.section_categories),
            actionLabel = if (categories.isNotEmpty()) stringResource(R.string.action_see_all) else null,
            onAction = if (categories.isNotEmpty()) {
                { onOpenCategory(categories.first().contentType) }
            } else {
                null
            },
        )

        if (categories.isEmpty()) {
            when (categoryLoadState) {
                ResourceLoadState.Idle,
                ResourceLoadState.Loading -> LoadingStateView(
                    modifier = Modifier.testTag("home_categories_loading"),
                )

                ResourceLoadState.NotConfigured -> SupabaseNotConfiguredView(
                    onRetry = onRetry,
                )

                is ResourceLoadState.Offline -> OfflineStateView(
                    onRetry = onRetry,
                )

                is ResourceLoadState.Error -> ErrorStateView(
                    subtitle = categoryLoadState.failure.localizedMessage
                        ?: stringResource(R.string.state_categories_error_subtitle),
                    onAction = onRetry,
                    modifier = Modifier.testTag("home_categories_error"),
                )

                ResourceLoadState.Ready -> EmptyStateView(
                    title = stringResource(R.string.state_categories_empty_title),
                    subtitle = stringResource(R.string.state_categories_empty_subtitle),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                    modifier = Modifier.testTag("home_categories_empty"),
                )
            }
        } else {
            if (categoryLoadState is ResourceLoadState.Error) {
                InlineStatusBanner(
                    message = categoryLoadState.failure.localizedMessage
                        ?: stringResource(R.string.state_categories_error_subtitle),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useTwoColumns = maxWidth >= 600.dp
                if (useTwoColumns) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        categories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { category ->
                                    CategoryGatewayTile(
                                        type = category.contentType,
                                        count = categoryCounts[category.contentType] ?: 0,
                                        spotlightTitle = null,
                                        onClick = { onOpenCategory(category.contentType) },
                                        titleOverride = category.localizedTitle(isKannada),
                                        descriptionOverride = category.localizedDescription(isKannada),
                                        testTag = "home_category_${category.id}",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.forEach { category ->
                            CategoryGatewayTile(
                                type = category.contentType,
                                count = categoryCounts[category.contentType] ?: 0,
                                spotlightTitle = null,
                                onClick = { onOpenCategory(category.contentType) },
                                titleOverride = category.localizedTitle(isKannada),
                                descriptionOverride = category.localizedDescription(isKannada),
                                testTag = "home_category_${category.id}",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowHackBitsSection(
    onOpenChannel: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("follow_section"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.section_follow_brand),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.follow_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChannelLinkTile(
                    icon = Icons.Rounded.PlayCircle,
                    label = stringResource(R.string.channel_youtube),
                    onClick = { onOpenChannel("https://www.youtube.com/@HackBitsKannada") },
                    modifier = Modifier.weight(1f),
                )
                ChannelLinkTile(
                    icon = Icons.Rounded.Code,
                    label = stringResource(R.string.channel_github),
                    onClick = { onOpenChannel("https://github.com/hackbitskannada") },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChannelLinkTile(
                    icon = Icons.Rounded.Forum,
                    label = stringResource(R.string.channel_telegram),
                    onClick = { onOpenChannel("https://t.me/hackbitskannada") },
                    modifier = Modifier.weight(1f),
                )
                ChannelLinkTile(
                    icon = Icons.Rounded.Newspaper,
                    label = stringResource(R.string.channel_web),
                    onClick = { onOpenChannel("https://hackbitskannada.in") },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HomeLatestResourcesSection(
    resources: List<com.example.domain.models.ContentItem>,
    categories: List<com.example.domain.models.CategoryRecord>,
    loadState: ResourceLoadState,
    categoryLoadState: ResourceLoadState,
    bookmarkedIds: Set<String>,
    isKannada: Boolean,
    onOpenContent: (String) -> Unit,
    onOpenCategory: (ContentType) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val duplicateUnavailableWithCategories = categories.isEmpty() && (
        (categoryLoadState is ResourceLoadState.NotConfigured && loadState is ResourceLoadState.NotConfigured) ||
            (categoryLoadState is ResourceLoadState.Offline && loadState is ResourceLoadState.Offline) ||
            (
                (categoryLoadState is ResourceLoadState.Idle || categoryLoadState is ResourceLoadState.Loading) &&
                    (loadState is ResourceLoadState.Idle || loadState is ResourceLoadState.Loading)
                )
        )

    if (resources.isEmpty() && duplicateUnavailableWithCategories) {
        return
    }

    val categoriesById = categories.associateBy { it.id }
    val categoriesByType = categories.associateBy { it.contentType }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_latest_resources_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(
            title = stringResource(R.string.section_latest_resources),
            actionLabel = if (resources.isNotEmpty()) stringResource(R.string.action_see_all) else null,
            onAction = if (resources.isNotEmpty()) {
                { onOpenCategory(resources.first().type) }
            } else {
                null
            },
        )

        if (resources.isEmpty()) {
            when (loadState) {
                ResourceLoadState.Idle,
                ResourceLoadState.Loading -> LoadingStateView(
                    modifier = Modifier.testTag("home_latest_resources_loading"),
                )

                ResourceLoadState.NotConfigured -> SupabaseNotConfiguredView(
                    onRetry = onRetry,
                )

                is ResourceLoadState.Offline -> OfflineStateView(
                    onRetry = onRetry,
                )

                is ResourceLoadState.Error -> ErrorStateView(
                    subtitle = loadState.failure.localizedMessage
                        ?: stringResource(R.string.state_error_subtitle),
                    onAction = onRetry,
                    modifier = Modifier.testTag("home_latest_resources_error"),
                )

                ResourceLoadState.Ready -> EmptyStateView(
                    title = stringResource(R.string.state_empty_published_title),
                    subtitle = stringResource(R.string.state_empty_published_subtitle),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                    modifier = Modifier.testTag("home_latest_resources_empty"),
                )
            }
        } else {
            if (loadState is ResourceLoadState.Error) {
                InlineStatusBanner(
                    message = loadState.failure.localizedMessage
                        ?: stringResource(R.string.state_error_subtitle),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                resources.forEach { item ->
                    val matchedCategory = item.categoryId?.let { categoriesById[it] }
                        ?: categoriesByType[item.type]
                    val categoryLabel = matchedCategory?.localizedTitle(isKannada)
                        ?: item.track?.localizedLabel()

                    CatalogListingCard(
                        item = item,
                        isKannada = isKannada,
                        isBookmarked = bookmarkedIds.contains(item.id),
                        onOpen = { onOpenContent(item.id) },
                        onToggleBookmark = { onToggleBookmark(item.id) },
                        categoryLabel = categoryLabel,
                        cardTestTag = "latest_resource_${item.id}",
                    )
                }
            }
        }
    }
}
