package com.zukatune.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.FloatingBarGlassBackground
import com.zukatune.app.ui.theme.pressBounce
import dev.chrisbanes.haze.HazeState

@Composable
fun AppleMusicNavigationToolbar(
    titles: List<String>,
    selectedIndex: Int,
    pureBlack: Boolean,
    animationsEnabled: Boolean,
    hazeState: HazeState?,
    isSearchActive: Boolean,
    onSelectTab: (Int) -> Unit,
    onSearchClick: () -> Unit,
    tabIcon: @Composable (index: Int, contentDescription: String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (titles.isEmpty()) return
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val clampedIndex = selectedIndex.coerceIn(0, titles.lastIndex)
    val indicatorPosition by animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = if (!animationsEnabled) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "appleMusicSelectionPosition"
    )
    val indicatorColor = Color.White.copy(alpha = 0.13f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(64.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(pillShape)
            ) {
                FloatingBarGlassBackground(
                    hazeState = hazeState,
                    shape = pillShape,
                    pureBlack = pureBlack,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                        .drawWithCache {
                            val itemWidth = size.width / titles.size
                            val radius = CornerRadius(size.height / 2f)
                            onDrawBehind {
                                val position = indicatorPosition.coerceIn(0f, titles.lastIndex.toFloat())
                                val left = if (layoutDirection == LayoutDirection.Ltr) {
                                    position * itemWidth
                                } else {
                                    size.width - (position + 1f) * itemWidth
                                }
                                drawRoundRect(
                                    color = indicatorColor,
                                    topLeft = Offset(left, 0f),
                                    size = Size(itemWidth, size.height),
                                    cornerRadius = radius
                                )
                            }
                        }
                ) {
                    titles.forEachIndexed { idx, title ->
                        key(idx) {
                            AppleMusicNavigationItem(
                                title = title,
                                selected = clampedIndex == idx,
                                animationsEnabled = animationsEnabled,
                                onClick = { onSelectTab(idx) },
                                icon = { tabIcon(idx, title) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .pressBounce(animationsEnabled)
                    .clip(CircleShape)
                    .clickable(onClick = onSearchClick),
                contentAlignment = Alignment.Center
            ) {
                FloatingBarGlassBackground(
                    hazeState = hazeState,
                    shape = CircleShape,
                    pureBlack = pureBlack,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Cari",
                    tint = if (isSearchActive) AccentCoral else Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun AppleMusicNavigationItem(
    title: String,
    selected: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) AccentCoral else Color.White.copy(alpha = 0.86f),
        animationSpec = if (animationsEnabled) tween(durationMillis = 180) else snap(),
        label = "appleMusicItemTint"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = if (!animationsEnabled) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "appleMusicItemScale"
    )
    val shape = remember { RoundedCornerShape(percent = 50) }

    Column(
        modifier = modifier
            .pressBounce(animationsEnabled)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = title },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides tint) {
                icon()
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
