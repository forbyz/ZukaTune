package com.zukatune.app.ui.theme

import androidx.compose.ui.graphics.Color

val DefaultAmoledBlack = Color(0xFF0A0A0D)
val TrueOledBlack = Color(0xFF000000)
val DefaultSurfaceDark = Color(0xFF13141A)
val DefaultSurfaceElevated = Color(0xFF1C1E27)
val DefaultAccentCoral = Color(0xFFFF4D6D)
val DefaultAccentCoralMuted = Color(0xFF3A1822)
val DefaultTextPrimary = Color(0xFFF4F5F8)
val DefaultTextSecondary = Color(0xFF9BA0B0)
val DefaultDividerSubtle = Color(0xFF242733)

private val AccentOceanBlue = Color(0xFF3B82F6)
private val AccentEmerald = Color(0xFF10B981)
private val AccentViolet = Color(0xFFA855F7)
private val AccentAmber = Color(0xFFF59E0B)

enum class ThemePreset(val label: String, val tagline: String) {
    FULL_ANIMATION_BLUR("Full Animasi + Blur", "Imersif & blur cover"),
    LIQUID_GLASS("Liquid Glass", "Kaca melayang & spring"),
    MINIMAL_INSTANT("Minimalis", "Ringkas & instan"),
    BATTERY_SAVER("Hemat Baterai", "True OLED #000000");

    fun defaultConfig(accentMode: AccentColorMode = AccentColorMode.CORAL): ThemeConfig =
        when (this) {
            FULL_ANIMATION_BLUR -> ThemeConfig(
                preset = FULL_ANIMATION_BLUR,
                accentMode = accentMode,
                trueOledBlack = false,
                enableBlur = true,
                enableAnimations = true,
                compactLists = false
            )
            LIQUID_GLASS -> ThemeConfig(
                preset = LIQUID_GLASS,
                accentMode = accentMode,
                trueOledBlack = false,
                enableBlur = true,
                enableAnimations = true,
                compactLists = false
            )
            MINIMAL_INSTANT -> ThemeConfig(
                preset = MINIMAL_INSTANT,
                accentMode = accentMode,
                trueOledBlack = false,
                enableBlur = false,
                enableAnimations = false,
                compactLists = true
            )
            BATTERY_SAVER -> ThemeConfig(
                preset = BATTERY_SAVER,
                accentMode = accentMode,
                trueOledBlack = true,
                enableBlur = false,
                enableAnimations = false,
                compactLists = false
            )
        }

    companion object {
        fun fromName(name: String?): ThemePreset =
            entries.firstOrNull { it.name == name } ?: FULL_ANIMATION_BLUR
    }
}

enum class AccentColorMode(val label: String, val previewColor: Color) {
    CORAL("Coral", DefaultAccentCoral),
    DYNAMIC_COVER("Cover Art", Color(0xFFE879F9)),
    MATERIAL_YOU("Material You", Color(0xFF7DD3FC)),
    OCEAN_BLUE("Biru", AccentOceanBlue),
    EMERALD("Hijau", AccentEmerald),
    VIOLET("Ungu", AccentViolet),
    AMBER("Amber", AccentAmber);

    companion object {
        fun fromName(name: String?): AccentColorMode =
            entries.firstOrNull { it.name == name } ?: CORAL
    }
}

data class ThemeConfig(
    val preset: ThemePreset = ThemePreset.FULL_ANIMATION_BLUR,
    val accentMode: AccentColorMode = AccentColorMode.CORAL,
    val trueOledBlack: Boolean = false,
    val enableBlur: Boolean = true,
    val enableAnimations: Boolean = true,
    val compactLists: Boolean = false
) {
    val isBatterySaver: Boolean
        get() = preset == ThemePreset.BATTERY_SAVER
}

data class ZukaTuneColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val accentMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color
)

fun defaultZukaTuneColors(): ZukaTuneColors = ZukaTuneColors(
    background = DefaultAmoledBlack,
    surface = DefaultSurfaceDark,
    surfaceElevated = DefaultSurfaceElevated,
    accent = DefaultAccentCoral,
    accentMuted = DefaultAccentCoralMuted,
    textPrimary = DefaultTextPrimary,
    textSecondary = DefaultTextSecondary,
    divider = DefaultDividerSubtle
)

data class ResolvedThemeSpec(
    val preset: ThemePreset,
    val accentMode: AccentColorMode,
    val trueOledBlack: Boolean,
    val enableBlur: Boolean,
    val enableAnimations: Boolean,
    val compactLists: Boolean,
    val isLiquidGlass: Boolean,
    val isMinimalInstant: Boolean,
    val isBatterySaver: Boolean,
    val maxCoverDecodePx: Int,
    val navTransitionDurationMs: Int,
    val allowDynamicBackdrop: Boolean,
    val allowMarquee: Boolean,
    val allowCoverScaleAnimation: Boolean,
    val allowPressBounce: Boolean
) {
    companion object {
        val Default = resolveThemeSpec(ThemeConfig())
    }
}

fun resolveThemeSpec(config: ThemeConfig): ResolvedThemeSpec {
    val isBatterySaver = config.preset == ThemePreset.BATTERY_SAVER
    val isLiquidGlass = config.preset == ThemePreset.LIQUID_GLASS
    val isMinimalInstant = config.preset == ThemePreset.MINIMAL_INSTANT

    val effectiveTrueOled = if (isBatterySaver) true else config.trueOledBlack
    val effectiveBlur = if (isBatterySaver) false else config.enableBlur
    val effectiveAnimations = if (isBatterySaver) false else config.enableAnimations

    return ResolvedThemeSpec(
        preset = config.preset,
        accentMode = config.accentMode,
        trueOledBlack = effectiveTrueOled,
        enableBlur = effectiveBlur,
        enableAnimations = effectiveAnimations,
        compactLists = config.compactLists,
        isLiquidGlass = isLiquidGlass,
        isMinimalInstant = isMinimalInstant,
        isBatterySaver = isBatterySaver,
        maxCoverDecodePx = if (isBatterySaver) 256 else 512,
        navTransitionDurationMs = if (effectiveAnimations) 240 else 0,
        allowDynamicBackdrop = !isBatterySaver,
        allowMarquee = effectiveAnimations && !isBatterySaver,
        allowCoverScaleAnimation = effectiveAnimations && !isBatterySaver,
        allowPressBounce = effectiveAnimations && isLiquidGlass
    )
}

fun resolveAccentColor(
    mode: AccentColorMode,
    dynamicCoverAccent: Color?,
    materialYouAccent: Color?,
    isBatterySaver: Boolean = false
): Color = when (mode) {
    AccentColorMode.CORAL -> DefaultAccentCoral
    AccentColorMode.DYNAMIC_COVER ->
        if (!isBatterySaver && dynamicCoverAccent != null) dynamicCoverAccent else DefaultAccentCoral
    AccentColorMode.MATERIAL_YOU -> materialYouAccent ?: DefaultAccentCoral
    AccentColorMode.OCEAN_BLUE -> AccentOceanBlue
    AccentColorMode.EMERALD -> AccentEmerald
    AccentColorMode.VIOLET -> AccentViolet
    AccentColorMode.AMBER -> AccentAmber
}

fun resolveZukaTuneColors(
    spec: ResolvedThemeSpec,
    accent: Color
): ZukaTuneColors {
    val accentMuted = if (accent == DefaultAccentCoral) {
        DefaultAccentCoralMuted
    } else {
        Color(
            red = accent.red * 0.28f,
            green = accent.green * 0.28f,
            blue = accent.blue * 0.28f,
            alpha = 1f
        )
    }

    return when {
        spec.trueOledBlack -> ZukaTuneColors(
            background = TrueOledBlack,
            surface = TrueOledBlack,
            surfaceElevated = TrueOledBlack,
            accent = accent,
            accentMuted = accentMuted,
            textPrimary = DefaultTextPrimary,
            textSecondary = DefaultTextSecondary,
            divider = Color(0xFF262A36)
        )
        spec.isLiquidGlass -> ZukaTuneColors(
            background = Color(0xFF07080C),
            surface = Color(0xFF11131B),
            surfaceElevated = Color(0xFF1B1E2B),
            accent = accent,
            accentMuted = accentMuted,
            textPrimary = DefaultTextPrimary,
            textSecondary = DefaultTextSecondary,
            divider = Color(0xFF2C3144)
        )
        spec.isMinimalInstant -> ZukaTuneColors(
            background = DefaultAmoledBlack,
            surface = Color(0xFF121318),
            surfaceElevated = Color(0xFF191B23),
            accent = accent,
            accentMuted = accentMuted,
            textPrimary = DefaultTextPrimary,
            textSecondary = DefaultTextSecondary,
            divider = Color(0xFF2B2F3D)
        )
        else -> ZukaTuneColors(
            background = DefaultAmoledBlack,
            surface = DefaultSurfaceDark,
            surfaceElevated = DefaultSurfaceElevated,
            accent = accent,
            accentMuted = accentMuted,
            textPrimary = DefaultTextPrimary,
            textSecondary = DefaultTextSecondary,
            divider = DefaultDividerSubtle
        )
    }
}
