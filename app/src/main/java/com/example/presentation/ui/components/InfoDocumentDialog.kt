package com.example.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

enum class InfoDocumentType {
    SUPPORT,
    ABOUT,
    PRIVACY,
    TERMS,
}

@Composable
fun InfoDocumentDialog(
    documentType: InfoDocumentType,
    onDismiss: () -> Unit,
    onContactSupport: (() -> Unit)? = null,
) {
    val title = when (documentType) {
        InfoDocumentType.SUPPORT -> stringResource(R.string.doc_support_title)
        InfoDocumentType.ABOUT -> stringResource(R.string.doc_about_title)
        InfoDocumentType.PRIVACY -> stringResource(R.string.doc_privacy_title)
        InfoDocumentType.TERMS -> stringResource(R.string.doc_terms_title)
    }
    val body = when (documentType) {
        InfoDocumentType.SUPPORT -> stringResource(R.string.doc_support_body)
        InfoDocumentType.ABOUT -> stringResource(R.string.doc_about_body)
        InfoDocumentType.PRIVACY -> stringResource(R.string.doc_privacy_body)
        InfoDocumentType.TERMS -> stringResource(R.string.doc_terms_body)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(text = stringResource(R.string.action_close))
            }
        },
        dismissButton = if (documentType == InfoDocumentType.SUPPORT && onContactSupport != null) {
            {
                TextButton(onClick = onContactSupport) {
                    Text(text = stringResource(R.string.action_open_email))
                }
            }
        } else {
            null
        },
    )
}
