package com.zukatune.app.playback

import com.zukatune.app.data.innertube.InnerTubeClient
import com.zukatune.app.data.innertube.VideoContentClassifier
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.NextResult
import com.zukatune.app.model.Song
import kotlinx.coroutines.CancellationException
import java.text.Normalizer
import java.util.Locale

/**
 * Clean-room resolver that upgrades non-ATV tracks (e.g. MV/OMV/UGC) to their official studio
 * audio track (`MUSIC_VIDEO_TYPE_ATV`) via `/next` counterpart links or filtered song search.
 */
class OfficialAudioResolver(
    private val fetchNext: suspend (String) -> NextResult,
    private val searchSongs: suspend (String) -> List<Song>,
    private val cacheCapacity: Int = DEFAULT_CACHE_CAPACITY
) {
    constructor(
        innerTube: InnerTubeClient,
        cacheCapacity: Int = DEFAULT_CACHE_CAPACITY
    ) : this(
        fetchNext = { vid -> innerTube.getNextQueueAndLyricsId(videoId = vid, includeRadio = false) },
        searchSongs = { query -> innerTube.searchSongs(query) },
        cacheCapacity = cacheCapacity
    )

    private val cache = object : LinkedHashMap<String, Song?>(cacheCapacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Song?>?): Boolean =
            size > cacheCapacity
    }

    suspend fun resolveOfficialAudio(song: Song): Song {
        if (song.videoId.isBlank()) return song
        if (song.musicVideoType == MusicVideoType.ATV) return song

        val directCounterpart = song.counterpartVideoId?.takeIf { it.isNotBlank() && it != song.videoId }
        if (directCounterpart != null) {
            return song.copy(
                videoId = directCounterpart,
                musicVideoType = MusicVideoType.ATV,
                contentCategory = ContentCategory.OFFICIAL_TRACK,
                counterpartVideoId = null
            )
        }

        if (song.musicVideoType == MusicVideoType.ATV ||
            (song.musicVideoType == MusicVideoType.OFFICIAL_SOURCE_MUSIC && song.counterpartVideoId == null) ||
            (song.musicVideoType == MusicVideoType.UNKNOWN && song.contentCategory == ContentCategory.OFFICIAL_TRACK && song.counterpartVideoId == null)
        ) {
            return song
        }

        synchronized(cache) {
            if (cache.containsKey(song.videoId)) {
                return cache[song.videoId] ?: song
            }
        }

        val resolved = try {
            resolveUncached(song)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            return song
        }

        synchronized(cache) {
            cache[song.videoId] = resolved
        }
        return resolved ?: song
    }

    private suspend fun resolveUncached(song: Song): Song? {
        // Step 1: Inspect `/next` panel entry for an explicit ATV counterpart
        val nextResult = fetchNext(song.videoId)
        val panelMatch = nextResult.songs.firstOrNull { it.videoId == song.videoId }
            ?: nextResult.songs.firstOrNull()
        val cpId = panelMatch?.counterpartVideoId?.takeIf { it.isNotBlank() && it != song.videoId }
        if (cpId != null) {
            val cpInPanel = nextResult.songs.firstOrNull { it.videoId == cpId }
            return (cpInPanel ?: song).copy(
                videoId = cpId,
                musicVideoType = MusicVideoType.ATV,
                contentCategory = ContentCategory.OFFICIAL_TRACK,
                counterpartVideoId = null
            )
        }
        if (panelMatch != null && panelMatch.videoId == song.videoId && panelMatch.musicVideoType == MusicVideoType.ATV) {
            return panelMatch
        }

        // Step 2: Filtered song search fallback after stripping video markers
        val cleanedTitle = VideoContentClassifier.cleanVideoTitleForAudioSearch(song.title)
        if (cleanedTitle.isBlank()) return null
        val artistQuery = song.resolvedArtists().firstOrNull()?.name
            ?: song.artist.takeUnless { it.equals("Unknown Artist", ignoreCase = true) }.orEmpty()
        val searchQuery = if (artistQuery.isNotBlank()) "$cleanedTitle $artistQuery" else cleanedTitle

        val candidates = searchSongs(searchQuery)
        val bestCandidate = candidates
            .asSequence()
            .filter { cand ->
                cand.videoId.isNotBlank() &&
                    cand.videoId != song.videoId &&
                    cand.musicVideoType == MusicVideoType.ATV &&
                    !VideoContentClassifier.isGameOrAnimeClip(cand) &&
                    isMatchingTrack(song, cleanedTitle, cand)
            }
            .firstOrNull()

        return bestCandidate?.copy(
            contentCategory = ContentCategory.OFFICIAL_TRACK,
            isAutoRadio = song.isAutoRadio
        )
    }

    private fun isMatchingTrack(source: Song, cleanedSourceTitle: String, candidate: Song): Boolean {
        if (candidate.durationSeconds in 1 until MIN_AUDIO_DURATION_SEC) return false

        val srcTitleNorm = normalize(cleanedSourceTitle)
        val candTitleNorm = normalize(VideoContentClassifier.cleanVideoTitleForAudioSearch(candidate.title))
        if (srcTitleNorm.isBlank() || candTitleNorm.isBlank()) return false

        val sourceArtists = source.resolvedArtists().map { normalize(it.name) }.filter { it.isNotBlank() }.toSet()
        val candArtists = candidate.resolvedArtists().map { normalize(it.name) }.filter { it.isNotBlank() }.toSet()
        val artistOverlap = sourceArtists.isEmpty() ||
            candArtists.any { c -> sourceArtists.any { s -> c == s || c.contains(s) || s.contains(c) } }

        if (artistOverlap && (candTitleNorm == srcTitleNorm || candTitleNorm.contains(srcTitleNorm) || srcTitleNorm.contains(candTitleNorm))) {
            return true
        }

        // Handle "Artist - Song Title (MV)" pattern commonly used in video uploads
        val separatorMatch = ARTIST_TITLE_SPLIT.find(normalizeRawTitle(source.title)) ?: return false
        val titleArtistPart = normalize(separatorMatch.groupValues[1])
        val titleSongPart = normalize(VideoContentClassifier.cleanVideoTitleForAudioSearch(separatorMatch.groupValues[2]))
        val titledArtistMatches = candArtists.any { it == titleArtistPart || titleArtistPart.contains(it) || it.contains(titleArtistPart) }
        return (artistOverlap || titledArtistMatches) && titleSongPart == candTitleNorm
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private fun normalizeRawTitle(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKC)

    companion object {
        private const val DEFAULT_CACHE_CAPACITY = 128
        private const val MIN_AUDIO_DURATION_SEC = 90
        private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
        private val WHITESPACE_REGEX = Regex("""\s+""")
        private val ARTIST_TITLE_SPLIT = Regex("""^\s*(.+?)\s*[-—|:]\s*(.+)\s*$""")
    }
}
