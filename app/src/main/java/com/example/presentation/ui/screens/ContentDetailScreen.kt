package com.example.presentation.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.models.ContentItem
import com.example.presentation.ui.components.EditorialSecondaryButton
import com.example.presentation.ui.components.EditorialTopBar
import com.example.presentation.ui.components.ErrorStateView
import com.example.presentation.ui.components.LoadingStateView
import com.example.presentation.ui.components.OfflineStateView
import com.example.presentation.ui.components.PriceBadge
import com.example.presentation.ui.components.ResourceThumbnailImage
import com.example.presentation.ui.components.SupabaseNotConfiguredView
import com.example.presentation.ui.components.localizedLabel
import com.example.presentation.ui.components.openExternalUrl
import com.example.presentation.viewmodels.DetailMessage
import com.example.presentation.viewmodels.DetailUiState
import com.example.presentation.viewmodels.DetailViewModel

@Composable
fun ContentDetailScreen(
    viewModel: DetailViewModel,
    isKannada: Boolean,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onShowAuthRequired: ((String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val msgBookmarked = stringResource(R.string.msg_bookmarked)
    val msgUnbookmarked = stringResource(R.string.msg_unbookmarked)
    val msgSaved = stringResource(R.string.msg_saved)
    val msgUnsaved = stringResource(R.string.msg_unsaved)
    val msgNoBrowser = stringResource(R.string.msg_no_browser)
    val msgAuthRequired = stringResource(R.string.auth_required_bookmarks)
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgNotConfigured = stringResource(R.string.msg_supabase_not_configured)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            when (message) {
                DetailMessage.Bookmarked -> onShowMessage(msgBookmarked)
                DetailMessage.Unbookmarked -> onShowMessage(msgUnbookmarked)
                DetailMessage.Saved -> onShowMessage(msgSaved)
                DetailMessage.Unsaved -> onShowMessage(msgUnsaved)
                DetailMessage.AuthRequired -> {
                    if (onShowAuthRequired != null) {
                        onShowAuthRequired(msgAuthRequired)
                    } else {
                        onShowMessage(msgAuthRequired)
                    }
                }
                DetailMessage.Offline -> onShowMessage(msgOffline)
                DetailMessage.NotConfigured -> onShowMessage(msgNotConfigured)
                is DetailMessage.Error -> onShowMessage(message.message)
            }
        }
    }

    val item = state.item
    val categoryTitle = state.category?.localizedTitle(isKannada)?.takeIf { it.isNotBlank() }
    val topBarTitle = categoryTitle ?: item?.type?.localizedLabel() ?: stringResource(R.string.detail_overview)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EditorialTopBar(
                title = topBarTitle,
                onBack = onBack,
                backTestTag = "detail_back_button",
                actions = {
                    if (item != null) {
                        IconButton(
                            onClick = viewModel::toggleSaved,
                            modifier = Modifier.testTag("detail_save_button"),
                        ) {
                            Icon(
                                imageVector = if (state.isSaved) Icons.Rounded.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                                contentDescription = stringResource(R.string.cd_save_resource),
                                tint = if (state.isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = viewModel::toggleBookmark,
                            modifier = Modifier.testTag("detail_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = if (state.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareBody = buildString {
                                    append("${item.localizedTitle(isKannada)} — HackBitsKannada")
                                    if (item.externalUrl.isNotBlank()) {
                                        append("\n${item.externalUrl}")
                                    }
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                val chooser = Intent.createChooser(shareIntent, null).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(chooser)
                                } catch (_: Exception) {
                                    onShowMessage(msgNoBrowser)
                                }
                            },
                            modifier = Modifier.testTag("detail_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.cd_share),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val useTwoPane = maxWidth >= 720.dp

            when {
                state.isLoading -> {
                    LoadingStateView(
                        modifier = Modifier.testTag("detail_loading"),
                    )
                }

                state.isNotConfigured -> {
                    SupabaseNotConfiguredView(
                        onRetry = viewModel::refreshDetail,
                        modifier = Modifier
                            .padding(20.dp)
                            .testTag("detail_not_configured"),
                    )
                }

                state.isOffline -> {
                    OfflineStateView(
                        onRetry = viewModel::refreshDetail,
                        modifier = Modifier
                            .padding(20.dp)
                            .testTag("detail_offline"),
                    )
                }

                state.errorMessage != null -> {
                    ErrorStateView(
                        subtitle = state.errorMessage ?: stringResource(R.string.state_error_subtitle),
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = viewModel::refreshDetail,
                        modifier = Modifier
                            .padding(20.dp)
                            .testTag("detail_error"),
                    )
                }

                state.isNotFound || item == null -> {
                    ErrorStateView(
                        title = stringResource(R.string.state_not_found_title),
                        subtitle = stringResource(R.string.state_not_found_subtitle),
                        actionLabel = stringResource(R.string.action_go_back),
                        onAction = onBack,
                        modifier = Modifier
                            .padding(20.dp)
                            .testTag("detail_not_found"),
                    )
                }

                useTwoPane -> {
                    val priceDisplayText = resolvePriceDisplayText(item)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)
                            .testTag("detail_content_list"),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(0.95f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    DetailThumbnail(item = item, isKannada = isKannada)
                                    if (item.externalUrl.isNotBlank()) {
                                        DetailExternalLinkAction(
                                            onOpenLink = {
                                                if (!openExternalUrl(context, item.externalUrl)) {
                                                    onShowMessage(msgNoBrowser)
                                                }
                                            },
                                        )
                                    }
                                    DetailSpecificationsCard(
                                        item = item,
                                        categoryTitle = categoryTitle,
                                        isKannada = isKannada,
                                        priceDisplayText = priceDisplayText,
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1.05f),
                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    DetailHeaderSection(
                                        item = item,
                                        state = state,
                                        categoryTitle = categoryTitle,
                                        isKannada = isKannada,
                                    )
                                    DetailBodySection(item = item, isKannada = isKannada)
                                }
                            }
                        }
                    }
                }

                else -> {
                    val priceDisplayText = resolvePriceDisplayText(item)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .testTag("detail_content_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        item { DetailThumbnail(item = item, isKannada = isKannada) }
                        item {
                            DetailHeaderSection(
                                item = item,
                                state = state,
                                categoryTitle = categoryTitle,
                                isKannada = isKannada,
                            )
                        }
                        if (item.externalUrl.isNotBlank()) {
                            item {
                                DetailExternalLinkAction(
                                    onOpenLink = {
                                        if (!openExternalUrl(context, item.externalUrl)) {
                                            onShowMessage(msgNoBrowser)
                                        }
                                    },
                                )
                            }
                        }
                        item {
                            DetailSpecificationsCard(
                                item = item,
                                categoryTitle = categoryTitle,
                                isKannada = isKannada,
                                priceDisplayText = priceDisplayText,
                            )
                        }
                        item { DetailBodySection(item = item, isKannada = isKannada) }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun resolvePriceDisplayText(item: ContentItem): String = if (item.isFree) {
    stringResource(R.string.filter_free)
} else {
    stringResource(R.string.detail_price_label, item.formatInrAmount())
}

@Composable
private fun DetailThumbnail(item: ContentItem, isKannada: Boolean) {
    ResourceThumbnailImage(
        item = item,
        contentDescription = item.localizedTitle(isKannada),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium)
            .testTag("detail_thumbnail"),
        contentScale = ContentScale.Crop,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeaderSection(
    item: ContentItem,
    state: DetailUiState,
    categoryTitle: String?,
    isKannada: Boolean,
) {
    val typeLabel = item.type.localizedLabel()
    val overlineParts = buildList {
        categoryTitle?.let { add(it) }
        if (categoryTitle == null || !categoryTitle.equals(typeLabel, ignoreCase = true)) {
            add(typeLabel)
        }
        item.track?.localizedLabel()?.let { add(it) }
    }
    val subtitleText = item.localizedSubtitle(isKannada)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = overlineParts.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            PriceBadge(
                priceInr = item.priceInr,
                modifier = Modifier.testTag("detail_price_badge"),
            )
        }

        Text(
            text = item.localizedTitle(isKannada),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("detail_title"),
        )

        if (subtitleText.isNotBlank()) {
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("detail_subtitle"),
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(
                text = if (item.isFree) {
                    stringResource(R.string.access_free_open)
                } else {
                    stringResource(R.string.detail_price_label, item.formatInrAmount())
                },
                highlight = item.isFree,
            )
            if (state.isSaved) {
                StatusPill(text = stringResource(R.string.detail_saved_badge), highlight = false)
            }
            if (state.isBookmarked) {
                StatusPill(text = stringResource(R.string.detail_bookmarked_badge), highlight = false)
            }
        }
    }
}

@Composable
private fun DetailExternalLinkAction(
    onOpenLink: () -> Unit,
) {
    EditorialSecondaryButton(
        label = stringResource(R.string.detail_open_link),
        icon = Icons.AutoMirrored.Rounded.OpenInNew,
        onClick = onOpenLink,
        modifier = Modifier.testTag("detail_external_link_button"),
    )
}

@Composable
private fun DetailSpecificationsCard(
    item: ContentItem,
    categoryTitle: String?,
    isKannada: Boolean,
    priceDisplayText: String,
) {
    val formatAndMetric = listOfNotNull(
        item.formatLabel.takeIf { it.isNotBlank() },
        item.metricLabel.takeIf { it.isNotBlank() },
    ).joinToString(" • ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_specs_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_specs),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            categoryTitle?.let { category ->
                SpecRow(stringResource(R.string.detail_category), category)
            }
            SpecRow(stringResource(R.string.detail_content_type), item.type.localizedLabel())
            SpecRow(stringResource(R.string.detail_price), priceDisplayText)
            if (item.author.isNotBlank()) {
                SpecRow(stringResource(R.string.detail_author), item.author)
            }
            item.level?.let { level ->
                SpecRow(stringResource(R.string.detail_level), level.localizedLabel())
            }
            item.language?.let { language ->
                SpecRow(stringResource(R.string.detail_language), language.localizedLabel(isKannada))
            }
            item.track?.let { track ->
                SpecRow(stringResource(R.string.detail_track), track.localizedLabel())
            }
            if (item.publishedDate.isNotBlank()) {
                SpecRow(stringResource(R.string.detail_published), item.publishedDate)
            }
            if (formatAndMetric.isNotBlank()) {
                SpecRow(stringResource(R.string.detail_format), formatAndMetric)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailBodySection(item: ContentItem, isKannada: Boolean) {
    val summaryText = item.localizedSummary(isKannada)
    val descriptionText = item.localizedDescription(isKannada)
    val highlights = item.localizedHighlights(isKannada)

    if (summaryText.isBlank() && descriptionText.isBlank() && highlights.isEmpty() && item.tags.isEmpty()) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (summaryText.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.detail_summary),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("detail_summary_text"),
                )
            }
        }

        if (descriptionText.isNotBlank() && descriptionText != summaryText) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.detail_overview),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = descriptionText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("detail_description_text"),
                )
            }
        }

        if (highlights.isNotEmpty()) {
            Column(
                modifier = Modifier.testTag("detail_highlights_section"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.detail_highlights),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                highlights.forEachIndexed { idx, bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = String.format("%02d", idx + 1),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (item.tags.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.testTag("detail_tags_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.tags.forEach { tag ->
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, highlight: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (highlight) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
