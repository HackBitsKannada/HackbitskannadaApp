package com.example.presentation.ui.components.auth

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.presentation.ui.theme.TechMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class NetworkNodeSeed(
    val baseX: Float,
    val baseY: Float,
    val radiusDp: Float,
    val speedX: Float,
    val speedY: Float,
    val phase: Float,
    val usePrimaryAccent: Boolean,
)

private data class FloatingSymbolSeed(
    val text: String,
    val baseX: Float,
    val baseY: Float,
    val driftSpeed: Float,
    val phase: Float,
    val depth: Float,
)

private val NETWORK_NODES = listOf(
    NetworkNodeSeed(0.14f, 0.16f, 3.2f, 0.22f, 0.18f, 0.2f, true),
    NetworkNodeSeed(0.38f, 0.11f, 2.4f, 0.17f, 0.23f, 1.3f, false),
    NetworkNodeSeed(0.66f, 0.18f, 3.0f, 0.19f, 0.16f, 2.5f, false),
    NetworkNodeSeed(0.86f, 0.14f, 2.6f, 0.21f, 0.14f, 3.6f, true),
    NetworkNodeSeed(0.22f, 0.36f, 2.5f, 0.15f, 0.21f, 4.1f, false),
    NetworkNodeSeed(0.54f, 0.33f, 2.8f, 0.18f, 0.15f, 5.0f, false),
    NetworkNodeSeed(0.81f, 0.39f, 3.1f, 0.16f, 0.22f, 0.8f, false),
    NetworkNodeSeed(0.11f, 0.62f, 2.8f, 0.20f, 0.19f, 2.9f, false),
    NetworkNodeSeed(0.42f, 0.58f, 2.3f, 0.14f, 0.24f, 1.8f, true),
    NetworkNodeSeed(0.72f, 0.64f, 2.9f, 0.22f, 0.13f, 4.7f, false),
    NetworkNodeSeed(0.90f, 0.72f, 2.4f, 0.18f, 0.20f, 3.1f, false),
    NetworkNodeSeed(0.26f, 0.84f, 3.2f, 0.16f, 0.17f, 5.6f, false),
    NetworkNodeSeed(0.58f, 0.87f, 2.6f, 0.21f, 0.19f, 0.5f, true),
    NetworkNodeSeed(0.84f, 0.90f, 2.9f, 0.15f, 0.22f, 2.2f, false),
)

private val FLOATING_SYMBOLS = listOf(
    FloatingSymbolSeed("{ }", 0.12f, 0.24f, 0.32f, 0.4f, 0.8f),
    FloatingSymbolSeed("</>", 0.82f, 0.21f, 0.27f, 1.9f, 1.1f),
    FloatingSymbolSeed("01", 0.24f, 0.50f, 0.35f, 3.2f, 0.6f),
    FloatingSymbolSeed("λ", 0.86f, 0.52f, 0.25f, 4.4f, 1.0f),
    FloatingSymbolSeed("#!", 0.18f, 0.78f, 0.30f, 2.1f, 0.9f),
    FloatingSymbolSeed("fn()", 0.74f, 0.80f, 0.28f, 5.1f, 0.7f),
)

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        val disabledByO = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            !ValueAnimator.areAnimatorsEnabled()
        } else {
            false
        }
        scale == 0f || disabledByO
    }
}

/**
 * Lightweight lifecycle-aware Jetpack Compose Canvas background featuring:
 * - Connected network nodes & animated proximity links
 * - Floating monospace programming symbols
 * - Subtle parallax tied to scroll offset
 * - Non-blocking touch-reactive ripple wave
 * - Zero background CPU drain (pauses automatically when not RESUMED)
 */
@Composable
fun AuthAnimatedBackground(
    scrollOffsetPx: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isResumed, reducedMotion) {
        if (!isResumed || reducedMotion) return@LaunchedEffect
        var lastFrameMs = withFrameMillis { it }
        while (true) {
            withFrameMillis { nowMs ->
                val delta = ((nowMs - lastFrameMs).coerceIn(0L, 64L)) / 1000f
                lastFrameMs = nowMs
                timeSec += delta
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var rippleCenter by remember { mutableStateOf<Offset?>(null) }
    val rippleProgress = remember { Animatable(0f) }

    val background = MaterialTheme.colorScheme.background
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainer
    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outline

    val textMeasurer = rememberTextMeasurer()
    val symbolColor = outlineColor.copy(alpha = 0.55f)
    val symbolStyle = remember(symbolColor) {
        TextStyle(
            fontFamily = TechMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = symbolColor,
        )
    }
    val measuredSymbols = remember(textMeasurer, symbolStyle) {
        FLOATING_SYMBOLS.map { seed ->
            seed to textMeasurer.measure(seed.text, style = symbolStyle)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(reducedMotion) {
                if (reducedMotion) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    rippleCenter = down.position
                    coroutineScope.launch {
                        rippleProgress.snapTo(0f)
                        rippleProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                        )
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Base warm background + gentle editorial ambient wash (no purple gradients)
            drawRect(color = background)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryAccent.copy(alpha = 0.08f),
                        background.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.85f, h * 0.15f),
                    radius = maxOf(w, h) * 0.65f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.07f),
                        surfaceContainer.copy(alpha = 0f),
                    ),
                    center = Offset(w * 0.12f, h * 0.85f),
                    radius = maxOf(w, h) * 0.6f,
                ),
            )

            // Subtle architectural dot grid with parallax
            val gridGap = 42.dp.toPx()
            val parallaxGridY = -(scrollOffsetPx * 0.06f) % gridGap
            val dotRadius = 1.dp.toPx()
            val dotColor = outlineColor.copy(alpha = 0.28f)
            var gx = gridGap * 0.5f
            while (gx < w) {
                var gy = gridGap * 0.5f + parallaxGridY
                while (gy < h) {
                    if (gy >= 0f) {
                        drawCircle(color = dotColor, radius = dotRadius, center = Offset(gx, gy))
                    }
                    gy += gridGap
                }
                gx += gridGap
            }

            // Animated floating programming symbols
            measuredSymbols.forEach { (seed, layout) ->
                val driftY = sin(timeSec * seed.driftSpeed + seed.phase) * 14.dp.toPx()
                val driftX = cos(timeSec * (seed.driftSpeed * 0.7f) + seed.phase) * 8.dp.toPx()
                val parallaxY = -(scrollOffsetPx * 0.12f * seed.depth)
                val sx = (seed.baseX * w + driftX).coerceIn(12f, (w - layout.size.width - 12f).coerceAtLeast(12f))
                val sy = (seed.baseY * h + driftY + parallaxY)
                if (sy in -40f..(h + 40f)) {
                    val pulseAlpha = 0.45f + 0.25f * sin(timeSec * 1.1f + seed.phase)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(sx, sy),
                        alpha = pulseAlpha.coerceIn(0.2f, 0.75f),
                    )
                }
            }

            // Network nodes + animated connecting lines
            val maxLinkDist = 148.dp.toPx()
            val computedPositions = ArrayList<Offset>(NETWORK_NODES.size)
            val parallaxNodeY = -(scrollOffsetPx * 0.18f)

            for (node in NETWORK_NODES) {
                val nx = node.baseX * w + sin(timeSec * node.speedX + node.phase) * 20.dp.toPx()
                val ny = node.baseY * h + cos(timeSec * node.speedY + node.phase) * 18.dp.toPx() + parallaxNodeY
                computedPositions.add(Offset(nx, ny))
            }

            for (i in 0 until computedPositions.size) {
                val p1 = computedPositions[i]
                for (j in i + 1 until computedPositions.size) {
                    val p2 = computedPositions[j]
                    val dist = hypot(p1.x - p2.x, p1.y - p2.y)
                    if (dist < maxLinkDist) {
                        val factor = 1f - (dist / maxLinkDist)
                        drawLine(
                            color = secondaryAccent.copy(alpha = (factor * 0.22f).coerceIn(0f, 0.25f)),
                            start = p1,
                            end = p2,
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }
            }

            for (i in 0 until NETWORK_NODES.size) {
                val node = NETWORK_NODES[i]
                val center = computedPositions[i]
                val nodeColor = if (node.usePrimaryAccent) primaryAccent else secondaryAccent
                val pulse = 0.75f + 0.25f * sin((timeSec * 1.5f + node.phase) * PI.toFloat() * 0.5f)
                drawCircle(
                    color = nodeColor.copy(alpha = 0.35f * pulse),
                    radius = node.radiusDp.dp.toPx(),
                    center = center,
                )
            }

            // Touch-reactive editorial ripple wave
            val tapCenter = rippleCenter
            val progress = rippleProgress.value
            if (tapCenter != null && progress > 0f && progress < 1f) {
                val maxR = 135.dp.toPx()
                val currentR = maxR * progress
                val alpha = (1f - progress) * 0.28f
                drawCircle(
                    color = primaryAccent.copy(alpha = alpha),
                    radius = currentR,
                    center = tapCenter,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                if (progress > 0.18f) {
                    val innerAlpha = (1f - progress) * 0.16f
                    drawCircle(
                        color = secondaryAccent.copy(alpha = innerAlpha),
                        radius = currentR * 0.62f,
                        center = tapCenter,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
        }

        content()
    }
}
