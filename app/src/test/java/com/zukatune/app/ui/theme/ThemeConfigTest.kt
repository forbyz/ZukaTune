package com.zukatune.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeConfigTest {

    @Test
    fun `ThemePreset fromName resolves valid names and falls back to FULL_ANIMATION_BLUR`() {
        assertEquals(ThemePreset.FULL_ANIMATION_BLUR, ThemePreset.fromName("FULL_ANIMATION_BLUR"))
        assertEquals(ThemePreset.LIQUID_GLASS, ThemePreset.fromName("LIQUID_GLASS"))
        assertEquals(ThemePreset.MINIMAL_INSTANT, ThemePreset.fromName("MINIMAL_INSTANT"))
        assertEquals(ThemePreset.BATTERY_SAVER, ThemePreset.fromName("BATTERY_SAVER"))
        assertEquals(ThemePreset.FULL_ANIMATION_BLUR, ThemePreset.fromName(null))
        assertEquals(ThemePreset.FULL_ANIMATION_BLUR, ThemePreset.fromName(""))
        assertEquals(ThemePreset.FULL_ANIMATION_BLUR, ThemePreset.fromName("UNKNOWN"))
    }

    @Test
    fun `AccentColorMode fromName resolves valid names and falls back to CORAL`() {
        assertEquals(AccentColorMode.CORAL, AccentColorMode.fromName("CORAL"))
        assertEquals(AccentColorMode.DYNAMIC_COVER, AccentColorMode.fromName("DYNAMIC_COVER"))
        assertEquals(AccentColorMode.MATERIAL_YOU, AccentColorMode.fromName("MATERIAL_YOU"))
        assertEquals(AccentColorMode.OCEAN_BLUE, AccentColorMode.fromName("OCEAN_BLUE"))
        assertEquals(AccentColorMode.EMERALD, AccentColorMode.fromName("EMERALD"))
        assertEquals(AccentColorMode.VIOLET, AccentColorMode.fromName("VIOLET"))
        assertEquals(AccentColorMode.AMBER, AccentColorMode.fromName("AMBER"))
        assertEquals(AccentColorMode.CORAL, AccentColorMode.fromName(null))
        assertEquals(AccentColorMode.CORAL, AccentColorMode.fromName("INVALID"))
    }

    @Test
    fun `ThemePreset defaultConfig applies expected flags and preserves accentMode`() {
        val full = ThemePreset.FULL_ANIMATION_BLUR.defaultConfig(AccentColorMode.OCEAN_BLUE)
        assertEquals(AccentColorMode.OCEAN_BLUE, full.accentMode)
        assertFalse(full.trueOledBlack)
        assertTrue(full.enableBlur)
        assertTrue(full.enableAnimations)
        assertFalse(full.compactLists)

        val glass = ThemePreset.LIQUID_GLASS.defaultConfig(AccentColorMode.DYNAMIC_COVER)
        assertEquals(AccentColorMode.DYNAMIC_COVER, glass.accentMode)
        assertFalse(glass.trueOledBlack)
        assertTrue(glass.enableBlur)
        assertTrue(glass.enableAnimations)
        assertFalse(glass.compactLists)

        val minimal = ThemePreset.MINIMAL_INSTANT.defaultConfig(AccentColorMode.EMERALD)
        assertEquals(AccentColorMode.EMERALD, minimal.accentMode)
        assertFalse(minimal.trueOledBlack)
        assertFalse(minimal.enableBlur)
        assertFalse(minimal.enableAnimations)
        assertTrue(minimal.compactLists)

        val battery = ThemePreset.BATTERY_SAVER.defaultConfig(AccentColorMode.VIOLET)
        assertEquals(AccentColorMode.VIOLET, battery.accentMode)
        assertTrue(battery.trueOledBlack)
        assertFalse(battery.enableBlur)
        assertFalse(battery.enableAnimations)
        assertFalse(battery.compactLists)
        assertTrue(battery.isBatterySaver)
    }

    @Test
    fun `resolveThemeSpec enforces BATTERY_SAVER overrides regardless of fine-tuning flags`() {
        val raw = ThemeConfig(
            preset = ThemePreset.BATTERY_SAVER,
            accentMode = AccentColorMode.DYNAMIC_COVER,
            trueOledBlack = false,
            enableBlur = true,
            enableAnimations = true,
            compactLists = true
        )
        val spec = resolveThemeSpec(raw)
        assertTrue(spec.isBatterySaver)
        assertTrue(spec.trueOledBlack)
        assertFalse(spec.enableBlur)
        assertFalse(spec.enableAnimations)
        assertTrue(spec.compactLists)
        assertEquals(256, spec.maxCoverDecodePx)
        assertEquals(0, spec.navTransitionDurationMs)
        assertFalse(spec.allowDynamicBackdrop)
        assertFalse(spec.allowMarquee)
        assertFalse(spec.allowCoverScaleAnimation)
        assertFalse(spec.allowPressBounce)
    }

    @Test
    fun `resolveThemeSpec honors fine-tuning on non-battery presets`() {
        val customFull = ThemePreset.FULL_ANIMATION_BLUR.defaultConfig().copy(
            trueOledBlack = true,
            enableBlur = false,
            compactLists = true
        )
        val fullSpec = resolveThemeSpec(customFull)
        assertTrue(fullSpec.trueOledBlack)
        assertFalse(fullSpec.enableBlur)
        assertTrue(fullSpec.enableAnimations)
        assertTrue(fullSpec.compactLists)
        assertEquals(512, fullSpec.maxCoverDecodePx)
        assertEquals(240, fullSpec.navTransitionDurationMs)
        assertTrue(fullSpec.allowDynamicBackdrop)
        assertTrue(fullSpec.allowMarquee)
        assertTrue(fullSpec.allowCoverScaleAnimation)
        assertFalse(fullSpec.allowPressBounce)

        val glassEnabled = resolveThemeSpec(ThemePreset.LIQUID_GLASS.defaultConfig())
        assertTrue(glassEnabled.isLiquidGlass)
        assertTrue(glassEnabled.allowPressBounce)

        val glassNoAnim = resolveThemeSpec(
            ThemePreset.LIQUID_GLASS.defaultConfig().copy(enableAnimations = false)
        )
        assertFalse(glassNoAnim.allowPressBounce)
        assertEquals(0, glassNoAnim.navTransitionDurationMs)

        val minimalSpec = resolveThemeSpec(ThemePreset.MINIMAL_INSTANT.defaultConfig())
        assertTrue(minimalSpec.isMinimalInstant)
        assertEquals(0, minimalSpec.navTransitionDurationMs)
        assertTrue(minimalSpec.compactLists)
        assertFalse(minimalSpec.allowMarquee)
    }

    @Test
    fun `resolveZukaTuneColors produces pure 0xFF000000 surfaces for trueOledBlack`() {
        val batteryColors = resolveZukaTuneColors(
            spec = resolveThemeSpec(ThemePreset.BATTERY_SAVER.defaultConfig()),
            accent = DefaultAccentCoral
        )
        assertEquals(TrueOledBlack, batteryColors.background)
        assertEquals(TrueOledBlack, batteryColors.surface)
        assertEquals(TrueOledBlack, batteryColors.surfaceElevated)
        assertEquals(Color(0xFF000000), batteryColors.background)

        val fullColors = resolveZukaTuneColors(
            spec = resolveThemeSpec(ThemePreset.FULL_ANIMATION_BLUR.defaultConfig()),
            accent = DefaultAccentCoral
        )
        assertEquals(DefaultAmoledBlack, fullColors.background)
        assertNotEquals(TrueOledBlack, fullColors.background)
    }

    @Test
    fun `resolveAccentColor handles static modes, cover dynamic, battery fallback, and Material You`() {
        val coverAccent = Color(0xFF22DD88)
        val materialAccent = Color(0xFF88CCFF)

        assertEquals(
            coverAccent,
            resolveAccentColor(AccentColorMode.DYNAMIC_COVER, coverAccent, materialAccent, isBatterySaver = false)
        )
        assertEquals(
            DefaultAccentCoral,
            resolveAccentColor(AccentColorMode.DYNAMIC_COVER, coverAccent, materialAccent, isBatterySaver = true)
        )
        assertEquals(
            DefaultAccentCoral,
            resolveAccentColor(AccentColorMode.DYNAMIC_COVER, null, materialAccent, isBatterySaver = false)
        )
        assertEquals(
            materialAccent,
            resolveAccentColor(AccentColorMode.MATERIAL_YOU, coverAccent, materialAccent, isBatterySaver = false)
        )
        assertEquals(
            DefaultAccentCoral,
            resolveAccentColor(AccentColorMode.MATERIAL_YOU, coverAccent, null, isBatterySaver = false)
        )
        assertEquals(
            AccentColorMode.OCEAN_BLUE.previewColor,
            resolveAccentColor(AccentColorMode.OCEAN_BLUE, coverAccent, materialAccent, isBatterySaver = false)
        )
    }

    @Test
    fun `CoverPaletteExtractor extracts vivid high-contrast accent and falls back on monochrome`() {
        val emptyPalette = CoverPaletteExtractor.extractPaletteFromArgbPixels(IntArray(0))
        assertEquals(DefaultAccentCoral, emptyPalette.accent)

        val midGray = IntArray(32) { 0xFF888888.toInt() }
        val neutralPalette = CoverPaletteExtractor.extractPaletteFromArgbPixels(midGray)
        assertEquals(DefaultAccentCoral, neutralPalette.accent)

        val brightCyan = 0xFF00FFFF.toInt()
        val cyanPalette = CoverPaletteExtractor.extractPaletteFromArgbPixels(IntArray(64) { brightCyan })
        val accentMax = maxOf(cyanPalette.accent.red, cyanPalette.accent.green, cyanPalette.accent.blue)
        assertTrue("Accent brightness should be high contrast ($accentMax)", accentMax in 0.75f..0.97f)
        assertTrue("Accent should preserve cyan dominance", cyanPalette.accent.blue > cyanPalette.accent.red)
    }
}
