package com.example.presentation.viewmodels

import com.example.domain.models.BackendFailure

sealed interface UiFeedbackEvent {
    data object Bookmarked : UiFeedbackEvent
    data object Unbookmarked : UiFeedbackEvent
    data object AuthRequiredForBookmarks : UiFeedbackEvent
    data object Offline : UiFeedbackEvent
    data object NotConfigured : UiFeedbackEvent
    data class Error(val message: String) : UiFeedbackEvent
}

fun BackendFailure.toFeedbackEvent(): UiFeedbackEvent = when (this) {
    BackendFailure.AuthRequired -> UiFeedbackEvent.AuthRequiredForBookmarks
    BackendFailure.Offline -> UiFeedbackEvent.Offline
    BackendFailure.NotConfigured -> UiFeedbackEvent.NotConfigured
    else -> UiFeedbackEvent.Error(localizedMessage ?: message ?: "Request failed")
}
