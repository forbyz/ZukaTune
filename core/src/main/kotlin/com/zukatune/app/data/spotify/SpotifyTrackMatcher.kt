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
    private val writeCachedVideoId: suspend (String, String, Float) -> Unit = { _, _, _ -> },
    private val avoidMusicVideosProvider: () -> Boolean = { false },
    private val searchVideos: suspend (String) -> List<Song> = { emptyList() },
    private val deleteCachedVideoId: suspend (String) -> Unit = {},
    private val isVideoPlayable: suspend (String) -> Boolean = { true },
    private val isVideoKnownUnplayable: (String) -> Boolean = { false }
) {
    private data class CandidateScore(
        val score: Double,
        val titleSim: Double,
        val artistSim: Double
    )

    private val cacheMutex = Mutex()
    private val memoryCache = object : LinkedHashMap<String, Song>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Song>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    suspend fun invalidate(spotifyTrackId: String) {
        if (spotifyTrackId.isBlank()) return
        cacheMutex.withLock {
            memoryCache.remove(spotifyTrackId)
        }
        runCatching { deleteCachedVideoId(spotifyTrackId) }
    }

    suspend fun resolve(
        track: SpotifyTrack,
        verifyPlayable: Boolean = false,
        excludeVideoIds: Set<String> = emptySet()
    ): Song? {
        if (track.id.isBlank() || track.title.isBlank()) return null

        val memCached = cacheMutex.withLock { memoryCache[track.id] }
        if (memCached != null) {
            val knownBad = verifyPlayable && isVideoKnownUnplayable(memCached.videoId)
            val usable = memCached.videoId !in excludeVideoIds &&
                (!verifyPlayable || (!knownBad && runCatching { isVideoPlayable(memCached.videoId) }.getOrDefault(false)))
            if (usable) return memCached
            cacheMutex.withLock { memoryCache.remove(track.id) }
            if (verifyPlayable && isVideoKnownUnplayable(memCached.videoId)) {
                runCatching { deleteCachedVideoId(track.id) }
            }
        }

        val persistedVideoId = runCatching { readCachedVideoId(track.id) }.getOrNull()
        if (!persistedVideoId.isNullOrBlank()) {
            val persistedKnownBad = verifyPlayable && isVideoKnownUnplayable(persistedVideoId)
            val persistedUsable = persistedVideoId !in excludeVideoIds &&
                (!verifyPlayable || (!persistedKnownBad && runCatching { isVideoPlayable(persistedVideoId) }.getOrDefault(false)))
            if (persistedUsable) {
                val hydrated = Song(
                    videoId = persistedVideoId,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSeconds = (track.durationMs / 1000).coerceAtLeast(0),
                    thumbnailUrl = track.thumbnailUrl,
                    musicVideoType = MusicVideoType.ATV,
                    contentCategory = ContentCategory.OFFICIAL_TRACK,
                    sourceTrackId = track.id
                )
                cacheMutex.withLock { memoryCache[track.id] = hydrated }
                return hydrated
            }
            if (verifyPlayable && isVideoKnownUnplayable(persistedVideoId)) {
                runCatching { deleteCachedVideoId(track.id) }
            }
        }

        val chosen = findBestCandidate(
            track = track,
            verifyPlayable = verifyPlayable,
            excludeVideoIds = excludeVideoIds
        ) ?: return null

        val best = chosen.first
        val resolved = best.copy(
            title = track.title.ifBlank { best.title },
            artist = track.artist.ifBlank { best.artist },
            album = track.album.ifBlank { best.album },
            durationSeconds = if (track.durationMs > 0) track.durationMs / 1000 else best.durationSeconds,
            thumbnailUrl = track.thumbnailUrl.ifBlank { best.thumbnailUrl },
            sourceTrackId = track.id
        )

        cacheMutex.withLock { memoryCache[track.id] = resolved }
        runCatching { writeCachedVideoId(track.id, resolved.videoId, chosen.second.toFloat()) }
        return resolved
    }

    suspend fun findPlayableAlternative(
        title: String,
        artist: String,
        durationSeconds: Int,
        excludeVideoIds: Set<String>
    ): Song? {
        if (title.isBlank()) return null
        val synthetic = SpotifyTrack(
            id = "",
            title = title,
            artist = artist,
            artists = listOf(artist).filter { it.isNotBlank() },
            durationMs = (durationSeconds * 1000).coerceAtLeast(0)
        )
        return findBestCandidate(
            track = synthetic,
            verifyPlayable = true,
            excludeVideoIds = excludeVideoIds
        )?.first
    }

    private suspend fun findBestCandidate(
        track: SpotifyTrack,
        verifyPlayable: Boolean,
        excludeVideoIds: Set<String>
    ): Pair<Song, Double>? {
        val probedIds = HashSet<String>()
        var remainingProbes = MAX_PLAYABILITY_PROBES

        suspend fun pickFirstUsable(ranked: List<Pair<Song, Double>>): Pair<Song, Double>? {
            for (entry in ranked) {
                val song = entry.first
                if (!verifyPlayable) return entry
                if (!probedIds.add(song.videoId)) continue
                if (remainingProbes <= 0) return null
                remainingProbes--
                if (isVideoKnownUnplayable(song.videoId)) continue
                if (runCatching { isVideoPlayable(song.videoId) }.getOrDefault(false)) {
                    return entry
                }
            }
            return null
        }

        suspend fun trySongList(rawCandidates: List<Song>): Pair<Song, Double>? {
            if (rawCandidates.isEmpty()) return null
            val preferred = rankCandidates(track, rawCandidates, excludeVideoIds, allowMusicVideos = false)
            pickFirstUsable(preferred)?.let { return it }
            if (verifyPlayable || preferred.isEmpty()) {
                val withMv = rankCandidates(track, rawCandidates, excludeVideoIds, allowMusicVideos = true)
                pickFirstUsable(withMv)?.let { return it }
            }
            return null
        }

        val pass1Query = buildSearchQuery(track)
        val pass1Candidates = runCatching { searchSongs(pass1Query) }
            .getOrDefault(emptyList())
            .distinctBy { it.videoId }
        trySongList(pass1Candidates)?.let { return it }

        val primaryArtist = track.artists.firstOrNull().orEmpty().ifBlank { track.artist }
        val normTitle = normalize(track.title)
        val normArtist = normalize(primaryArtist)
        val fallbackQuery = if (normTitle.isNotBlank() && normArtist.isNotBlank() && !normArtist.equals("unknown artist", ignoreCase = true)) {
            "$normTitle $normArtist"
        } else {
            normTitle.ifBlank { track.title }
        }
        val altQuery = if (fallbackQuery.equals(pass1Query, ignoreCase = true)) track.title else fallbackQuery
        if (altQuery.isNotBlank() && !altQuery.equals(pass1Query, ignoreCase = true)) {
            val pass2Candidates = runCatching { searchSongs(altQuery) }
                .getOrDefault(emptyList())
                .distinctBy { it.videoId }
            trySongList(pass2Candidates)?.let { return it }
        }

        val pass3Primary = runCatching { searchVideos(pass1Query) }
            .getOrDefault(emptyList())
            .distinctBy { it.videoId }
        pickFirstUsable(
            rankCandidates(track, pass3Primary, excludeVideoIds, allowMusicVideos = true)
        )?.let { return it }

        if (altQuery.isNotBlank() && !altQuery.equals(pass1Query, ignoreCase = true)) {
            val pass3Fallback = runCatching { searchVideos(altQuery) }
                .getOrDefault(emptyList())
                .distinctBy { it.videoId }
            pickFirstUsable(
                rankCandidates(track, pass3Fallback, excludeVideoIds, allowMusicVideos = true)
            )?.let { return it }
        }

        return null
    }

    private fun rankCandidates(
        track: SpotifyTrack,
        rawCandidates: List<Song>,
        excludeVideoIds: Set<String>,
        allowMusicVideos: Boolean
    ): List<Pair<Song, Double>> {
        val eligible = rawCandidates.filter {
            it.videoId.isNotBlank() &&
                it.videoId !in excludeVideoIds &&
                !isVideoKnownUnplayable(it.videoId)
        }
        if (eligible.isEmpty()) return emptyList()

        val nonClips = eligible
            .filterNot { VideoContentClassifier.isGameOrAnimeClip(it) }
            .ifEmpty { eligible }
        val cleanCandidates = if (!allowMusicVideos && avoidMusicVideosProvider()) {
            nonClips.filterNot { VideoContentClassifier.isMusicVideoOrYoutubeVideo(it) }
        } else {
            nonClips
        }
        if (cleanCandidates.isEmpty()) return emptyList()

        return cleanCandidates
            .mapIndexed { rankIndex, candidate ->
                candidate to scoreCandidateWithRank(track, candidate, rankIndex)
            }
            .filter { it.second >= MIN_MATCH_SCORE }
            .sortedByDescending { it.second }
    }

    private fun scoreCandidateWithRank(track: SpotifyTrack, candidate: Song, rankIndex: Int): Double {
        val details = computeScore(track, candidate)
        val rankBonus = if (details.artistSim >= 0.6 || details.titleSim >= 0.4) {
            when (rankIndex) {
                0 -> 0.06
                1 -> 0.04
                2 -> 0.02
                else -> 0.0
            }
        } else {
            0.0
        }
        return (details.score + rankBonus).coerceIn(0.0, 1.0)
    }

    fun scoreCandidate(track: SpotifyTrack, candidate: Song): Double =
        computeScore(track, candidate).score

    private fun computeScore(track: SpotifyTrack, candidate: Song): CandidateScore {
        val spTitle = normalize(track.title)
        val spArtists = (track.artists + track.artist)
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
            .distinct()
            .ifEmpty { listOf(track.artist) }
        val candTitleFull = normalize(candidate.title)
        val candArtist = normalize(candidate.artist)

        val candTitleParts = buildList {
            if (candTitleFull.isNotBlank()) add(candTitleFull)
            if (candidate.title.contains(" - ")) {
                candidate.title.split(" - ", limit = 2).forEach { part ->
                    val normPart = normalize(part)
                    if (normPart.isNotBlank()) add(normPart)
                }
            }
        }
        val titleSim = candTitleParts.maxOfOrNull { diceSimilarity(spTitle, it) } ?: 0.0
        val artistSim = spArtists.maxOfOrNull { spArt ->
            diceSimilarity(normalize(spArt), candArtist)
        } ?: 0.0
        val durScore = durationScore(track.durationMs, candidate.durationSeconds)
        val atvBonus = if (candidate.musicVideoType == MusicVideoType.ATV) ATV_BONUS else 0.0

        val base = (TITLE_WEIGHT * titleSim) + (ARTIST_WEIGHT * artistSim) + (DURATION_WEIGHT * durScore)
        return CandidateScore(
            score = (base + atvBonus).coerceIn(0.0, 1.0),
            titleSim = titleSim,
            artistSim = artistSim
        )
    }

    companion object {
        const val MIN_MATCH_SCORE = 0.35
        private const val TITLE_WEIGHT = 0.55
        private const val ARTIST_WEIGHT = 0.35
        private const val DURATION_WEIGHT = 0.10
        private const val ATV_BONUS = 0.08
        private const val MAX_CACHE_ENTRIES = 512
        private const val MAX_PLAYABILITY_PROBES = 8

        private val FEAT_REGEX = Regex("\\((?:feat|ft)\\..*?\\)", RegexOption.IGNORE_CASE)
        private val BRACKET_REGEX = Regex("\\[.*?]")
        private val EDITION_REGEX = Regex("\\(.*?(?:remaster|remix|deluxe|version).*?\\)", RegexOption.IGNORE_CASE)
        private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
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
            if (a.isEmpty() || b.isEmpty()) return 0.0
            if (a == b) return 1.0
            if (a.length == 1 || b.length == 1) {
                return if (a in b || b in a) 0.85 else 0.0
            }
            val bigramsA = a.windowed(2).toSet()
            val bigramsB = b.windowed(2).toSet()
            val shared = bigramsA.count { it in bigramsB }
            val dice = (2.0 * shared) / (bigramsA.size + bigramsB.size)
            return if (a.length >= 2 && b.length >= 2 && (a in b || b in a)) {
                maxOf(dice, 0.86)
            } else {
                dice
            }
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
