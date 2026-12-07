package com.example.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.presentation.viewmodels.UiFeedbackEvent
import kotlinx.coroutines.flow.Flow

@Composable
fun CollectFeedbackEvents(
    events: Flow<UiFeedbackEvent>,
    onShowMessage: (String) -> Unit,
    onShowAuthRequired: ((String) -> Unit)? = null,
) {
    val msgBookmarked = stringResource(R.string.msg_bookmarked)
    val msgUnbookmarked = stringResource(R.string.msg_unbookmarked)
    val msgAuthRequired = stringResource(R.string.auth_required_bookmarks)
    val msgOffline = stringResource(R.string.msg_offline_action)
    val msgNotConfigured = stringResource(R.string.msg_supabase_not_configured)

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                UiFeedbackEvent.Bookmarked -> onShowMessage(msgBookmarked)
                UiFeedbackEvent.Unbookmarked -> onShowMessage(msgUnbookmarked)
                UiFeedbackEvent.AuthRequiredForBookmarks -> {
                    if (onShowAuthRequired != null) {
                        onShowAuthRequired(msgAuthRequired)
                    } else {
                        onShowMessage(msgAuthRequired)
                    }
                }
                UiFeedbackEvent.Offline -> onShowMessage(msgOffline)
                UiFeedbackEvent.NotConfigured -> onShowMessage(msgNotConfigured)
                is UiFeedbackEvent.Error -> onShowMessage(event.message)
            }
        }
    }
}
