package com.zukatune.app.data.innertube

import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import com.zukatune.app.model.UnifiedSearchResult
import kotlin.math.log10

/**
 * Pure Kotlin search result optimizer & ranker for YouTube Music unified search.
 * Optimizes relevance, deduplication, official-track priority, and release recency
 * across Songs, Artists, Albums, and Singles/EPs.
 */
object SearchResultRanker {

    private val LEADING_PUNCT_REGEX = Regex("""^[^\p{L}\p{N}]+""")
    private val NON_ALNUM_SPACE_REGEX = Regex("""[^\p{L}\p{N}\s]+""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val YEAR_EXTRACT_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")

    private val ARTIST_SPLIT_REGEX = Regex(
        """\s*(?:,|;|\s+&\s+|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+[x×]\s+)\s*""",
        RegexOption.IGNORE_CASE
    )

    private val NON_MUSIC_DERIVATIVE_KEYWORDS = listOf(
        "karaoke",
        "tutorial",
        "chord",
        "lirik lagu",
        "lyrics",
        "parody",
        "parodi",
        "reaction",
        "reaksi"
    )

    private val MUSICAL_DERIVATIVE_KEYWORDS = listOf(
        "slowed",
        "reverb",
        "sped up",
        "speed up",
        "nightcore",
        "8d audio",
        "instrumental",
        "spanish cover",
        "acoustic cover",
        "piano cover",
        "guitar cover",
        "cover",
        "remix",
        "dj ",
        "koplo",
        "jedag jedug"
    )

    fun rank(
        result: UnifiedSearchResult,
        query: String
    ): UnifiedSearchResult {
        val normQuery = normalize(query)
        if (normQuery.isEmpty()) return result
        val queryTokens = tokenize(normQuery)

        val rankedArtists = rankArtists(result.artists, normQuery, queryTokens)
        val matchedTopArtistNorm = rankedArtists.firstOrNull()
            ?.takeIf { artist ->
                val normName = normalize(artist.name)
                normName.isNotEmpty() && (
                    normName == normQuery ||
                        normQuery.contains(normName) ||
                        normName.startsWith(normQuery) ||
                        queryTokens.any { it.length >= 3 && normName.contains(it) }
                    )
            }
            ?.let { normalize(it.name) }

        val rankedSongs = rankSongs(result.songs, normQuery, queryTokens, matchedTopArtistNorm)
        val rankedAlbums = rankReleases(result.albums, normQuery, queryTokens, matchedTopArtistNorm)
        val rankedSingles = rankReleases(result.singlesAndEps, normQuery, queryTokens, matchedTopArtistNorm)

        return UnifiedSearchResult(
            artists = rankedArtists,
            songs = rankedSongs,
            albums = rankedAlbums,
            singlesAndEps = rankedSingles
        )
    }

    private fun rankSongs(
        songs: List<Song>,
        normQuery: String,
        queryTokens: List<String>,
        matchedTopArtistNorm: String?
    ): List<Song> {
        if (songs.isEmpty()) return emptyList()

        // Step 1: Deduplicate identical (title, primaryArtist) keeping the best official version
        val deduped = ArrayList<Song>(songs.size)
        val indexByKey = HashMap<String, Int>(songs.size)
        val seenVideoIds = HashSet<String>(songs.size)

        for (song in songs) {
            if (song.videoId.isBlank() || song.title.isBlank()) continue
            if (!seenVideoIds.add(song.videoId)) continue
            val key = "${normalize(song.title)}|${normalize(song.resolvedArtists().firstOrNull()?.name ?: song.artist)}"
            val existingIdx = indexByKey[key]
            if (existingIdx != null) {
                if (isBetterSongCandidate(candidate = song, existing = deduped[existingIdx])) {
                    deduped[existingIdx] = song
                }
            } else {
                indexByKey[key] = deduped.size
                deduped.add(song)
            }
        }

        if (deduped.size <= 1) return deduped

        // Step 2: Score each song balancing YT Music rank, query match, and official audio quality
        return deduped.mapIndexed { idx, song ->
            val normTitle = normalize(song.title)
            val normArtist = normalize(song.artist)
            val combined = "$normTitle $normArtist"

            val titleMatchScore = when {
                normTitle == normQuery -> 36.0
                normTitle.startsWith(normQuery) -> 24.0
                normTitle.contains(normQuery) -> 18.0
                else -> 0.0
            }

            val artistMatchScore = when {
                normArtist == normQuery -> 24.0
                normArtist.startsWith(normQuery) -> 16.0
                normQuery.contains(normArtist) && normArtist.length >= 3 -> 16.0
                matchedTopArtistNorm != null && normArtist.contains(matchedTopArtistNorm) -> 10.0
                else -> 0.0
            }

            val tokenMatchScore = if (queryTokens.isNotEmpty()) {
                val matched = queryTokens.count { token ->
                    normTitle.contains(token) || normArtist.contains(token)
                }
                val ratio = matched.toDouble() / queryTokens.size.toDouble()
                val allMatchedBonus = if (matched == queryTokens.size) 18.0 else 0.0
                val bothTitleAndArtistBonus = if (
                    queryTokens.size >= 2 &&
                    queryTokens.any { normTitle.contains(it) } &&
                    queryTokens.any { normArtist.contains(it) }
                ) 14.0 else 0.0
                (ratio * 16.0) + allMatchedBonus + bothTitleAndArtistBonus
            } else {
                0.0
            }

            val qualityScore = when (song.musicVideoType) {
                MusicVideoType.ATV -> 12.0
                MusicVideoType.OFFICIAL_SOURCE_MUSIC -> 9.0
                MusicVideoType.UNKNOWN -> 2.0
                MusicVideoType.OMV -> -10.0
                MusicVideoType.UGC -> -22.0
            }

            val derivativePenalty = derivativePenaltyFor(combined, normQuery)
            val nativeRankScore = (24.0 - idx * 1.1).coerceAtLeast(0.0)

            song to (titleMatchScore + artistMatchScore + tokenMatchScore + qualityScore + derivativePenalty + nativeRankScore)
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun rankArtists(
        artists: List<ArtistSummary>,
        normQuery: String,
        queryTokens: List<String>
    ): List<ArtistSummary> {
        if (artists.isEmpty()) return emptyList()

        val deduped = ArrayList<ArtistSummary>(artists.size)
        val seenIds = HashSet<String>(artists.size)
        val seenNames = HashSet<String>(artists.size)
        for (artist in artists) {
            if (artist.name.isBlank()) continue
            val normName = normalize(artist.name)
            val idOk = artist.browseId.isNullOrBlank() || seenIds.add(artist.browseId!!)
            val nameOk = normName.isEmpty() || seenNames.add(normName)
            if (idOk && nameOk) {
                deduped.add(artist)
            }
        }
        if (deduped.size <= 1) return deduped

        return deduped.mapIndexed { idx, artist ->
            val normName = normalize(artist.name)
            val relevance = when {
                normName == normQuery -> 48.0
                normName.startsWith(normQuery) -> 34.0
                normQuery.contains(normName) && normName.length >= 3 -> 32.0
                normName.contains(normQuery) -> 24.0
                queryTokens.isNotEmpty() -> {
                    val matched = queryTokens.count { normName.contains(it) }
                    if (matched > 0) (matched.toDouble() / queryTokens.size.toDouble()) * 22.0 else -12.0
                }
                else -> 0.0
            }
            val popCount = InnerTubeParsers.parsePopularityCount(artist.subtitle)
            val popBonus = if (popCount > 0L) log10(popCount.toDouble().coerceAtLeast(10.0)) * 2.0 else 0.0
            val nativeRank = (16.0 - idx * 2.0).coerceAtLeast(0.0)
            artist to (relevance + popBonus + nativeRank)
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun rankReleases(
        releases: List<ArtistAlbum>,
        normQuery: String,
        queryTokens: List<String>,
        matchedTopArtistNorm: String?
    ): List<ArtistAlbum> {
        if (releases.isEmpty()) return emptyList()

        val deduped = ArrayList<ArtistAlbum>(releases.size)
        val seenBrowseIds = HashSet<String>(releases.size)
        val indexByKey = HashMap<String, Int>(releases.size)

        for (release in releases) {
            if (release.browseId.isBlank() || release.title.isBlank()) continue
            if (!seenBrowseIds.add(release.browseId)) continue
            val key = "${normalize(release.title)}|${normalize(release.artistName)}"
            val existingIdx = indexByKey[key]
            if (existingIdx != null) {
                if (isBetterReleaseCandidate(candidate = release, existing = deduped[existingIdx])) {
                    deduped[existingIdx] = release
                }
            } else {
                indexByKey[key] = deduped.size
                deduped.add(release)
            }
        }
        if (deduped.size <= 1) return deduped

        return deduped.mapIndexed { idx, release ->
            val normTitle = normalize(release.title)
            val normArtist = normalize(release.artistName)
            val combined = "$normTitle $normArtist"

            val titleScore = when {
                normTitle == normQuery -> 36.0
                normTitle.startsWith(normQuery) -> 24.0
                normTitle.contains(normQuery) -> 18.0
                else -> 0.0
            }

            val creditedArtists = release.artistName
                .split(ARTIST_SPLIT_REGEX)
                .map(::normalize)
                .filter { it.isNotEmpty() }

            val artistScore = when {
                normArtist == normQuery || creditedArtists.any { it == normQuery } -> 28.0
                normArtist.startsWith(normQuery) || creditedArtists.any { it.startsWith(normQuery) } -> 22.0
                normQuery.contains(normArtist) && normArtist.length >= 3 -> 22.0
                matchedTopArtistNorm != null && (normArtist.contains(matchedTopArtistNorm) || creditedArtists.any { it == matchedTopArtistNorm }) -> 22.0
                else -> 0.0
            }

            val tokenScore = if (queryTokens.isNotEmpty()) {
                val matched = queryTokens.count { normTitle.contains(it) || normArtist.contains(it) }
                val ratio = matched.toDouble() / queryTokens.size.toDouble()
                val allMatched = if (matched == queryTokens.size) 16.0 else 0.0
                (ratio * 16.0) + allMatched
            } else {
                0.0
            }

            // Recency tie-breaker so newer albums/singles (e.g. 2024-2026) surface naturally above older catalog
            val year = extractYear(release.yearOrType)
            val recencyBonus = if (year != null) {
                ((year - 2015).coerceIn(0, 12)) * 1.2
            } else {
                0.0
            }

            val derivativePenalty = derivativePenaltyFor(combined, normQuery) * 0.6
            val nativeRank = (18.0 - idx * 1.0).coerceAtLeast(0.0)
            val mismatchPenalty = if (titleScore == 0.0 && artistScore == 0.0 && tokenScore < 8.0) -18.0 else 0.0

            release to (titleScore + artistScore + tokenScore + recencyBonus + derivativePenalty + nativeRank + mismatchPenalty)
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun isBetterSongCandidate(candidate: Song, existing: Song): Boolean {
        val candRank = videoTypePriority(candidate.musicVideoType)
        val existRank = videoTypePriority(existing.musicVideoType)
        if (candRank != existRank) return candRank > existRank
        val candMeta = (if (candidate.album.isNotBlank()) 1 else 0) +
            (if (candidate.durationSeconds > 0) 1 else 0) +
            (if (candidate.thumbnailUrl.isNotBlank()) 1 else 0)
        val existMeta = (if (existing.album.isNotBlank()) 1 else 0) +
            (if (existing.durationSeconds > 0) 1 else 0) +
            (if (existing.thumbnailUrl.isNotBlank()) 1 else 0)
        return candMeta > existMeta
    }

    private fun isBetterReleaseCandidate(candidate: ArtistAlbum, existing: ArtistAlbum): Boolean {
        val candScore = (if (candidate.thumbnailUrl.isNotBlank()) 2 else 0) +
            (if (candidate.artistName.isNotBlank()) 2 else 0) +
            (if (extractYear(candidate.yearOrType) != null) 1 else 0) +
            (if (!candidate.playlistId.isNullOrBlank()) 1 else 0)
        val existScore = (if (existing.thumbnailUrl.isNotBlank()) 2 else 0) +
            (if (existing.artistName.isNotBlank()) 2 else 0) +
            (if (extractYear(existing.yearOrType) != null) 1 else 0) +
            (if (!existing.playlistId.isNullOrBlank()) 1 else 0)
        return candScore > existScore
    }

    private fun videoTypePriority(type: MusicVideoType): Int = when (type) {
        MusicVideoType.ATV -> 4
        MusicVideoType.OFFICIAL_SOURCE_MUSIC -> 3
        MusicVideoType.UNKNOWN -> 2
        MusicVideoType.OMV -> 1
        MusicVideoType.UGC -> 0
    }

    private fun derivativePenaltyFor(combinedNorm: String, normQuery: String): Double {
        val hasNonMusic = NON_MUSIC_DERIVATIVE_KEYWORDS.any { kw ->
            combinedNorm.contains(kw) && !normQuery.contains(kw.trim())
        }
        if (hasNonMusic) return -48.0
        val hasMusicalDerivative = MUSICAL_DERIVATIVE_KEYWORDS.any { kw ->
            combinedNorm.contains(kw) && !normQuery.contains(kw.trim())
        }
        return if (hasMusicalDerivative) -20.0 else 0.0
    }

    private fun extractYear(yearOrType: String): Int? =
        YEAR_EXTRACT_REGEX.find(yearOrType)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun normalize(raw: String): String =
        raw.lowercase()
            .replace(LEADING_PUNCT_REGEX, "")
            .replace(NON_ALNUM_SPACE_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    private fun tokenize(norm: String): List<String> =
        norm.split(' ').filter { it.length >= 2 }
}
