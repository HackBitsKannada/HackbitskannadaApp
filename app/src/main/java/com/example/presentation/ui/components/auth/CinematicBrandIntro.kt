package com.example.presentation.ui.components.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.presentation.ui.theme.EditorialSerifLatin
import com.example.presentation.ui.theme.TechMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HACKBITS_LETTERS = "HACKBITS"

private data class IntroParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val primaryColor: Boolean,
)

private val INTRO_PARTICLES = listOf(
    IntroParticle(0.18f, 0.26f, 2.5f, true),
    IntroParticle(0.82f, 0.24f, 2.0f, false),
    IntroParticle(0.28f, 0.34f, 1.8f, false),
    IntroParticle(0.74f, 0.36f, 2.4f, true),
    IntroParticle(0.15f, 0.68f, 2.2f, false),
    IntroParticle(0.84f, 0.65f, 2.6f, false),
    IntroParticle(0.34f, 0.75f, 2.0f, true),
    IntroParticle(0.68f, 0.74f, 1.8f, false),
)

/**
 * Optional, skippable ~2.3s cinematic brand introduction for HackBitsKannada:
 * 1. Background + tech particles fade in
 * 2. HACKBITS letters stagger into place
 * 3. KANNADA brand text reveals beside vertical Vermilion divider
 * 4. Vermilion underline draws left-to-right
 * 5. Tagline types in smoothly ("Your next idea starts here.")
 * 6. Calls onFinished to transition smoothly into LoginScreen
 */
@Composable
fun CinematicBrandIntro(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()

    LaunchedEffect(visible, reducedMotion) {
        if (visible && reducedMotion) {
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible && !reducedMotion,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(360, easing = FastOutSlowInEasing)),
        modifier = modifier.fillMaxSize(),
    ) {
        val bgAlpha = remember { Animatable(0f) }
        val particleAlpha = remember { Animatable(0f) }
        val letterProgress = remember { List(HACKBITS_LETTERS.length) { Animatable(0f) } }
        val kannadaProgress = remember { Animatable(0f) }
        val underlineProgress = remember { Animatable(0f) }
        val taglineText = stringResource(R.string.auth_intro_tagline)
        var typedLength by remember { mutableIntStateOf(0) }

        LaunchedEffect(taglineText) {
            bgAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            launch {
                particleAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
            letterProgress.forEachIndexed { index, anim ->
                launch {
                    delay(index * 42L)
                    anim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                }
            }
            delay(360L)
            launch {
                kannadaProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            }
            delay(180L)
            underlineProgress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            for (i in 1..taglineText.length) {
                typedLength = i
                delay(24L)
            }
            delay(480L)
            onFinished()
        }

        val background = MaterialTheme.colorScheme.background
        val primary = MaterialTheme.colorScheme.primary
        val secondary = MaterialTheme.colorScheme.secondary
        val onBackground = MaterialTheme.colorScheme.onBackground
        val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background.copy(alpha = bgAlpha.value))
                .safeDrawingPadding()
                .testTag("cinematic_brand_intro"),
        ) {
            // Subtle floating tech particles behind wordmark
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = particleAlpha.value },
            ) {
                for (particle in INTRO_PARTICLES) {
                    val cx = size.width * particle.xFraction
                    val cy = size.height * particle.yFraction
                    drawCircle(
                        color = if (particle.primaryColor) primary.copy(alpha = 0.45f) else secondary.copy(alpha = 0.42f),
                        radius = particle.radiusDp.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }
            }

            // Skip control in top-right
            TextButton(
                onClick = onFinished,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = 48.dp)
                    .testTag("intro_skip_button"),
            ) {
                Text(
                    text = stringResource(R.string.auth_intro_skip),
                    style = MaterialTheme.typography.labelLarge,
                    color = onSurfaceVariant,
                )
            }

            // Centered animated HACKBITS | KANNADA reveal + self-drawing underline + typewriter tagline
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        HACKBITS_LETTERS.forEachIndexed { idx, ch ->
                            val progress = letterProgress[idx].value
                            Text(
                                text = ch.toString(),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = EditorialSerifLatin,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
                                color = onBackground,
                                modifier = Modifier.graphicsLayer {
                                    alpha = progress
                                    translationY = (1f - progress) * 26f
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(26.dp)
                            .graphicsLayer {
                                alpha = kannadaProgress.value
                                scaleY = kannadaProgress.value
                            }
                            .background(primary),
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = stringResource(R.string.auth_intro_brand_kannada),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = EditorialSerifLatin,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = primary,
                        modifier = Modifier.graphicsLayer {
                            alpha = kannadaProgress.value
                            translationX = (1f - kannadaProgress.value) * 24f
                        },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Self-drawing Vermilion underline
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(4.dp),
                ) {
                    val endX = size.width * underlineProgress.value
                    if (endX > 0f) {
                        drawLine(
                            color = primary,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(endX, size.height / 2f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = taglineText.take(typedLength),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = TechMonoFontFamily,
                        letterSpacing = 0.2.sp,
                    ),
                    color = onSurfaceVariant,
                    modifier = Modifier.heightIn(min = 24.dp),
                )
            }
        }
    }
}
