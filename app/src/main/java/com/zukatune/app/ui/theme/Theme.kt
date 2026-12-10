package com.zukatune.app.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalZukaTuneColors = staticCompositionLocalOf { defaultZukaTuneColors() }
val LocalThemeSpec = staticCompositionLocalOf { ResolvedThemeSpec.Default }

val AmoledBlack: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.background

val SurfaceDark: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.surface

val SurfaceElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.surfaceElevated

val AccentCoral: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.accent

val AccentCoralMuted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.accentMuted

val TextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.textPrimary

val TextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.textSecondary

val DividerSubtle: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalZukaTuneColors.current.divider

@Composable
fun ZukaTuneTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    dynamicCoverAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val spec = resolveThemeSpec(themeConfig)
    val context = LocalContext.current
    val materialYouAccent = if (
        spec.accentMode == AccentColorMode.MATERIAL_YOU &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        dynamicDarkColorScheme(context).primary
    } else {
        null
    }

    val targetAccent = resolveAccentColor(
        mode = spec.accentMode,
        dynamicCoverAccent = dynamicCoverAccent,
        materialYouAccent = materialYouAccent,
        isBatterySaver = spec.isBatterySaver
    )
    val targetColors = resolveZukaTuneColors(spec = spec, accent = targetAccent)

    val animSpec = if (spec.enableAnimations) tween<Color>(durationMillis = 260) else snap()
    val animatedBackground by animateColorAsState(targetColors.background, animSpec, label = "themeBg")
    val animatedSurface by animateColorAsState(targetColors.surface, animSpec, label = "themeSurface")
    val animatedSurfaceElevated by animateColorAsState(targetColors.surfaceElevated, animSpec, label = "themeSurfaceElevated")
    val animatedAccent by animateColorAsState(targetColors.accent, animSpec, label = "themeAccent")
    val animatedAccentMuted by animateColorAsState(targetColors.accentMuted, animSpec, label = "themeAccentMuted")
    val animatedDivider by animateColorAsState(targetColors.divider, animSpec, label = "themeDivider")

    val animatedColors = ZukaTuneColors(
        background = animatedBackground,
        surface = animatedSurface,
        surfaceElevated = animatedSurfaceElevated,
        accent = animatedAccent,
        accentMuted = animatedAccentMuted,
        textPrimary = targetColors.textPrimary,
        textSecondary = targetColors.textSecondary,
        divider = animatedDivider
    )

    val colorScheme = darkColorScheme(
        primary = animatedAccent,
        onPrimary = Color.White,
        primaryContainer = animatedAccentMuted,
        onPrimaryContainer = Color(0xFFFFD9DF),
        secondary = Color(0xFF7B8CDE),
        onSecondary = Color.White,
        background = animatedBackground,
        onBackground = targetColors.textPrimary,
        surface = animatedSurface,
        onSurface = targetColors.textPrimary,
        surfaceVariant = animatedSurfaceElevated,
        onSurfaceVariant = targetColors.textSecondary,
        outline = animatedDivider,
        error = Color(0xFFFF6B6B),
        onError = Color.Black
    )

    CompositionLocalProvider(
        LocalZukaTuneColors provides animatedColors,
        LocalThemeSpec provides spec
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
