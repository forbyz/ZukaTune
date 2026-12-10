package com.zukatune.app.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.R
import com.zukatune.app.model.AudioQuality
import com.zukatune.app.model.Song
import com.zukatune.app.playback.PlaybackUiState
import com.zukatune.app.ui.components.CoverArt
import com.zukatune.app.ui.components.formatDurationMs
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AmbientPalette
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.FloatingBarGlassBackground
import com.zukatune.app.ui.theme.LocalThemeSpec
import com.zukatune.app.ui.theme.PlayerStyleConfig
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.liquidGlassSurface
import com.zukatune.app.ui.theme.oledOutlineBorder
import com.zukatune.app.ui.theme.pressBounce
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

@Stable
internal class PlayerSwipeDismissState(
    val offsetY: Float,
    val gestureModifier: Modifier
)

@Composable
internal fun rememberPlayerSwipeDismissState(
    enabled: Boolean,
    onDismiss: () -> Unit
): PlayerSwipeDismissState {
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 100.dp.toPx() } }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val animatedOffsetY by animateFloatAsState(
        targetValue = if (isDragging) rawDragY else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playerSwipeOffsetY"
    )

    val gestureModifier = if (!enabled) {
        Modifier
    } else {
        Modifier.pointerInput(enabled, dismissThresholdPx) {
            detectVerticalDragGestures(
                onDragStart = {
                    isDragging = true
                    rawDragY = 0f
                },
                onDragEnd = {
                    val shouldDismiss = rawDragY >= dismissThresholdPx
                    isDragging = false
                    rawDragY = 0f
                    if (shouldDismiss) {
                        currentOnDismiss()
                    }
                },
                onDragCancel = {
                    isDragging = false
                    rawDragY = 0f
                },
                onVerticalDrag = { change, dragAmount ->
                    val next = (rawDragY + dragAmount).coerceAtLeast(0f)
                    if (next > 0f || dragAmount > 0f) {
                        change.consume()
                        rawDragY = next
                    }
                }
            )
        }
    }

    return PlayerSwipeDismissState(
        offsetY = if (enabled) animatedOffsetY else 0f,
        gestureModifier = gestureModifier
    )
}

@Composable
internal fun ScaledPlayerCoverArt(
    song: Song,
    isPlaying: Boolean,
    scaleAnimationEnabled: Boolean,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalThemeSpec.current
    val scale by animateFloatAsState(
        targetValue = if (scaleAnimationEnabled && !isPlaying) 0.84f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "coverArtScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = when {
            themeSpec.trueOledBlack -> 0.dp
            !scaleAnimationEnabled -> 16.dp
            isPlaying -> 24.dp
            else -> 8.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "coverArtShadow"
    )

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.7f),
                spotColor = Color.Black.copy(alpha = 0.85f)
            )
            .oledOutlineBorder(shape = shape, borderColor = DividerSubtle, enabled = themeSpec.trueOledBlack)
    ) {
        CoverArt(
            song = song,
            decodeSizePx = 512,
            displaySize = null,
            cornerRadius = cornerRadius,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
internal fun AppleMusicPlayerLayout(
    song: Song,
    playbackState: PlaybackUiState,
    audioQuality: AudioQuality,
    isLiked: Boolean,
    styleConfig: PlayerStyleConfig,
    displayFraction: Float,
    displayPosMs: Long,
    durationMs: Long,
    inlineLyric: InlineLyricFrame? = null,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenArtist: () -> Unit,
    onToggleLike: () -> Unit,
    onRetry: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSongInfo: () -> Unit,
    modifier: Modifier = Modifier,
    ambientPalette: AmbientPalette = AmbientPalette.Default,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val themeSpec = LocalThemeSpec.current
    val isImmersiveFullBleed = styleConfig.dynamicBackdrop && !themeSpec.trueOledBlack
    val hazeState = remember { HazeState() }
    val swipeState = rememberPlayerSwipeDismissState(
        enabled = styleConfig.swipeToDismiss,
        onDismiss = onBack
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { translationY = swipeState.offsetY }
    ) {
        val isLandscapeCompact = maxWidth > maxHeight && maxHeight < 560.dp
        val isCompactPortrait = !isLandscapeCompact && maxHeight < 640.dp

        if (isImmersiveFullBleed) {
            val backdropArtWidth = if (isLandscapeCompact) maxWidth * 0.48f else maxWidth
            val backdropArtHeight = when {
                isLandscapeCompact -> maxHeight
                isCompactPortrait -> maxHeight * 0.46f
                else -> maxHeight * 0.58f
            }
            val backdropOffsetY = if (isLandscapeCompact) 0.dp else backdropArtHeight
            ImmersiveAppleArtworkBackdrop(
                song = song,
                ambientPalette = ambientPalette,
                enableBlur = themeSpec.enableBlur,
                landscape = isLandscapeCompact,
                artWidth = backdropArtWidth,
                artHeight = backdropArtHeight,
                backdropOffsetY = backdropOffsetY,
                hazeState = hazeState,
                modifier = Modifier.fillMaxSize()
            )
        }

        when {
            isLandscapeCompact -> {
                if (isImmersiveFullBleed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.54f)
                                .align(Alignment.CenterEnd)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppleTopDragHandle(
                                onTap = onBack,
                                modifier = swipeState.gestureModifier
                            )
                            AppleMetadataAndActions(
                                song = song,
                                isLiked = isLiked,
                                onOpenArtist = onOpenArtist,
                                onToggleLike = onToggleLike,
                                onOpenMenu = onOpenMenu,
                                compact = true
                            )
                            PlayerErrorBanner(
                                errorMessage = playbackState.errorMessage,
                                onRetry = onRetry
                            )
                            ApplePillSeekbar(
                                displayFraction = displayFraction,
                                displayPosMs = displayPosMs,
                                durationMs = durationMs,
                                audioQuality = audioQuality,
                                showRemainingTime = styleConfig.showRemainingTime,
                                showQualityBadge = styleConfig.showQualityBadge,
                                onSeekPreview = onSeekPreview,
                                onSeekCommit = onSeekCommit,
                                onSeekCancel = onSeekCancel,
                                onOpenQuality = onOpenQuality
                            )
                            AppleTransportControls(
                                isPlaying = playbackState.isPlaying,
                                isBuffering = playbackState.isBuffering,
                                onSkipPrevious = onSkipPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                compact = true
                            )
                            if (styleConfig.showVolumeSlider) {
                                AppleVolumeSlider()
                            }
                            AppleBottomUtilityBar(
                                audioQuality = audioQuality,
                                showQualityBadge = styleConfig.showQualityBadge,
                                onOpenLyrics = onOpenLyrics,
                                onOpenSongInfo = onOpenSongInfo,
                                onOpenQuality = onOpenQuality,
                                onOpenQueue = onOpenQueue,
                                compact = true,
                                hazeState = hazeState,
                                useImmersiveGlass = true
                            )
                        }
                    }
                } else {
                    val landscapeArtSize = ((maxHeight - 64.dp).coerceIn(112.dp, 260.dp))
                        .coerceAtMost(maxWidth * 0.36f)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        AppleTopDragHandle(
                            onTap = onBack,
                            modifier = swipeState.gestureModifier
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                ScaledPlayerCoverArt(
                                    song = song,
                                    isPlaying = playbackState.isPlaying,
                                    scaleAnimationEnabled = styleConfig.coverScaleAnimation,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.size(landscapeArtSize)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppleMetadataAndActions(
                                    song = song,
                                    isLiked = isLiked,
                                    onOpenArtist = onOpenArtist,
                                    onToggleLike = onToggleLike,
                                    onOpenMenu = onOpenMenu,
                                    compact = true
                                )
                                PlayerErrorBanner(
                                    errorMessage = playbackState.errorMessage,
                                    onRetry = onRetry
                                )
                                ApplePillSeekbar(
                                    displayFraction = displayFraction,
                                    displayPosMs = displayPosMs,
                                    durationMs = durationMs,
                                    audioQuality = audioQuality,
                                    showRemainingTime = styleConfig.showRemainingTime,
                                    showQualityBadge = styleConfig.showQualityBadge,
                                    onSeekPreview = onSeekPreview,
                                    onSeekCommit = onSeekCommit,
                                    onSeekCancel = onSeekCancel,
                                    onOpenQuality = onOpenQuality
                                )
                                AppleTransportControls(
                                    isPlaying = playbackState.isPlaying,
                                    isBuffering = playbackState.isBuffering,
                                    onSkipPrevious = onSkipPrevious,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    compact = true
                                )
                                if (styleConfig.showVolumeSlider) {
                                    AppleVolumeSlider()
                                }
                                AppleBottomUtilityBar(
                                    audioQuality = audioQuality,
                                    showQualityBadge = styleConfig.showQualityBadge,
                                    onOpenLyrics = onOpenLyrics,
                                    onOpenSongInfo = onOpenSongInfo,
                                    onOpenQuality = onOpenQuality,
                                    onOpenQueue = onOpenQueue,
                                    compact = true,
                                    hazeState = null,
                                    useImmersiveGlass = false
                                )
                            }
                        }
                    }
                }
            }

            isCompactPortrait -> {
                val artSize = (maxHeight * 0.28f)
                    .coerceIn(108.dp, 260.dp)
                    .coerceAtMost((maxWidth - 48.dp).coerceAtLeast(108.dp))
                val immersiveSpacerHeight = (maxHeight * 0.24f).coerceAtLeast(110.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppleTopDragHandle(
                        onTap = onBack,
                        modifier = swipeState.gestureModifier
                    )
                    if (isImmersiveFullBleed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(immersiveSpacerHeight),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            AppleInlineLyricOverlay(
                                lyric = inlineLyric,
                                compact = true,
                                onOpenLyrics = onOpenLyrics,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.height(10.dp))
                        ScaledPlayerCoverArt(
                            song = song,
                            isPlaying = playbackState.isPlaying,
                            scaleAnimationEnabled = styleConfig.coverScaleAnimation,
                            cornerRadius = 16.dp,
                            modifier = Modifier.size(artSize)
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                    AppleMetadataAndActions(
                        song = song,
                        isLiked = isLiked,
                        onOpenArtist = onOpenArtist,
                        onToggleLike = onToggleLike,
                        onOpenMenu = onOpenMenu,
                        compact = true
                    )
                    PlayerErrorBanner(
                        errorMessage = playbackState.errorMessage,
                        onRetry = onRetry
                    )
                    Spacer(Modifier.height(12.dp))
                    ApplePillSeekbar(
                        displayFraction = displayFraction,
                        displayPosMs = displayPosMs,
                        durationMs = durationMs,
                        audioQuality = audioQuality,
                        showRemainingTime = styleConfig.showRemainingTime,
                        showQualityBadge = styleConfig.showQualityBadge,
                        onSeekPreview = onSeekPreview,
                        onSeekCommit = onSeekCommit,
                        onSeekCancel = onSeekCancel,
                        onOpenQuality = onOpenQuality
                    )
                    Spacer(Modifier.height(14.dp))
                    AppleTransportControls(
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        compact = true
                    )
                    Spacer(Modifier.height(14.dp))
                    AppleBottomUtilityBar(
                        audioQuality = audioQuality,
                        showQualityBadge = styleConfig.showQualityBadge,
                        onOpenLyrics = onOpenLyrics,
                        onOpenSongInfo = onOpenSongInfo,
                        onOpenQuality = onOpenQuality,
                        onOpenQueue = onOpenQueue,
                        compact = true,
                        hazeState = if (isImmersiveFullBleed) hazeState else null,
                        useImmersiveGlass = isImmersiveFullBleed
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .then(swipeState.gestureModifier)
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppleTopDragHandle(onTap = onBack)

                    if (isImmersiveFullBleed) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            AppleInlineLyricOverlay(
                                lyric = inlineLyric,
                                compact = false,
                                onOpenLyrics = onOpenLyrics,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(0.55f))

                        ScaledPlayerCoverArt(
                            song = song,
                            isPlaying = playbackState.isPlaying,
                            scaleAnimationEnabled = styleConfig.coverScaleAnimation,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .sizeIn(maxWidth = 340.dp, maxHeight = 340.dp)
                                .aspectRatio(1f)
                        )

                        Box(
                            modifier = Modifier
                                .weight(0.75f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            AppleInlineLyricOverlay(
                                lyric = inlineLyric,
                                compact = true,
                                onOpenLyrics = onOpenLyrics,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        }
                    }

                    AppleMetadataAndActions(
                        song = song,
                        isLiked = isLiked,
                        onOpenArtist = onOpenArtist,
                        onToggleLike = onToggleLike,
                        onOpenMenu = onOpenMenu,
                        compact = false
                    )

                    PlayerErrorBanner(
                        errorMessage = playbackState.errorMessage,
                        onRetry = onRetry
                    )

                    Spacer(Modifier.height(16.dp))

                    ApplePillSeekbar(
                        displayFraction = displayFraction,
                        displayPosMs = displayPosMs,
                        durationMs = durationMs,
                        audioQuality = audioQuality,
                        showRemainingTime = styleConfig.showRemainingTime,
                        showQualityBadge = styleConfig.showQualityBadge,
                        onSeekPreview = onSeekPreview,
                        onSeekCommit = onSeekCommit,
                        onSeekCancel = onSeekCancel,
                        onOpenQuality = onOpenQuality
                    )

                    Spacer(Modifier.height(20.dp))

                    AppleTransportControls(
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        compact = false
                    )

                    if (styleConfig.showVolumeSlider) {
                        Spacer(Modifier.height(18.dp))
                        AppleVolumeSlider()
                    }

                    if (isImmersiveFullBleed) {
                        Spacer(Modifier.height(16.dp))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    AppleBottomUtilityBar(
                        audioQuality = audioQuality,
                        showQualityBadge = styleConfig.showQualityBadge,
                        onOpenLyrics = onOpenLyrics,
                        onOpenSongInfo = onOpenSongInfo,
                        onOpenQuality = onOpenQuality,
                        onOpenQueue = onOpenQueue,
                        compact = false,
                        hazeState = if (isImmersiveFullBleed) hazeState else null,
                        useImmersiveGlass = isImmersiveFullBleed
                    )
                }
            }
        }
    }
}

@Composable
private fun ImmersiveAppleArtworkBackdrop(
    song: Song,
    ambientPalette: AmbientPalette,
    enableBlur: Boolean,
    landscape: Boolean,
    artWidth: Dp,
    artHeight: Dp,
    backdropOffsetY: Dp,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val backdropUrl = remember(song.videoId, song.thumbnailUrl) {
        song.thumbnailForSize(512)
    }
    val stageUrl = remember(song.videoId, song.thumbnailUrl) {
        song.thumbnailForSize(720)
    }
    val backdropRequest = remember(backdropUrl) {
        ImageRequest.Builder(context)
            .data(backdropUrl)
            .size(Size(512, 512))
            .build()
    }
    val stageRequest = remember(stageUrl) {
        ImageRequest.Builder(context)
            .data(stageUrl)
            .size(Size(720, 720))
            .build()
    }
    val lowerScrim = remember {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.38f to Color.Black.copy(alpha = 0.06f),
            0.68f to Color.Black.copy(alpha = 0.28f),
            1f to Color.Black.copy(alpha = 0.56f)
        )
    }
    val stageFadeMask = remember(landscape) {
        if (landscape) {
            Brush.horizontalGradient(
                0f to Color.Black,
                0.52f to Color.Black,
                0.72f to Color.Black.copy(alpha = 0.85f),
                0.88f to Color.Black.copy(alpha = 0.35f),
                1f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0f to Color.Black,
                0.48f to Color.Black,
                0.64f to Color.Black.copy(alpha = 0.92f),
                0.78f to Color.Black.copy(alpha = 0.55f),
                0.90f to Color.Black.copy(alpha = 0.18f),
                1f to Color.Transparent
            )
        }
    }
    val topBarScrim = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.36f),
                Color.Transparent
            )
        )
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .hazeSource(hazeState)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
            if (backdropUrl.isNotBlank() && enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = 180f
                            translationY = backdropOffsetY.toPx()
                            scaleX = 1.25f
                            scaleY = 1.25f
                        }
                        .blur(64.dp, BlurredEdgeTreatment.Unbounded)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(lowerScrim)
            )
        }

        if (stageUrl.isNotBlank()) {
            Box(
                modifier = Modifier
                    .size(width = artWidth, height = artHeight)
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = stageFadeMask,
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                AsyncImage(
                    model = stageRequest,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .align(Alignment.TopCenter)
                .background(topBarScrim)
        )
    }
}

@Composable
private fun AppleTopDragHandle(
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(top = 4.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.34f))
        )
    }
}

@Composable
private fun AppleMetadataAndActions(
    song: Song,
    isLiked: Boolean,
    onOpenArtist: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMenu: () -> Unit,
    compact: Boolean
) {
    val themeSpec = LocalThemeSpec.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = if (compact) 18.sp else 25.sp,
                lineHeight = if (compact) 22.sp else 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (themeSpec.allowMarquee) Modifier.basicMarquee() else Modifier
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                fontSize = if (compact) 13.sp else 17.sp,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenArtist)
                    .padding(vertical = 2.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressBounce(themeSpec.allowPressBounce)
                .then(
                    if (themeSpec.isLiquidGlass) {
                        Modifier.liquidGlassSurface(
                            shape = CircleShape,
                            tintColor = Color.White.copy(alpha = 0.22f),
                            enabled = true
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    }
                )
                .clickable(onClick = onToggleLike),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorit",
                tint = if (isLiked) AccentCoral else Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressBounce(themeSpec.allowPressBounce)
                .then(
                    if (themeSpec.isLiquidGlass) {
                        Modifier.liquidGlassSurface(
                            shape = CircleShape,
                            tintColor = Color.White.copy(alpha = 0.22f),
                            enabled = true
                        )
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    }
                )
                .clickable(onClick = onOpenMenu),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Menu lagu",
                tint = Color.White,
                modifier = Modifier
                    .size(19.dp)
                    .rotate(90f)
            )
        }
    }
}

@Composable
private fun ApplePillTrack(
    fraction: Float,
    idleHeight: Dp,
    activeHeight: Dp,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isInteracting by remember { mutableStateOf(false) }

    val onPreviewState by rememberUpdatedState(onPreview)
    val onCommitState by rememberUpdatedState(onCommit)
    val onCancelState by rememberUpdatedState(onCancel)

    val trackHeight by animateDpAsState(
        targetValue = if (isInteracting) activeHeight else idleHeight,
        animationSpec = tween(durationMillis = 150),
        label = "applePillTrackHeight"
    )
    val fillAlpha = if (isInteracting) 0.96f else 0.78f
    val clamped = fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = trackWidthPx
                    if (width <= 0f) return@awaitEachGesture

                    isInteracting = true
                    var activeFraction = (down.position.x / width).coerceIn(0f, 1f)
                    onPreviewState(activeFraction)

                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    }
                    if (drag != null) {
                        activeFraction = (drag.position.x / width).coerceIn(0f, 1f)
                        onPreviewState(activeFraction)
                        val completed = horizontalDrag(drag.id) { change ->
                            activeFraction = (change.position.x / width).coerceIn(0f, 1f)
                            change.consume()
                            onPreviewState(activeFraction)
                        }
                        isInteracting = false
                        if (completed) {
                            onCommitState(activeFraction)
                        } else {
                            onCancelState()
                        }
                    } else {
                        val releasedTap = currentEvent.changes.none { it.pressed } &&
                            currentEvent.changes.none { it.isConsumed }
                        isInteracting = false
                        if (releasedTap) {
                            onCommitState(activeFraction)
                        } else {
                            onCancelState()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.24f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = fillAlpha))
            )
        }
    }
}

@Composable
private fun ApplePillSeekbar(
    displayFraction: Float,
    displayPosMs: Long,
    durationMs: Long,
    audioQuality: AudioQuality,
    showRemainingTime: Boolean,
    showQualityBadge: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    onOpenQuality: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ApplePillTrack(
            fraction = displayFraction,
            idleHeight = 5.5.dp,
            activeHeight = 9.5.dp,
            onPreview = onSeekPreview,
            onCommit = onSeekCommit,
            onCancel = onSeekCancel,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(2.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatDurationMs(displayPosMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                modifier = Modifier.align(Alignment.CenterStart)
            )
            if (showQualityBadge) {
                val themeSpec = LocalThemeSpec.current
                val badgeShape = RoundedCornerShape(6.dp)
                Surface(
                    shape = badgeShape,
                    color = if (themeSpec.isLiquidGlass) Color.Transparent else Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .pressBounce(themeSpec.allowPressBounce)
                        .liquidGlassSurface(
                            shape = badgeShape,
                            tintColor = Color.White.copy(alpha = 0.22f),
                            enabled = themeSpec.isLiquidGlass
                        )
                        .oledOutlineBorder(
                            shape = badgeShape,
                            borderColor = DividerSubtle,
                            enabled = themeSpec.trueOledBlack
                        )
                        .clip(badgeShape)
                        .clickable(onClick = onOpenQuality)
                ) {
                    Text(
                        text = audioQuality.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            val rightTimeText = if (showRemainingTime) {
                "-${formatDurationMs((durationMs - displayPosMs).coerceAtLeast(0L))}"
            } else {
                formatDurationMs(durationMs)
            }
            Text(
                text = rightTimeText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun AppleTransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    compact: Boolean
) {
    val themeSpec = LocalThemeSpec.current
    val skipBtnSize = if (compact) 50.dp else 60.dp
    val skipIconSize = if (compact) 36.dp else 44.dp
    val playBtnSize = if (compact) 62.dp else 74.dp
    val playIconSize = if (compact) 46.dp else 58.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.size(skipBtnSize)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous),
                contentDescription = "Sebelumnya",
                tint = Color.White,
                modifier = Modifier.size(skipIconSize)
            )
        }

        Box(
            modifier = Modifier
                .size(playBtnSize)
                .pressBounce(themeSpec.allowPressBounce)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            when {
                isBuffering && !isPlaying -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(if (compact) 30.dp else 34.dp),
                        strokeWidth = 3.dp,
                        color = Color.White
                    )
                }
                isPlaying -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_pause),
                        contentDescription = "Jeda",
                        tint = Color.White,
                        modifier = Modifier.size(playIconSize)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Putar",
                        tint = Color.White,
                        modifier = Modifier.size(playIconSize + 4.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier.size(skipBtnSize)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next),
                contentDescription = "Berikutnya",
                tint = Color.White,
                modifier = Modifier.size(skipIconSize)
            )
        }
    }
}

@Composable
private fun AppleVolumeSlider() {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val minVolume = remember(audioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else {
            0
        }
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(minVolume + 1)
    }

    fun readFraction(): Float {
        val current = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(minVolume)
        return ((current - minVolume).toFloat() / (maxVolume - minVolume).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    var volumeFraction by remember { mutableFloatStateOf(readFraction()) }
    var isDragging by remember { mutableStateOf(false) }

    DisposableEffect(context, audioManager) {
        volumeFraction = readFraction()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val streamType = intent?.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
                    ?: AudioManager.STREAM_MUSIC
                if (!isDragging && streamType == AudioManager.STREAM_MUSIC) {
                    volumeFraction = readFraction()
                }
            }
        }
        val filter = IntentFilter(VOLUME_CHANGED_ACTION)
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun applyFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val targetIndex = (minVolume + clamped * (maxVolume - minVolume))
            .roundToInt()
            .coerceIn(minVolume, maxVolume)
        val currentIndex = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(targetIndex)
        if (targetIndex != currentIndex) {
            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_volume_off),
            contentDescription = "Volume minimum",
            tint = Color.White.copy(alpha = 0.68f),
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .clickable {
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, minVolume, 0) }
                    volumeFraction = 0f
                }
                .padding(2.dp)
        )
        ApplePillTrack(
            fraction = volumeFraction,
            idleHeight = 4.dp,
            activeHeight = 7.dp,
            onPreview = { frac ->
                isDragging = true
                volumeFraction = frac
                applyFraction(frac)
            },
            onCommit = { frac ->
                applyFraction(frac)
                isDragging = false
                volumeFraction = readFraction()
            },
            onCancel = {
                isDragging = false
                volumeFraction = readFraction()
            },
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(R.drawable.ic_volume_up),
            contentDescription = "Naikkan volume",
            tint = Color.White.copy(alpha = 0.68f),
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .clickable {
                    val cur = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }
                        .getOrDefault(minVolume)
                    val next = (cur + 1).coerceAtMost(maxVolume)
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0) }
                    volumeFraction = readFraction()
                }
                .padding(2.dp)
        )
    }
}

@Composable
private fun AppleBottomUtilityBar(
    audioQuality: AudioQuality,
    showQualityBadge: Boolean,
    onOpenLyrics: () -> Unit,
    onOpenSongInfo: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenQueue: () -> Unit,
    compact: Boolean,
    hazeState: HazeState? = null,
    useImmersiveGlass: Boolean = false
) {
    val themeSpec = LocalThemeSpec.current
    val iconSize = if (compact) 22.dp else 24.dp
    val tint = Color.White.copy(alpha = 0.82f)
    val useGlassBar = useImmersiveGlass || themeSpec.isLiquidGlass
    val pillShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 2.dp else 8.dp)
    ) {
        if (useGlassBar) {
            FloatingBarGlassBackground(
                hazeState = hazeState,
                shape = pillShape,
                pureBlack = themeSpec.trueOledBlack,
                modifier = Modifier.matchParentSize()
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (useGlassBar) {
                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    } else {
                        Modifier
                    }
                ),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenLyrics) {
                Icon(
                    painter = painterResource(R.drawable.ic_lyrics),
                    contentDescription = "Lirik",
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }

            if (showQualityBadge) {
                IconButton(onClick = onOpenSongInfo) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Info Lagu",
                        tint = tint,
                        modifier = Modifier.size(iconSize)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenQuality)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_album),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = audioQuality.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            IconButton(onClick = onOpenQueue) {
                Icon(
                    painter = painterResource(R.drawable.ic_queue_music),
                    contentDescription = "Antrean",
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun AppleInlineLyricOverlay(
    lyric: InlineLyricFrame?,
    compact: Boolean,
    onOpenLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalThemeSpec.current
    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.55f),
            offset = Offset(0f, 1.5f),
            blurRadius = 8f
        )
    }

    AnimatedContent(
        targetState = lyric,
        contentKey = { frame ->
            if (frame == null) {
                "empty"
            } else {
                "${frame.lineIndex}:${frame.primaryLine}:${frame.romajiLine.orEmpty()}:${frame.translationLine.orEmpty()}"
            }
        },
        transitionSpec = {
            val contentTransform = if (!themeSpec.enableAnimations) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (initialState == null || targetState == null) {
                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
            } else {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                    (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 4 })
            }
            contentTransform.using(SizeTransform(clip = false))
        },
        modifier = modifier,
        label = "appleInlineLyricOverlay"
    ) { frame ->
        if (frame == null) {
            Box(modifier = Modifier.fillMaxWidth())
        } else {
            val marqueeModifier = if (themeSpec.allowMarquee) Modifier.basicMarquee() else Modifier
            val baseStyle = LocalTextStyle.current.copy(shadow = textShadow)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenLyrics)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = frame.primaryLine,
                    fontSize = if (compact) 14.sp else 16.sp,
                    lineHeight = if (compact) 19.sp else 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.94f),
                    style = baseStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = marqueeModifier
                )
                if (!frame.romajiLine.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = frame.romajiLine,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        lineHeight = if (compact) 15.sp else 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = AccentCoral.copy(alpha = 0.92f),
                        style = baseStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = marqueeModifier
                    )
                }
                if (!frame.translationLine.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = frame.translationLine,
                        fontSize = if (compact) 12.sp else 13.sp,
                        lineHeight = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.74f),
                        style = baseStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = marqueeModifier
                    )
                }
            }
        }
    }
}
