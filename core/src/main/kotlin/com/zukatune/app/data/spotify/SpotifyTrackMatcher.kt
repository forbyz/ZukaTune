package com.zukatune.app.data.spotify

import com.zukatune.app.data.innertube.VideoContentClassifier
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import kotlin.math.abs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SpotifyTrackMatcher(
    private val searchSongs: suspend (String) -> List<Song>,
    private val readCachedVideoId: suspend (String) -> String? = { null },
    private val writeCachedVideoId: suspend (String, String, Float) -> Unit = { _, _, _ -> }
) {
    private val cacheMutex = Mutex()
    private val memoryCache = object : LinkedHashMap<String, Song>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Song>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    suspend fun resolve(track: SpotifyTrack): Song? {
        if (track.id.isBlank() || track.title.isBlank()) return null

        cacheMutex.withLock {
            memoryCache[track.id]?.let { return it }
        }

        val persistedVideoId = runCatching { readCachedVideoId(track.id) }.getOrNull()
        if (!persistedVideoId.isNullOrBlank()) {
            val hydrated = Song(
                videoId = persistedVideoId,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationSeconds = (track.durationMs / 1000).coerceAtLeast(0),
                thumbnailUrl = track.thumbnailUrl,
                musicVideoType = MusicVideoType.ATV,
                contentCategory = ContentCategory.OFFICIAL_TRACK
            )
            cacheMutex.withLock { memoryCache[track.id] = hydrated }
            return hydrated
        }

        val query = buildSearchQuery(track)
        val rawCandidates = runCatching { searchSongs(query) }.getOrDefault(emptyList())
            .distinctBy { it.videoId }
        if (rawCandidates.isEmpty()) return null

        val cleanCandidates = rawCandidates
            .filterNot { VideoContentClassifier.isGameOrAnimeClip(it) }
            .ifEmpty { rawCandidates }

        val bestMatch = cleanCandidates
            .map { candidate -> candidate to scoreCandidate(track, candidate) }
            .maxByOrNull { it.second }
            ?: return null

        if (bestMatch.second < MIN_MATCH_SCORE) return null

        val best = bestMatch.first
        val resolved = best.copy(
            title = track.title.ifBlank { best.title },
            artist = track.artist.ifBlank { best.artist },
            album = track.album.ifBlank { best.album },
            durationSeconds = if (track.durationMs > 0) track.durationMs / 1000 else best.durationSeconds,
            thumbnailUrl = track.thumbnailUrl.ifBlank { best.thumbnailUrl }
        )

        cacheMutex.withLock { memoryCache[track.id] = resolved }
        runCatching { writeCachedVideoId(track.id, resolved.videoId, bestMatch.second.toFloat()) }
        return resolved
    }

    fun scoreCandidate(track: SpotifyTrack, candidate: Song): Double {
        val spTitle = normalize(track.title)
        val spArtist = normalize(track.artists.firstOrNull().orEmpty().ifBlank { track.artist })
        val candTitle = normalize(candidate.title)
        val candArtist = normalize(candidate.artist)

        val titleSim = diceSimilarity(spTitle, candTitle)
        val artistSim = diceSimilarity(spArtist, candArtist)
        val durScore = durationScore(track.durationMs, candidate.durationSeconds)
        val atvBonus = if (candidate.musicVideoType == MusicVideoType.ATV) ATV_BONUS else 0.0

        val base = (TITLE_WEIGHT * titleSim) + (ARTIST_WEIGHT * artistSim) + (DURATION_WEIGHT * durScore)
        return (base + atvBonus).coerceIn(0.0, 1.0)
    }

    companion object {
        const val MIN_MATCH_SCORE = 0.35
        private const val TITLE_WEIGHT = 0.55
        private const val ARTIST_WEIGHT = 0.35
        private const val DURATION_WEIGHT = 0.10
        private const val ATV_BONUS = 0.08
        private const val MAX_CACHE_ENTRIES = 512

        private val FEAT_REGEX = Regex("\\((?:feat|ft)\\..*?\\)", RegexOption.IGNORE_CASE)
        private val BRACKET_REGEX = Regex("\\[.*?]")
        private val EDITION_REGEX = Regex("\\(.*?(?:remaster|remix|deluxe|version).*?\\)", RegexOption.IGNORE_CASE)
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun buildSearchQuery(track: SpotifyTrack): String {
            val primaryArtist = track.artists.firstOrNull().orEmpty().ifBlank { track.artist }
            return if (primaryArtist.isBlank() || primaryArtist.equals("Unknown Artist", ignoreCase = true)) {
                track.title
            } else {
                "$primaryArtist ${track.title}"
            }
        }

        fun normalize(raw: String): String =
            raw.lowercase()
                .replace(FEAT_REGEX, "")
                .replace(BRACKET_REGEX, "")
                .replace(EDITION_REGEX, "")
                .replace(NON_ALNUM_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()

        fun diceSimilarity(a: String, b: String): Double {
            if (a == b) return 1.0
            if (a.length < 2 || b.length < 2) return 0.0
            val bigramsA = a.windowed(2).toSet()
            val bigramsB = b.windowed(2).toSet()
            val shared = bigramsA.count { it in bigramsB }
            return (2.0 * shared) / (bigramsA.size + bigramsB.size)
        }

        fun durationScore(spotifyDurationMs: Int, candidateDurationSec: Int): Double {
            if (spotifyDurationMs <= 0 || candidateDurationSec <= 0) return 0.5
            val diffSec = abs((spotifyDurationMs / 1000) - candidateDurationSec)
            return when {
                diffSec <= 2 -> 1.0
                diffSec <= 5 -> 0.8
                diffSec <= 10 -> 0.5
                diffSec <= 30 -> 0.2
                else -> 0.0
            }
        }
    }
}
