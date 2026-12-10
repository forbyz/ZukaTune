package com.zukatune.app.ui.screens

import com.zukatune.app.model.EnrichedLyricLine
import com.zukatune.app.model.LyricsDisplayPrefs
import com.zukatune.app.model.LyricsEnhancement
import com.zukatune.app.model.LyricsLine
import com.zukatune.app.model.LyricsResult
import com.zukatune.app.ui.LyricsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineLyricsResolverTest {

    @Test
    fun `resolves synced non-Japanese lyric with translation and no romaji`() {
        val lyrics = LyricsResult(
            videoId = "vid_en",
            syncedLines = listOf(
                LyricsLine(2_000L, "Hello from the other side"),
                LyricsLine(6_000L, "I must have called a thousand times")
            ),
            plainText = "Hello from the other side",
            source = "LrcLib",
            isSynced = true
        )
        val enhancement = LyricsEnhancement(
            videoId = "vid_en",
            hasJapanese = false,
            lines = listOf(
                EnrichedLyricLine(2_000L, "Hello from the other side", translationId = "Halo dari sisi lain"),
                EnrichedLyricLine(6_000L, "I must have called a thousand times", translationId = "Aku pasti sudah menelepon ribuan kali")
            )
        )

        val frame = resolveInlineLyricFrame(
            songVideoId = "vid_en",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = enhancement,
            displayPrefs = LyricsDisplayPrefs(),
            positionMs = 6_500L,
            offsetMs = 0L
        )

        assertNotNull(frame)
        assertEquals(1, frame?.lineIndex)
        assertEquals("I must have called a thousand times", frame?.primaryLine)
        assertNull(frame?.romajiLine)
        assertEquals("Aku pasti sudah menelepon ribuan kali", frame?.translationLine)
    }

    @Test
    fun `resolves synced Japanese lyric with original kanji-kana, romaji, and translation`() {
        val lyrics = LyricsResult(
            videoId = "vid_jp",
            syncedLines = listOf(
                LyricsLine(4_000L, "夜空を駆ける"),
                LyricsLine(9_000L, "夢の続き")
            ),
            plainText = "夜空を駆ける\n夢の続き",
            source = "SimpMusic",
            isSynced = true
        )
        val enhancement = LyricsEnhancement(
            videoId = "vid_jp",
            hasJapanese = true,
            lines = listOf(
                EnrichedLyricLine(
                    timestampMs = 4_000L,
                    originalText = "夜空を駆ける",
                    romaji = "yozora o kakeru",
                    translationId = "Berlari melintasi langit malam"
                ),
                EnrichedLyricLine(
                    timestampMs = 9_000L,
                    originalText = "夢の続き",
                    romaji = "yume no tsuzuki",
                    translationId = "Kelanjutan mimpi"
                )
            )
        )

        val frame = resolveInlineLyricFrame(
            songVideoId = "vid_jp",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = enhancement,
            displayPrefs = LyricsDisplayPrefs(showRomaji = true, showTranslationId = true),
            positionMs = 4_500L,
            offsetMs = 0L
        )

        assertEquals(
            InlineLyricFrame(
                lineIndex = 0,
                primaryLine = "夜空を駆ける",
                romajiLine = "yozora o kakeru",
                translationLine = "Berlari melintasi langit malam"
            ),
            frame
        )
    }

    @Test
    fun `falls back to local romaji for Japanese kana when enhancement is missing`() {
        val lyrics = LyricsResult(
            videoId = "vid_kana",
            syncedLines = listOf(LyricsLine(1_000L, "ありがとう")),
            plainText = "ありがとう",
            source = "LrcLib",
            isSynced = true
        )

        val frame = resolveInlineLyricFrame(
            songVideoId = "vid_kana",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = null,
            displayPrefs = LyricsDisplayPrefs(showRomaji = true, showTranslationId = true),
            positionMs = 1_500L,
            offsetMs = 0L
        )

        assertNotNull(frame)
        assertEquals("ありがとう", frame?.primaryLine)
        assertTrue(!frame?.romajiLine.isNullOrBlank())
        assertEquals("arigatou", frame?.romajiLine)
        assertNull(frame?.translationLine)
    }

    @Test
    fun `respects showRomaji and showTranslationId display preferences`() {
        val lyrics = LyricsResult(
            videoId = "vid_prefs",
            syncedLines = listOf(LyricsLine(1_000L, "夜空を駆ける")),
            plainText = "夜空を駆ける",
            source = "LrcLib",
            isSynced = true
        )
        val enhancement = LyricsEnhancement(
            videoId = "vid_prefs",
            hasJapanese = true,
            lines = listOf(
                EnrichedLyricLine(
                    timestampMs = 1_000L,
                    originalText = "夜空を駆ける",
                    romaji = "yozora o kakeru",
                    translationId = "Berlari melintasi langit malam"
                )
            )
        )

        val noRomaji = resolveInlineLyricFrame(
            songVideoId = "vid_prefs",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = enhancement,
            displayPrefs = LyricsDisplayPrefs(showRomaji = false, showTranslationId = true),
            positionMs = 1_500L,
            offsetMs = 0L
        )
        assertNull(noRomaji?.romajiLine)
        assertEquals("Berlari melintasi langit malam", noRomaji?.translationLine)

        val noTranslation = resolveInlineLyricFrame(
            songVideoId = "vid_prefs",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = enhancement,
            displayPrefs = LyricsDisplayPrefs(showRomaji = true, showTranslationId = false),
            positionMs = 1_500L,
            offsetMs = 0L
        )
        assertEquals("yozora o kakeru", noTranslation?.romajiLine)
        assertNull(noTranslation?.translationLine)
    }

    @Test
    fun `suppresses duplicate translation matching original line case-insensitively`() {
        val lyrics = LyricsResult(
            videoId = "vid_id",
            syncedLines = listOf(LyricsLine(1_000L, "Hati-Hati di Jalan")),
            plainText = "Hati-Hati di Jalan",
            source = "LrcLib",
            isSynced = true
        )
        val enhancement = LyricsEnhancement(
            videoId = "vid_id",
            hasJapanese = false,
            lines = listOf(
                EnrichedLyricLine(
                    timestampMs = 1_000L,
                    originalText = "Hati-Hati di Jalan",
                    translationId = "hati-hati di jalan"
                )
            )
        )

        val frame = resolveInlineLyricFrame(
            songVideoId = "vid_id",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = enhancement,
            displayPrefs = LyricsDisplayPrefs(),
            positionMs = 2_000L,
            offsetMs = 0L
        )

        assertNotNull(frame)
        assertEquals("Hati-Hati di Jalan", frame?.primaryLine)
        assertNull(frame?.translationLine)
    }

    @Test
    fun `applies sync offsetMs accurately`() {
        val lyrics = LyricsResult(
            videoId = "vid_offset",
            syncedLines = listOf(
                LyricsLine(2_000L, "First line"),
                LyricsLine(5_000L, "Second line")
            ),
            plainText = "First line\nSecond line",
            source = "LrcLib",
            isSynced = true
        )

        val frame = resolveInlineLyricFrame(
            songVideoId = "vid_offset",
            lyricsState = LyricsUiState.Loaded(lyrics),
            enhancement = null,
            displayPrefs = LyricsDisplayPrefs(),
            positionMs = 4_200L,
            offsetMs = 1_000L
        )

        assertNotNull(frame)
        assertEquals(1, frame?.lineIndex)
        assertEquals("Second line", frame?.primaryLine)
    }

    @Test
    fun `returns null for intro, instrumental, unsynced, non-loaded, and mismatched videoId`() {
        val syncedLyrics = LyricsResult(
            videoId = "vid_1",
            syncedLines = listOf(
                LyricsLine(5_000L, "♪"),
                LyricsLine(10_000L, "Real lyric")
            ),
            plainText = "♪\nReal lyric",
            source = "LrcLib",
            isSynced = true
        )
        val unsyncedLyrics = LyricsResult(
            videoId = "vid_1",
            syncedLines = emptyList(),
            plainText = "Plain text lyric",
            source = "YTMusic",
            isSynced = false
        )

        // Before first timestamp (intro)
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.Loaded(syncedLyrics),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 1_000L,
                offsetMs = 0L
            )
        )

        // Instrumental symbol-only line
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.Loaded(syncedLyrics),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 6_000L,
                offsetMs = 0L
            )
        )

        // Unsynced lyrics
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.Loaded(unsyncedLyrics),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 12_000L,
                offsetMs = 0L
            )
        )

        // Non-loaded states
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.Idle,
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 12_000L,
                offsetMs = 0L
            )
        )
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.Loading("vid_1"),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 12_000L,
                offsetMs = 0L
            )
        )
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_1",
                lyricsState = LyricsUiState.NotFound("vid_1", "Not found"),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 12_000L,
                offsetMs = 0L
            )
        )

        // Mismatched videoId
        assertNull(
            resolveInlineLyricFrame(
                songVideoId = "vid_other",
                lyricsState = LyricsUiState.Loaded(syncedLyrics),
                enhancement = null,
                displayPrefs = LyricsDisplayPrefs(),
                positionMs = 12_000L,
                offsetMs = 0L
            )
        )
    }
}
