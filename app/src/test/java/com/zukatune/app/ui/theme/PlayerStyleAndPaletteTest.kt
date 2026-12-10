package com.zukatune.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStyleAndPaletteTest {

    @Test
    fun `PlayerLayout fromName resolves valid names and falls back to NATIVE`() {
        assertEquals(PlayerLayout.NATIVE, PlayerLayout.fromName("NATIVE"))
        assertEquals(PlayerLayout.APPLE_MUSIC, PlayerLayout.fromName("APPLE_MUSIC"))
        assertEquals("Immersive Mode", PlayerLayout.APPLE_MUSIC.label)
        assertEquals(PlayerLayout.NATIVE, PlayerLayout.fromName(null))
        assertEquals(PlayerLayout.NATIVE, PlayerLayout.fromName(""))
        assertEquals(PlayerLayout.NATIVE, PlayerLayout.fromName("UNKNOWN_STYLE"))
        assertEquals(PlayerLayout.NATIVE, PlayerLayout.fromName("apple_music"))
    }

    @Test
    fun `PlayerStyleConfig defaults and copy updates behave as expected`() {
        val defaults = PlayerStyleConfig()
        assertEquals(PlayerLayout.NATIVE, defaults.layout)
        assertTrue(defaults.dynamicBackdrop)
        assertTrue(defaults.coverScaleAnimation)
        assertTrue(defaults.showVolumeSlider)
        assertTrue(defaults.showRemainingTime)
        assertTrue(defaults.showQualityBadge)
        assertTrue(defaults.swipeToDismiss)
        assertTrue(defaults.showInlineLyrics)

        val customized = defaults.copy(
            layout = PlayerLayout.APPLE_MUSIC,
            dynamicBackdrop = false,
            showVolumeSlider = false,
            showRemainingTime = false,
            showInlineLyrics = false
        )
        assertEquals(PlayerLayout.APPLE_MUSIC, customized.layout)
        assertFalse(customized.dynamicBackdrop)
        assertTrue(customized.coverScaleAnimation)
        assertFalse(customized.showVolumeSlider)
        assertFalse(customized.showRemainingTime)
        assertTrue(customized.showQualityBadge)
        assertTrue(customized.swipeToDismiss)
        assertFalse(customized.showInlineLyrics)
    }

    @Test
    fun `extractPaletteFromArgbPixels returns Default on empty or transparent pixels`() {
        assertEquals(AmbientPalette.Default, CoverPaletteExtractor.extractPaletteFromArgbPixels(IntArray(0)))

        val transparent = IntArray(16) { 0x00FF0000 }
        assertEquals(AmbientPalette.Default, CoverPaletteExtractor.extractPaletteFromArgbPixels(transparent))
    }

    @Test
    fun `extractPaletteFromArgbPixels clamps vivid bright colors for crisp white text contrast`() {
        val brightYellow = 0xFFFFFF00.toInt()
        val brightCyan = 0xFF00FFFF.toInt()
        val pixels = IntArray(100) { idx ->
            if (idx < 65) brightYellow else brightCyan
        }

        val palette = CoverPaletteExtractor.extractPaletteFromArgbPixels(pixels)

        val pMax = maxOf(palette.primary.red, palette.primary.green, palette.primary.blue)
        val sMax = maxOf(palette.secondary.red, palette.secondary.green, palette.secondary.blue)
        val bMax = maxOf(palette.base.red, palette.base.green, palette.base.blue)

        assertTrue("Primary value too bright ($pMax)", pMax in 0.23f..0.43f)
        assertTrue("Secondary value too bright ($sMax)", sMax in 0.14f..0.31f)
        assertTrue("Base value too bright ($bMax)", bMax in 0.04f..0.11f)
        assertTrue("Primary should stay yellowish (r & g > b)", palette.primary.red > palette.primary.blue)
        assertTrue("Secondary should pick cyan (b > r)", palette.secondary.blue > palette.secondary.red)
    }

    @Test
    fun `extractPaletteFromArgbPixels handles monochrome and near-black pixels safely`() {
        val pureBlack = IntArray(32) { 0xFF050505.toInt() }
        assertEquals(AmbientPalette.Default, CoverPaletteExtractor.extractPaletteFromArgbPixels(pureBlack))

        val midGray = IntArray(32) { 0xFF888888.toInt() }
        val neutralPalette = CoverPaletteExtractor.extractPaletteFromArgbPixels(midGray)
        val pMax = maxOf(neutralPalette.primary.red, neutralPalette.primary.green, neutralPalette.primary.blue)
        val sMax = maxOf(neutralPalette.secondary.red, neutralPalette.secondary.green, neutralPalette.secondary.blue)
        assertTrue("Neutral primary value should stay dark ($pMax)", pMax in 0.23f..0.43f)
        assertTrue("Neutral secondary value should stay dark ($sMax)", sMax in 0.14f..0.31f)
    }
}
