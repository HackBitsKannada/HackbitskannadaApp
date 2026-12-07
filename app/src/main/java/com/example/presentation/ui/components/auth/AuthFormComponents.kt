package com.example.presentation.ui.components.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.presentation.ui.theme.TechMonoFontFamily
import com.example.presentation.viewmodels.AuthViewModel
import com.example.presentation.viewmodels.SubmitVisualState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive animated text input with focus scale/border transition,
 * horizontal error shake on invalid submit, live validity badge, and
 * animated password visibility control.
 */
@Composable
fun AnimatedTechTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    isValid: Boolean = false,
    shakeKey: Int = 0,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    inputTestTag: String = "",
    errorTestTag: String = "",
    toggleTestTag: String = "",
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(shakeKey, errorText) {
        if (!reducedMotion && shakeKey > 0 && !errorText.isNullOrBlank()) {
            val offsets = listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)
            for (target in offsets) {
                shakeOffset.animateTo(target, tween(durationMillis = 48))
            }
        }
    }

    val focusScale by animateFloatAsState(
        targetValue = if (isFocused && !reducedMotion) 1.012f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "fieldFocusScale",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            !errorText.isNullOrBlank() -> MaterialTheme.colorScheme.error
            isFocused -> MaterialTheme.colorScheme.secondary
            isValid -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(220),
        label = "fieldBorderColor",
    )

    val leadingTint by animateColorAsState(
        targetValue = when {
            !errorText.isNullOrBlank() -> MaterialTheme.colorScheme.error
            isFocused -> MaterialTheme.colorScheme.secondary
            isValid -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "fieldIconTint",
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = borderColor,
        unfocusedBorderColor = borderColor,
        errorBorderColor = MaterialTheme.colorScheme.error,
        focusedLabelColor = MaterialTheme.colorScheme.secondary,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            leadingIcon = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint,
                )
            },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AnimatedVisibility(
                        visible = isValid && errorText.isNullOrBlank(),
                        enter = scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    if (isPassword && onTogglePasswordVisibility != null) {
                        val iconRotation by animateFloatAsState(
                            targetValue = if (passwordVisible) 180f else 0f,
                            animationSpec = tween(220),
                            label = "pwdEyeRotate",
                        )
                        IconButton(
                            onClick = onTogglePasswordVisibility,
                            modifier = Modifier
                                .size(48.dp)
                                .let { if (toggleTestTag.isNotEmpty()) it.testTag(toggleTestTag) else it },
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = stringResource(R.string.auth_cd_toggle_password),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.graphicsLayer { rotationY = iconRotation },
                            )
                        }
                    }
                }
            },
            isError = !errorText.isNullOrBlank(),
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = fieldColors,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .let { if (inputTestTag.isNotEmpty()) it.testTag(inputTestTag) else it },
        )

        AnimatedVisibility(
            visible = !errorText.isNullOrBlank(),
            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(150)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(start = 4.dp, top = 2.dp)
                    .let { if (errorTestTag.isNotEmpty()) it.testTag(errorTestTag) else it },
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/**
 * Animated 4-segment password strength indicator & criteria checklist.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasswordStrengthMeter(
    password: String,
    modifier: Modifier = Modifier,
) {
    val strength = remember(password) { AuthViewModel.evaluatePasswordStrength(password) }
    val score = strength.score

    val strengthLabel = when (score) {
        0, 1 -> stringResource(R.string.auth_strength_weak)
        2 -> stringResource(R.string.auth_strength_fair)
        3 -> stringResource(R.string.auth_strength_strong)
        else -> stringResource(R.string.auth_strength_fortress)
    }

    val barColor by animateColorAsState(
        targetValue = when (score) {
            0, 1 -> MaterialTheme.colorScheme.primary
            2 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
            3 -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.secondary
        },
        animationSpec = tween(240),
        label = "strengthColor",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("password_strength_meter"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.auth_password_strength_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = strengthLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = TechMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = barColor,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (segmentIndex in 0 until 4) {
                val active = segmentIndex < score
                val fillFraction by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "strengthSegment$segmentIndex",
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth(fillFraction)
                                .fillMaxHeight(),
                            color = barColor,
                            content = {},
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StrengthRulePill(
                label = stringResource(R.string.auth_rule_min_length),
                passed = strength.hasMinLength,
            )
            StrengthRulePill(
                label = stringResource(R.string.auth_rule_uppercase),
                passed = strength.hasUppercase,
            )
            StrengthRulePill(
                label = stringResource(R.string.auth_rule_digit),
                passed = strength.hasDigit,
            )
            StrengthRulePill(
                label = stringResource(R.string.auth_rule_symbol),
                passed = strength.hasSymbol,
            )
        }
    }
}

@Composable
private fun StrengthRulePill(
    label: String,
    passed: Boolean,
) {
    val bgColor by animateColorAsState(
        targetValue = if (passed) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(200),
        label = "pillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (passed) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "pillFg",
    )
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = contentColor.copy(alpha = if (passed) 1f else 0.35f),
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
            )
        }
    }
}

/**
 * Morphing submission CTA button:
 * - Press spring scale
 * - Loading spinner & status label
 * - Morphs into Muted Teal success state with self-drawing SVG-style checkmark
 * - Gentle shake on error state
 */
@Composable
fun MorphSubmitButton(
    visualState: SubmitVisualState,
    shakeKey: Int,
    enabled: Boolean,
    idleLabel: String,
    loadingLabel: String,
    successLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(shakeKey, visualState) {
        if (!reducedMotion && shakeKey > 0 && visualState == SubmitVisualState.ERROR) {
            val sequence = listOf(-12f, 12f, -8f, 8f, -4f, 4f, 0f)
            for (x in sequence) {
                shakeOffset.animateTo(x, tween(42))
            }
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && visualState != SubmitVisualState.LOADING && !reducedMotion) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "submitPressScale",
    )

    val containerColor by animateColorAsState(
        targetValue = when (visualState) {
            SubmitVisualState.SUCCESS -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(280),
        label = "submitContainerColor",
    )

    val contentColor by animateColorAsState(
        targetValue = when (visualState) {
            SubmitVisualState.SUCCESS -> MaterialTheme.colorScheme.onSecondary
            else -> MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = tween(280),
        label = "submitContentColor",
    )

    Button(
        onClick = onClick,
        enabled = enabled && visualState != SubmitVisualState.LOADING && visualState != SubmitVisualState.SUCCESS,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = if (visualState == SubmitVisualState.LOADING || visualState == SubmitVisualState.SUCCESS) {
                containerColor
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            disabledContentColor = if (visualState == SubmitVisualState.LOADING || visualState == SubmitVisualState.SUCCESS) {
                contentColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
    ) {
        AnimatedContent(
            targetState = visualState,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)))
                    .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)))
            },
            label = "morphButtonContent",
        ) { state ->
            when (state) {
                SubmitVisualState.LOADING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = contentColor,
                        )
                        Text(
                            text = loadingLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                SubmitVisualState.SUCCESS -> {
                    val checkProgress = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        checkProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Canvas(modifier = Modifier.size(20.dp)) {
                            val fullPath = Path().apply {
                                moveTo(size.width * 0.2f, size.height * 0.54f)
                                lineTo(size.width * 0.42f, size.height * 0.76f)
                                lineTo(size.width * 0.82f, size.height * 0.28f)
                            }
                            val measure = PathMeasure().apply { setPath(fullPath, false) }
                            val drawnPath = Path()
                            measure.getSegment(0f, measure.length * checkProgress.value, drawnPath, true)
                            drawPath(
                                path = drawnPath,
                                color = contentColor,
                                style = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        Text(
                            text = successLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                SubmitVisualState.IDLE,
                SubmitVisualState.ERROR,
                -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = idleLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact developer-node illustration for the top header of LoginScreen.
 */
@Composable
fun AnimatedBrandIllustration(
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val orbitProgress = if (reducedMotion) {
        0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "brandOrbit")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orbitAngle",
        )
        value
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier.size(44.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.44f
        val innerR = size.minDimension * 0.22f

        drawCircle(
            color = outline.copy(alpha = 0.55f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(
            color = secondary.copy(alpha = 0.2f),
            radius = innerR,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = secondary,
            radius = 3.5.dp.toPx(),
            center = Offset(cx, cy),
        )

        val angleRad = (orbitProgress * 2f * PI).toFloat()
        val satX = cx + cos(angleRad) * outerR
        val satY = cy + sin(angleRad) * outerR
        drawLine(
            color = primary.copy(alpha = 0.35f),
            start = Offset(cx, cy),
            end = Offset(satX, satY),
            strokeWidth = 1.dp.toPx(),
        )
        drawCircle(
            color = primary,
            radius = 3.5.dp.toPx(),
            center = Offset(satX, satY),
        )
    }
}
