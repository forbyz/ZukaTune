package com.zukatune.app.data.spotify

import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import kotlin.math.abs

/**
 * Normalizes track metadata and picks the closest Spotify match for a local/YT song
 * when syncing local playlists to Spotify.
 */
object LocalPlaylistSyncMatcher {
    private val PAREN_NOISE_REGEX = Regex(
        """[\(\[][^\)\]]*(?:official|music\s*video|lyric|audio|video|visualizer|live|mv|hd|4k|hq|remaster|explicit|clean)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val DASH_NOISE_REGEX = Regex(
        """\s*(?:-|—|\|)\s*(?:official.*|lyric.*|music\s*video.*|audio.*|remaster.*|mv)$""",
        RegexOption.IGNORE_CASE
    )
    private val FEAT_REGEX = Regex("""\b(?:feat|ft|featuring)\.?\b.*$""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun buildSearchQuery(song: Song): String {
        val cleanedTitle = stripNoise(song.title)
            .ifBlank { song.title.trim() }
        val rawArtist = song.artist.trim()
        val primaryArtist = rawArtist
            .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
            ?.split(",", "&", " x ", " feat.", " ft.")
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        return listOf(cleanedTitle, primaryArtist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    fun pickBestSpotifyTrack(song: Song, candidates: List<SpotifyTrack>): SpotifyTrack? {
        if (candidates.isEmpty()) return null
        val targetTitle = normalizeText(stripNoise(song.title).ifBlank { song.title })
        val targetTitleTokens = tokenize(targetTitle)
        val targetArtists = extractArtistTokens(song.artist)
        val hasKnownArtist = song.artist.isNotBlank() && !song.artist.equals("Unknown Artist", ignoreCase = true)

        var bestScore = Int.MIN_VALUE
        var bestTrack: SpotifyTrack? = null

        for (candidate in candidates) {
            if (candidate.id.isBlank()) continue
            val candTitle = normalizeText(stripNoise(candidate.title).ifBlank { candidate.title })
            val candTitleTokens = tokenize(candTitle)
            if (candTitle.isBlank()) continue

            var score = 0
            when {
                candTitle == targetTitle -> score += 65
                candTitle.contains(targetTitle) || targetTitle.contains(candTitle) -> score += 40
            }

            val titleOverlap = jaccardSimilarity(targetTitleTokens, candTitleTokens)
            score += (titleOverlap * 35.0).toInt()

            val candArtists = extractArtistTokens(
                (candidate.artists + candidate.artist).joinToString(", ")
            )
            if (hasKnownArtist && targetArtists.isNotEmpty() && candArtists.isNotEmpty()) {
                val matchedArtist = targetArtists.any { t ->
                    t in candArtists || candArtists.any { c -> c.contains(t) || t.contains(c) }
                }
                score += if (matchedArtist) 35 else -30
            }

            if (song.durationSeconds > 0 && candidate.durationMs > 0) {
                val diffSec = abs(song.durationSeconds - (candidate.durationMs / 1000))
                score += when {
                    diffSec <= 5 -> 20
                    diffSec <= 12 -> 10
                    diffSec > 45 -> -25
                    else -> 0
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestTrack = candidate
            }
        }

        return if (bestScore >= MIN_ACCEPT_SCORE) bestTrack else null
    }

    private fun stripNoise(text: String): String = text
        .replace(PAREN_NOISE_REGEX, " ")
        .replace(DASH_NOISE_REGEX, "")
        .replace(FEAT_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

    private fun normalizeText(text: String): String = text
        .lowercase()
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

    private fun tokenize(normalized: String): Set<String> = normalized
        .split(' ')
        .filter { it.isNotBlank() }
        .toSet()

    private fun extractArtistTokens(artistText: String): Set<String> {
        if (artistText.equals("Unknown Artist", ignoreCase = true)) return emptySet()
        return artistText
            .split(",", "&", ";", " x ", " feat.", " ft.", "·", "/")
            .map { normalizeText(it) }
            .filter { it.length >= 2 }
            .toSet()
    }

    private fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.count { it in b }
        if (inter == 0) return 0.0
        val union = a.size + b.size - inter
        return inter.toDouble() / union.toDouble()
    }

    private const val MIN_ACCEPT_SCORE = 45
}
