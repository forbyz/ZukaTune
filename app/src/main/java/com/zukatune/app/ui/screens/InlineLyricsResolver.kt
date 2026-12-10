package com.zukatune.app.ui.screens

import com.zukatune.app.data.lyrics.JapaneseRomajiEngine
import com.zukatune.app.data.lyrics.LrcParser
import com.zukatune.app.model.LyricsDisplayPrefs
import com.zukatune.app.model.LyricsEnhancement
import com.zukatune.app.ui.LyricsUiState

internal data class InlineLyricFrame(
    val lineIndex: Int,
    val primaryLine: String,
    val romajiLine: String? = null,
    val translationLine: String? = null
)

private val INLINE_LYRICS_SYMBOL_ONLY_REGEX = Regex("""^[\s♪♫•・〜~\-]+$""")

/**
 * Resolves the single active synced lyric line and optional Japanese Romaji / Indonesian
 * translation for the player inline overlay.
 */
internal fun resolveInlineLyricFrame(
    songVideoId: String,
    lyricsState: LyricsUiState,
    enhancement: LyricsEnhancement?,
    displayPrefs: LyricsDisplayPrefs,
    positionMs: Long,
    offsetMs: Long
): InlineLyricFrame? {
    val result = (lyricsState as? LyricsUiState.Loaded)?.result ?: return null
    if (result.videoId != songVideoId || !result.isSynced || result.syncedLines.isEmpty()) {
        return null
    }

    val effectivePosMs = (positionMs + offsetMs).coerceAtLeast(0L)
    val activeIndex = LrcParser.findActiveLineIndex(result.syncedLines, effectivePosMs)
    if (activeIndex < 0) return null

    val rawLine = result.syncedLines[activeIndex].text.trim()
    if (rawLine.isEmpty() || INLINE_LYRICS_SYMBOL_ONLY_REGEX.matches(rawLine)) {
        return null
    }

    val enrichedLines = enhancement?.takeIf { it.videoId == result.videoId }?.lines
    val enrichedLine = when {
        enrichedLines == null -> null
        enrichedLines.size == result.syncedLines.size -> enrichedLines[activeIndex]
        else -> enrichedLines.getOrNull(activeIndex)?.takeIf { it.originalText.trim() == rawLine }
    }

    val romajiLine = if (displayPrefs.showRomaji && JapaneseRomajiEngine.containsJapanese(rawLine)) {
        val candidate = enrichedLine?.romaji?.trim()
            ?.takeIf { it.isNotEmpty() && !JapaneseRomajiEngine.containsJapanese(it) }
            ?: JapaneseRomajiEngine.processLine(
                text = rawLine,
                mode = displayPrefs.romajiMode
            ).romaji.trim()
                .takeIf { it.isNotEmpty() && !JapaneseRomajiEngine.containsJapanese(it) }
        candidate?.takeIf { !it.equals(rawLine, ignoreCase = true) }
    } else {
        null
    }

    val translationLine = if (displayPrefs.showTranslationId) {
        enrichedLine?.translationId?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(rawLine, ignoreCase = true) }
    } else {
        null
    }

    return InlineLyricFrame(
        lineIndex = activeIndex,
        primaryLine = rawLine,
        romajiLine = romajiLine,
        translationLine = translationLine
    )
}
