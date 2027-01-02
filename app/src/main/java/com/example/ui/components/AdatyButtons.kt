package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * Psychology-driven tactile button primitives for Adaty:
 * - Von Restorff focal hierarchy: Primary (calm sapphire), Tonal (secondary), Outlined (tertiary), Danger (guarded coral).
 * - Fitts's Law & accessibility: every interactive button reserves >= 48.dp touch height/target.
 * - Micro-interaction spring feedback: subtle 0.955f tactile press dip + optional haptic pulse.
 * - Nano Banana glassmorphic orb art loaded asynchronously via Coil 2 AsyncImage with preview guard.
 */
object AdatyButtonTokens {
    val PillShape = RoundedCornerShape(999.dp)
    val PrimaryShape = RoundedCornerShape(16.dp)
    val SecondaryShape = RoundedCornerShape(14.dp)
    val MinTouchHeight = 48.dp
    val OrbSize = 56.dp
    val OrbBadgeSize = 36.dp
}

/**
 * Adds a spring-based tactile press scale to any interactive component sharing [interactionSource].
 */
fun Modifier.adatyPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.955f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 540f),
        label = "adaty_btn_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Primary focal CTA button (Von Restorff effect): calm sapphire emphasis, tactile press dip, >= 48.dp target.
 */
@Composable
fun AdatyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    useHaptic: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = {
            if (useHaptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = AdatyButtonTokens.PrimaryShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
            .adatyPressScale(interactionSource)
    ) {
        AdatyButtonContent(text = text, icon = icon)
    }
}

/**
 * Calm tonal secondary action button (reduces cognitive load per Hick's Law).
 */
@Composable
fun AdatySecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = AdatyButtonTokens.SecondaryShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
            .adatyPressScale(interactionSource)
    ) {
        AdatyButtonContent(text = text, icon = icon)
    }
}

/**
 * Low-friction outlined tertiary action button for safe optional choices.
 */
@Composable
fun AdatyOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = AdatyButtonTokens.SecondaryShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
            .adatyPressScale(interactionSource)
    ) {
        AdatyButtonContent(text = text, icon = icon)
    }
}

/**
 * Guarded destructive action button (soft error container by default to prevent anxiety & mis-taps).
 */
@Composable
fun AdatyDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    solid: Boolean = false,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = AdatyButtonTokens.SecondaryShape,
        colors = if (solid) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        },
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
        modifier = modifier
            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
            .adatyPressScale(interactionSource)
    ) {
        AdatyButtonContent(text = text, icon = icon)
    }
}

@Composable
private fun RowScope.AdatyButtonContent(
    text: String,
    icon: ImageVector?
) {
    if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Circular Nano Banana glassmorphic emblem badge (non-interactive display inside headers & cards).
 */
@Composable
fun AdatyArtEmblem(
    @DrawableRes drawableRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = AdatyButtonTokens.OrbBadgeSize,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
        )
    }
}

/**
 * Floating tactile circular orb action button powered by Nano Banana artwork.
 * Enforces >= 48.dp touch target, spring press dip, ripple feedback, and luminous sapphire halo.
 */
@Composable
fun AdatyArtOrbButton(
    @DrawableRes drawableRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = AdatyButtonTokens.OrbSize,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
    glowColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .adatyPressScale(interactionSource, pressedScale = 0.92f)
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent)
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Surface(
            shape = CircleShape,
            shadowElevation = 5.dp,
            border = BorderStroke(1.6.dp, borderColor),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(size - 4.dp)
        ) {
            AsyncImage(
                model = drawableRes,
                contentDescription = contentDescription,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

/**
 * Compact header pill button with optional Nano Banana emblem for high-salience navigation actions.
 */
@Composable
fun AdatyArtPillButton(
    text: String,
    @DrawableRes drawableRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = AdatyButtonTokens.PillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .heightIn(min = AdatyButtonTokens.MinTouchHeight)
            .adatyPressScale(interactionSource)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdatyArtEmblem(
                drawableRes = drawableRes,
                contentDescription = null,
                size = 28.dp
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
