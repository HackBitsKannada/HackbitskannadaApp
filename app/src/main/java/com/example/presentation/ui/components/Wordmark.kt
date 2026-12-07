package com.example.presentation.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.models.ContentLanguage
import com.example.domain.models.ContentType
import com.example.domain.models.DifficultyLevel
import com.example.domain.models.TechTrack
import com.example.domain.models.ThumbnailArt
import com.example.presentation.ui.theme.EditorialSerifKannada
import com.example.presentation.ui.theme.EditorialSerifLatin

@Composable
fun HackBitsWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.brand_wordmark_hackbits),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = EditorialSerifLatin,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = stringResource(R.string.brand_wordmark_kannada),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = EditorialSerifKannada,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@DrawableRes
fun ThumbnailArt.toDrawableRes(): Int = when (this) {
    ThumbnailArt.EDITORIAL_HERO -> R.drawable.img_editorial_hero
    ThumbnailArt.VIDEO_CRAFT -> R.drawable.img_thumb_video
    ThumbnailArt.SECURITY_LAB -> R.drawable.img_thumb_security
    ThumbnailArt.EBOOK_EDITION -> R.drawable.img_thumb_ebook
}

@Composable
fun ContentType.localizedLabel(): String = when (this) {
    ContentType.VIDEO -> stringResource(R.string.category_videos)
    ContentType.TOOL -> stringResource(R.string.category_tools)
    ContentType.EBOOK -> stringResource(R.string.category_ebooks)
    ContentType.APPLICATION -> stringResource(R.string.category_apps)
}

@Composable
fun TechTrack.localizedLabel(): String = when (this) {
    TechTrack.ANDROID -> stringResource(R.string.track_android)
    TechTrack.CYBERSECURITY -> stringResource(R.string.track_cybersecurity)
    TechTrack.LINUX -> stringResource(R.string.track_linux)
    TechTrack.PYTHON -> stringResource(R.string.track_python)
    TechTrack.WEB -> stringResource(R.string.track_web)
}

@Composable
fun DifficultyLevel.localizedLabel(): String = when (this) {
    DifficultyLevel.BEGINNER -> stringResource(R.string.filter_beginner)
    DifficultyLevel.INTERMEDIATE -> stringResource(R.string.filter_intermediate)
    DifficultyLevel.ADVANCED -> stringResource(R.string.filter_advanced)
}

@Composable
fun ContentLanguage.localizedLabel(isKannadaUi: Boolean): String = when (this) {
    ContentLanguage.KANNADA -> stringResource(R.string.filter_kannada)
    ContentLanguage.ENGLISH -> stringResource(R.string.filter_english)
    ContentLanguage.BILINGUAL -> if (isKannadaUi) "ಕನ್ನಡ + EN" else "KN + EN"
}

fun openExternalUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
