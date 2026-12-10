package com.zukatune.app.ui.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.model.Song
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalFloatingBottomInset = staticCompositionLocalOf { 0.dp }

@Composable
fun FloatingBarGlassBackground(
    hazeState: HazeState?,
    shape: Shape,
    pureBlack: Boolean,
    tintColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val baseTint = tintColor ?: if (pureBlack) Color.Black else Color(0xFF181B26)
    val surfaceModifier = if (hazeState != null) {
        val style = remember(baseTint, pureBlack) {
            HazeStyle(
                backgroundColor = baseTint,
                blurRadius = 22.dp,
                noiseFactor = 0.04f,
                tints = listOf(HazeTint(baseTint.copy(alpha = if (pureBlack) 0.56f else 0.44f))),
                fallbackTint = HazeTint(baseTint.copy(alpha = 0.88f))
            )
        }
        Modifier
            .clip(shape)
            .hazeEffect(state = hazeState, style = style)
    } else {
        Modifier
            .clip(shape)
            .background(baseTint.copy(alpha = 0.72f), shape)
    }

    Box(
        modifier = modifier
            .then(surfaceModifier)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.04f)
                    )
                ),
                shape = shape
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.05f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = shape
            )
    )
}

fun Modifier.liquidGlassSurface(
    shape: Shape,
    tintColor: Color = Color(0xFF1A1E2E),
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    return this
        .clip(shape)
        .background(tintColor.copy(alpha = 0.62f), shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.Transparent
                )
            ),
            shape = shape
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.06f),
                    Color.White.copy(alpha = 0.14f)
                )
            ),
            shape = shape
        )
}

fun Modifier.oledOutlineBorder(
    shape: Shape,
    borderColor: Color = DefaultDividerSubtle,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    return this.border(width = 1.dp, color = borderColor, shape = shape)
}

fun Modifier.pressBounce(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    return composed {
        var isPressed by remember { mutableStateOf(false) }
        val haptic = LocalHapticFeedback.current
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.97f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "pressBounceScale"
        )
        this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                try {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        waitForUpOrCancellation()
                        isPressed = false
                    }
                } finally {
                    isPressed = false
                }
            }
    }
}

@Composable
fun BlurredArtworkBackdrop(
    song: Song?,
    ambientPalette: AmbientPalette,
    enableBlur: Boolean,
    scrimAlpha: Float = 0.58f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(modifier = modifier) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && enableBlur && song != null) {
            val coverUrl = remember(song.videoId, song.thumbnailUrl) {
                song.thumbnailForSize(256)
            }
            val request = remember(coverUrl) {
                ImageRequest.Builder(context)
                    .data(coverUrl)
                    .size(Size(256, 256))
                    .build()
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ambientPalette.primary,
                                0.50f to ambientPalette.secondary,
                                1.0f to ambientPalette.base
                            )
                        )
                    )
            )
            if (coverUrl.isNotBlank()) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleX = 1.18f
                            scaleY = 1.18f
                        }
                        .blur(56.dp, BlurredEdgeTreatment.Unbounded)
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ambientPalette.primary.copy(alpha = 0.35f),
                                0.45f to Color.Black.copy(alpha = scrimAlpha),
                                1.0f to ambientPalette.base.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to ambientPalette.primary,
                                0.50f to ambientPalette.secondary,
                                1.0f to ambientPalette.base
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ambientPalette.primary.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
            )
            val fallbackScrim = (scrimAlpha - 0.35f).coerceIn(0f, 0.72f)
            if (fallbackScrim > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = fallbackScrim))
                )
            }
        }
    }
}
