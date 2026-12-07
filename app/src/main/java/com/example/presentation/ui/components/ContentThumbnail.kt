package com.example.presentation.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.domain.models.ContentItem

@Composable
fun ResourceThumbnailImage(
    item: ContentItem,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val fallbackPainter = painterResource(id = item.thumbnailArt.toDrawableRes())
    val remoteUrl = item.thumbnailUrl
    if (!remoteUrl.isNullOrBlank()) {
        AsyncImage(
            model = remoteUrl,
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        Image(
            painter = fallbackPainter,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    }
}
