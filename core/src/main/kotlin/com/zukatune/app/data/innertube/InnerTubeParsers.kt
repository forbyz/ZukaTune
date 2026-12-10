package com.zukatune.app.data.innertube

import com.zukatune.app.model.AccountInfo
import com.zukatune.app.model.AlbumTracksResult
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistPage
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.CommunityPlaylistItem
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.HomeFeedData
import com.zukatune.app.model.HomeShelf
import com.zukatune.app.model.HomeShelfItem
import com.zukatune.app.model.HomeShelfLayout
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.NextResult
import com.zukatune.app.model.PlaybackTrackingUrls
import com.zukatune.app.model.RelatedContext
import com.zukatune.app.model.RelatedPlaylistRef
import com.zukatune.app.model.ReleaseType
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.SearchQuerySuggestion
import com.zukatune.app.model.SearchSuggestionEntity
import com.zukatune.app.model.SearchSuggestionsResult
import com.zukatune.app.model.Song
import com.zukatune.app.model.UnifiedSearchResult
import kotlin.math.log10
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Defensive JSON parsers for YouTube Music WEB_REMIX responses.
 * Pure Kotlin (JVM-testable without Android dependencies).
 */
object InnerTubeParsers {

    private val DURATION_REGEX = Regex("^\\d{1,2}[:.]\\d{2}([:.]\\d{2})?$")
    private val YEAR_REGEX = Regex("^\\d{4}$")
    private val STATS_REGEX = Regex(
        "(?i).*(views|plays|likes|subscribers|listeners|pendengar|tayangan|kali diputar|ditonton|pemutaran|suka|audiens|pelanggan|lagu|songs).*"
    )
    private val POPULARITY_METRIC_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*(rb|jt|miliar|b|m|k)?\s*(?:(?:x|monthly|bulanan)\s+)?(pemutaran|audiens|ditonton|pelanggan|pendengar|tayangan|plays|views|listeners|subscribers|audience)""",
        RegexOption.IGNORE_CASE
    )
    private val INDONESIAN_METRIC_WORDS = setOf(
        "pemutaran", "audiens", "ditonton", "pelanggan", "pendengar", "tayangan"
    )
    private val LEADING_PUNCT_REGEX = Regex("""^[^\p{L}\p{N}]+""")
    private val NON_ALNUM_SPACE_REGEX = Regex("""[^\p{L}\p{N}\s]+""")
    private val CONNECTOR_TOKENS = setOf("&", ",", "x", "×", "feat.", "feat", "ft.", "ft", "featuring", "with", "and", "/", ";", "-")
    private val ARTIST_SPLIT_REGEX = Regex(
        """\s*(?:,|;|\s+&\s+|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+[x×]\s+)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val NON_ARTIST_SEGMENT_LABELS = setOf(
        "song", "video", "lagu", "ep", "single", "album", "podcast", "episode", "artist", "artis"
    )
    private val EP_TOKEN_REGEX = Regex("""\bep\b""", RegexOption.IGNORE_CASE)
    private val SINGLE_TOKEN_REGEX = Regex("""\b(?:single|singel|singles)\b""", RegexOption.IGNORE_CASE)
    private val ALBUM_TOKEN_REGEX = Regex("""\b(?:album|albums)\b""", RegexOption.IGNORE_CASE)
    private val RELEASE_TYPE_SEGMENT_TOKENS = setOf(
        "album", "albums", "ep", "mini album", "single", "singel", "singles"
    )
    private val NON_MUSIC_SKIP_PAGE_TYPES = setOf(
        "MUSIC_PAGE_TYPE_PLAYLIST",
        "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE",
        "MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE",
        "MUSIC_PAGE_TYPE_AUDIOBOOK",
        "MUSIC_PAGE_TYPE_USER_CHANNEL"
    )
    private val SKIP_SUBTITLE_LABELS = setOf("playlist", "podcast", "episode", "audiobook", "profil", "profile")

    data class ParsedRun(
        val text: String,
        val browseId: String? = null,
        val pageType: String? = null
    ) {
        val isArtistEndpoint: Boolean
            get() = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                (browseId?.startsWith("UC") == true)

        val isAlbumEndpoint: Boolean
            get() = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                (browseId?.startsWith("MPREb_") == true)
    }

    data class ExtractedSongMeta(
        val artistDisplay: String,
        val artists: List<ArtistRef>,
        val artistBrowseId: String?,
        val album: String,
        val durationSeconds: Int
    )

    fun parseSearchSongs(root: JsonObject): List<Song> {
        val result = mutableListOf<Song>()
        val seenIds = HashSet<String>()

        fun addIfNew(song: Song?) {
            if (song != null && song.videoId.isNotBlank() && seenIds.add(song.videoId)) {
                result.add(song)
            }
        }

        fun inspectResponsive(renderer: JsonObject?) {
            if (renderer == null) return
            addIfNew(parseResponsiveListItem(renderer))
        }

        fun inspectSection(secObj: JsonObject) {
            secObj.obj("musicShelfRenderer")?.arr("contents")?.forEach { itemEl ->
                inspectResponsive(itemEl.asObj()?.obj("musicResponsiveListItemRenderer"))
            }
            secObj.obj("musicCardShelfRenderer")?.let { card ->
                parseCardShelfSong(card)?.let(::addIfNew)
                card.arr("contents")?.forEach { nestedEl ->
                    inspectResponsive(nestedEl.asObj()?.obj("musicResponsiveListItemRenderer"))
                }
            }
            secObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                inspectResponsive(itemObj.obj("musicResponsiveListItemRenderer"))
                itemObj.obj("musicShelfRenderer")?.arr("contents")?.forEach { nested ->
                    inspectResponsive(nested.asObj()?.obj("musicResponsiveListItemRenderer"))
                }
                itemObj.obj("musicCardShelfRenderer")?.let { card ->
                    parseCardShelfSong(card)?.let(::addIfNew)
                    card.arr("contents")?.forEach { nested ->
                        inspectResponsive(nested.asObj()?.obj("musicResponsiveListItemRenderer"))
                    }
                }
            }
        }

        for (secEl in extractSearchSections(root)) {
            secEl.asObj()?.let(::inspectSection)
        }
        return result
    }

    fun parseSearchArtists(root: JsonObject): List<ArtistSummary> {
        val result = mutableListOf<ArtistSummary>()
        val seenKeys = HashSet<String>()

        fun inspectResponsive(renderer: JsonObject?) {
            if (renderer == null) return
            val nav = renderer.obj("navigationEndpoint")?.obj("browseEndpoint")
            val browseId = nav?.str("browseId")?.takeIf { it.isNotBlank() }
            val pageType = nav?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")

            if (pageType != null && pageType != "MUSIC_PAGE_TYPE_ARTIST") {
                return
            }

            val parsed = parseArtistListItem(renderer, browseId) ?: return
            if (isUserProfileSubtitle(parsed.subtitle)) {
                return
            }
            val dedupKey = parsed.browseId ?: parsed.name.lowercase()
            if (seenKeys.add(dedupKey)) {
                result.add(parsed.copy(subtitle = parsed.subtitle.replace('\u00A0', ' ').trim()))
            }
        }

        for (secEl in extractSearchSections(root)) {
            val secObj = secEl.asObj() ?: continue
            secObj.obj("musicShelfRenderer")?.arr("contents")?.forEach { itemEl ->
                inspectResponsive(itemEl.asObj()?.obj("musicResponsiveListItemRenderer"))
            }
            secObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                inspectResponsive(itemObj.obj("musicResponsiveListItemRenderer"))
                itemObj.obj("musicShelfRenderer")?.arr("contents")?.forEach { nested ->
                    inspectResponsive(nested.asObj()?.obj("musicResponsiveListItemRenderer"))
                }
            }
        }
        return result
    }

    fun parseSearchAlbums(root: JsonObject): List<ArtistAlbum> {
        val result = mutableListOf<ArtistAlbum>()
        val seenBrowseIds = HashSet<String>()

        fun inspectResponsive(renderer: JsonObject?, shelfTitle: String) {
            if (renderer == null) return
            val album = parseAlbumListItem(renderer, shelfTitle) ?: return
            if (seenBrowseIds.add(album.browseId)) {
                result.add(album)
            }
        }

        for (secEl in extractSearchSections(root)) {
            val secObj = secEl.asObj() ?: continue
            secObj.obj("musicShelfRenderer")?.let { shelf ->
                val shelfTitle = shelf.obj("title")?.runsText()?.trim().orEmpty()
                shelf.arr("contents")?.forEach { itemEl ->
                    inspectResponsive(itemEl.asObj()?.obj("musicResponsiveListItemRenderer"), shelfTitle)
                }
            }
            secObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                inspectResponsive(itemObj.obj("musicResponsiveListItemRenderer"), "")
                itemObj.obj("musicShelfRenderer")?.let { shelf ->
                    val shelfTitle = shelf.obj("title")?.runsText()?.trim().orEmpty()
                    shelf.arr("contents")?.forEach { nested ->
                        inspectResponsive(nested.asObj()?.obj("musicResponsiveListItemRenderer"), shelfTitle)
                    }
                }
            }
        }
        return result
    }

    fun parseUnifiedSearch(root: JsonObject): UnifiedSearchResult {
        val artists = mutableListOf<ArtistSummary>()
        val seenArtistKeys = HashSet<String>()
        val songs = mutableListOf<Song>()
        val seenSongIds = HashSet<String>()
        val albums = mutableListOf<ArtistAlbum>()
        val singlesAndEps = mutableListOf<ArtistAlbum>()
        val seenAlbumIds = HashSet<String>()

        fun addArtist(summary: ArtistSummary) {
            if (summary.name.isBlank()) return
            val key = summary.browseId?.takeIf { it.isNotBlank() } ?: summary.name.lowercase()
            if (seenArtistKeys.add(key)) {
                artists.add(summary)
            }
        }

        fun addAlbum(album: ArtistAlbum) {
            if (album.browseId.isBlank() || album.title.isBlank()) return
            if (seenAlbumIds.add(album.browseId)) {
                if (album.releaseType == ReleaseType.ALBUM) {
                    albums.add(album)
                } else {
                    singlesAndEps.add(album)
                }
            }
        }

        fun addSong(song: Song) {
            if (song.videoId.isBlank() || song.title.isBlank()) return
            if (seenSongIds.add(song.videoId)) {
                songs.add(song)
            }
        }

        fun classifyAndAddResponsiveItem(
            renderer: JsonObject,
            shelfTitle: String,
            fallbackArtistName: String? = null,
            fallbackArtistBrowseId: String? = null
        ) {
            val topBrowseEp = renderer.obj("navigationEndpoint")?.obj("browseEndpoint")
            val flexColumns = renderer.arr("flexColumns")
            val titleBrowseEp = flexColumns?.getOrNull(0)
                ?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")
                ?.arr("runs")
                ?.firstOrNull()
                ?.asObj()
                ?.obj("navigationEndpoint")
                ?.obj("browseEndpoint")
            val browseEp = topBrowseEp ?: titleBrowseEp
            val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
            val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")

            if (pageType in NON_MUSIC_SKIP_PAGE_TYPES ||
                browseId?.startsWith("VL") == true ||
                (browseId?.startsWith("PL") == true && pageType != "MUSIC_PAGE_TYPE_ALBUM")
            ) {
                return
            }

            val isArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                (browseId?.startsWith("UC") == true && pageType != "MUSIC_PAGE_TYPE_USER_CHANNEL")

            if (isArtist) {
                parseArtistListItem(renderer, browseId)?.let { parsed ->
                    if (!isUserProfileSubtitle(parsed.subtitle)) {
                        addArtist(parsed.copy(subtitle = parsed.subtitle.replace('\u00A0', ' ').trim()))
                    }
                }
                return
            }

            val isAlbum = browseId != null && (
                pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                    browseId.startsWith("MPREb_") ||
                    browseId.startsWith("OLAK")
                )

            if (isAlbum) {
                parseAlbumListItem(renderer, shelfTitle)?.let { parsed ->
                    val enriched = if (parsed.artistName.isBlank() && !fallbackArtistName.isNullOrBlank()) {
                        parsed.copy(artistName = fallbackArtistName)
                    } else {
                        parsed
                    }
                    addAlbum(enriched)
                }
                return
            }

            val subtitleText = flexColumns?.getOrNull(1)
                ?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")
                ?.runsText()
                ?.trim()
                .orEmpty()
            if (hasSkippedSubtitleLabel(subtitleText)) {
                return
            }

            parseResponsiveListItem(renderer)?.let { parsed ->
                val enriched = if (!fallbackArtistName.isNullOrBlank()) {
                    enrichArtistFallback(parsed, fallbackArtistName, fallbackArtistBrowseId)
                } else {
                    parsed
                }
                addSong(enriched)
            }
        }

        fun parseCardShelf(card: JsonObject) {
            val titleObj = card.obj("title")
            val title = titleObj?.runsText()?.trim().orEmpty()
            val subtitleObj = card.obj("subtitle")
            val subtitleRuns = subtitleObj?.extractRuns().orEmpty()
            val subtitleText = subtitleObj?.runsText()?.trim().orEmpty()
            val thumb = card.obj("thumbnail")
                ?.obj("musicThumbnailRenderer")
                ?.obj("thumbnail")
                ?.extractBestThumbUrl()
                .orEmpty()

            val titleNav = titleObj?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
            val onTapNav = card.obj("onTap")
            val browseEp = titleNav?.obj("browseEndpoint") ?: onTapNav?.obj("browseEndpoint")
            val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
            val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")

            val isCardArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                (browseId?.startsWith("UC") == true && pageType != "MUSIC_PAGE_TYPE_USER_CHANNEL")
            val isCardAlbum = browseId != null && (
                pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                    browseId.startsWith("MPREb_") ||
                    (browseId.startsWith("OLAK") && pageType != "MUSIC_PAGE_TYPE_PLAYLIST")
                )

            if (title.isNotEmpty()) {
                when {
                    isCardArtist -> {
                        if (!isUserProfileSubtitle(subtitleText)) {
                            addArtist(
                                ArtistSummary(
                                    name = title,
                                    browseId = browseId,
                                    subtitle = subtitleText.replace('\u00A0', ' ').trim(),
                                    thumbnailUrl = thumb
                                )
                            )
                        }
                    }
                    isCardAlbum -> {
                        val (artistName, yearOrType, releaseType) = extractAlbumSubtitleMeta(
                            runs = subtitleRuns,
                            subtitleText = subtitleText
                        )
                        addAlbum(
                            ArtistAlbum(
                                browseId = browseId!!,
                                title = title,
                                yearOrType = yearOrType,
                                thumbnailUrl = thumb,
                                artistName = artistName,
                                releaseType = releaseType,
                                playlistId = extractAlbumPlaylistId(card)
                            )
                        )
                    }
                    else -> {
                        parseCardShelfSong(card)?.let(::addSong)
                    }
                }
            }

            for (nestedEl in card.arr("contents").orEmpty()) {
                val nestedResp = nestedEl.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                classifyAndAddResponsiveItem(
                    renderer = nestedResp,
                    shelfTitle = "",
                    fallbackArtistName = if (isCardArtist) title else null,
                    fallbackArtistBrowseId = if (isCardArtist) browseId else null
                )
            }
        }

        fun parseMusicShelf(shelf: JsonObject) {
            val shelfTitle = shelf.obj("title")?.runsText()?.trim().orEmpty()
            val shelfLower = shelfTitle.lowercase()
            if ("playlist" in shelfLower ||
                "podcast" in shelfLower ||
                "episode" in shelfLower ||
                "audiobook" in shelfLower ||
                "profil" in shelfLower ||
                "profile" in shelfLower
            ) {
                return
            }

            for (itemEl in shelf.arr("contents").orEmpty()) {
                val renderer = itemEl.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                classifyAndAddResponsiveItem(renderer, shelfTitle = shelfTitle)
            }
        }

        for (secEl in extractSearchSections(root)) {
            val secObj = secEl.asObj() ?: continue

            secObj.obj("musicCardShelfRenderer")?.let(::parseCardShelf)
            secObj.obj("musicShelfRenderer")?.let(::parseMusicShelf)
            secObj.obj("itemSectionRenderer")?.arr("contents")?.forEach { itemEl ->
                val itemObj = itemEl.asObj() ?: return@forEach
                itemObj.obj("musicResponsiveListItemRenderer")?.let { resp ->
                    classifyAndAddResponsiveItem(resp, shelfTitle = "")
                }
                itemObj.obj("musicCardShelfRenderer")?.let(::parseCardShelf)
                itemObj.obj("musicShelfRenderer")?.let(::parseMusicShelf)
            }
        }

        return UnifiedSearchResult(
            artists = artists,
            songs = songs,
            albums = albums,
            singlesAndEps = singlesAndEps
        )
    }

    fun parseSearchSuggestions(
        root: JsonObject,
        typedInput: String = ""
    ): SearchSuggestionsResult {
        val queries = mutableListOf<SearchQuerySuggestion>()
        val seenQueries = HashSet<String>()
        val rawEntities = mutableListOf<SearchSuggestionEntity>()
        val seenArtistKeys = HashSet<String>()
        val seenAlbumIds = HashSet<String>()
        val seenSongIds = HashSet<String>()
        val songIndexByDedupKey = HashMap<String, Int>()

        fun addQuery(rawText: String?, isHistory: Boolean) {
            val clean = rawText?.replace('\u00A0', ' ')?.trim().orEmpty()
            if (clean.isEmpty()) return
            val key = clean.lowercase()
            if (seenQueries.add(key)) {
                queries.add(SearchQuerySuggestion(query = clean, isHistory = isHistory))
            } else if (isHistory) {
                val existingIdx = queries.indexOfFirst { it.query.equals(clean, ignoreCase = true) }
                if (existingIdx >= 0 && !queries[existingIdx].isHistory) {
                    queries[existingIdx] = queries[existingIdx].copy(isHistory = true)
                }
            }
        }

        fun addSongEntity(song: Song, popularityText: String, popularityCount: Long) {
            if (song.videoId.isBlank() || song.title.isBlank()) return
            if (!seenSongIds.add(song.videoId)) return
            val normTitle = normalizeSuggestionText(song.title)
            val normArtist = normalizeSuggestionText(song.resolvedArtists().firstOrNull()?.name ?: song.artist)
            val dedupKey = "$normTitle|$normArtist"
            val candidate = SearchSuggestionEntity.Track(
                song = song,
                popularityText = popularityText,
                popularityCount = popularityCount
            )
            val existingIdx = songIndexByDedupKey[dedupKey]
            if (existingIdx != null) {
                val existing = rawEntities[existingIdx] as? SearchSuggestionEntity.Track
                val candidatePreferred = existing != null && (
                    (song.musicVideoType == MusicVideoType.ATV && existing.song.musicVideoType != MusicVideoType.ATV) ||
                        (popularityCount > existing.popularityCount &&
                            (song.musicVideoType == MusicVideoType.ATV || existing.song.musicVideoType != MusicVideoType.ATV))
                    )
                if (candidatePreferred) {
                    rawEntities[existingIdx] = candidate
                }
                return
            }
            songIndexByDedupKey[dedupKey] = rawEntities.size
            rawEntities.add(candidate)
        }

        fun inspectResponsiveEntity(renderer: JsonObject) {
            val topBrowseEp = renderer.obj("navigationEndpoint")?.obj("browseEndpoint")
            val flexColumns = renderer.arr("flexColumns")
            val titleBrowseEp = flexColumns?.getOrNull(0)
                ?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")
                ?.arr("runs")
                ?.firstOrNull()
                ?.asObj()
                ?.obj("navigationEndpoint")
                ?.obj("browseEndpoint")
            val browseEp = topBrowseEp ?: titleBrowseEp
            val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
            val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")

            if (pageType in NON_MUSIC_SKIP_PAGE_TYPES ||
                browseId?.startsWith("VL") == true ||
                (browseId?.startsWith("PL") == true && pageType != "MUSIC_PAGE_TYPE_ALBUM")
            ) {
                return
            }

            val subtitleText = flexColumns?.getOrNull(1)
                ?.asObj()
                ?.obj("musicResponsiveListItemFlexColumnRenderer")
                ?.obj("text")
                ?.runsText()
                ?.replace('\u00A0', ' ')
                ?.trim()
                .orEmpty()
            val popularityCount = parsePopularityCount(subtitleText)
            val popularityDisplay = extractPopularityDisplayText(subtitleText)

            val isArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                (browseId?.startsWith("UC") == true && pageType != "MUSIC_PAGE_TYPE_USER_CHANNEL")
            if (isArtist) {
                parseArtistListItem(renderer, browseId)?.let { artist ->
                    val cleanArtist = artist.copy(
                        subtitle = artist.subtitle.replace('\u00A0', ' ').trim()
                    )
                    if (!isUserProfileSubtitle(cleanArtist.subtitle)) {
                        val key = cleanArtist.browseId ?: cleanArtist.name.lowercase()
                        if (seenArtistKeys.add(key)) {
                            rawEntities.add(
                                SearchSuggestionEntity.Artist(
                                    artist = cleanArtist,
                                    popularityCount = popularityCount
                                )
                            )
                        }
                    }
                }
                return
            }

            val isAlbum = browseId != null && (
                pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                    browseId.startsWith("MPREb_") ||
                    browseId.startsWith("OLAK")
                )
            if (isAlbum) {
                parseAlbumListItem(renderer, "")?.let { album ->
                    if (seenAlbumIds.add(album.browseId)) {
                        rawEntities.add(
                            SearchSuggestionEntity.Album(
                                album = album,
                                popularityCount = popularityCount
                            )
                        )
                    }
                }
                return
            }

            if (hasSkippedSubtitleLabel(subtitleText)) return

            parseResponsiveListItem(renderer)?.let { song ->
                addSongEntity(song, popularityDisplay, popularityCount)
            }
        }

        val sections = root.arr("contents") ?: emptyList()
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val items = secObj.obj("searchSuggestionsSectionRenderer")?.arr("contents") ?: continue
            for (itemEl in items) {
                val itemObj = itemEl.asObj() ?: continue
                itemObj.obj("searchSuggestionRenderer")?.let { sr ->
                    val navQuery = sr.obj("navigationEndpoint")?.obj("searchEndpoint")?.str("query")
                    val text = navQuery?.takeIf { it.isNotBlank() } ?: sr.obj("suggestion")?.runsText()
                    addQuery(text, isHistory = false)
                }
                itemObj.obj("historySuggestionRenderer")?.let { hr ->
                    val navQuery = hr.obj("navigationEndpoint")?.obj("searchEndpoint")?.str("query")
                    val text = navQuery?.takeIf { it.isNotBlank() } ?: hr.obj("suggestion")?.runsText()
                    addQuery(text, isHistory = true)
                }
                itemObj.obj("musicResponsiveListItemRenderer")?.let(::inspectResponsiveEntity)
            }
        }

        val rankedEntities = rankSuggestionEntities(rawEntities, typedInput)
        return SearchSuggestionsResult(
            query = typedInput.trim(),
            queries = queries.take(8),
            entities = rankedEntities
        )
    }

    fun parsePopularityCount(rawText: String): Long {
        if (rawText.isBlank()) return 0L
        val normalized = rawText.replace('\u00A0', ' ')
        val match = POPULARITY_METRIC_REGEX.find(normalized) ?: return 0L
        val numRaw = match.groupValues[1]
        val unit = match.groupValues[2].lowercase()
        val metricWord = match.groupValues[3].lowercase()
        val isIndonesian = metricWord in INDONESIAN_METRIC_WORDS

        val baseValue = if (unit.isEmpty()) {
            numRaw.replace(".", "").replace(",", "").toDoubleOrNull() ?: return 0L
        } else {
            numRaw.replace(",", ".").toDoubleOrNull() ?: return 0L
        }
        val multiplier = when (unit) {
            "rb", "k" -> 1_000.0
            "jt" -> 1_000_000.0
            "miliar", "b" -> 1_000_000_000.0
            "m" -> if (isIndonesian) 1_000_000_000.0 else 1_000_000.0
            else -> 1.0
        }
        return (baseValue * multiplier).toLong().coerceAtLeast(0L)
    }

    private fun isUserProfileSubtitle(subtitleText: String): Boolean {
        if (subtitleText.isBlank()) return false
        val firstSegment = subtitleText.replace('\u00A0', ' ')
            .split('•', '·')
            .firstOrNull()
            ?.trim()
            ?.lowercase()
            .orEmpty()
        return firstSegment == "profil" || firstSegment == "profile" || firstSegment.startsWith("@")
    }

    private fun extractPopularityDisplayText(subtitleText: String): String {
        if (subtitleText.isBlank()) return ""
        val parts = subtitleText.replace('\u00A0', ' ').split('•', '·')
        return parts.firstOrNull { part ->
            val trimmed = part.trim()
            trimmed.isNotEmpty() && POPULARITY_METRIC_REGEX.containsMatchIn(trimmed)
        }?.trim().orEmpty()
    }

    private fun normalizeSuggestionText(raw: String): String =
        raw.lowercase()
            .replace(LEADING_PUNCT_REGEX, "")
            .replace(NON_ALNUM_SPACE_REGEX, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun rankSuggestionEntities(
        entities: List<SearchSuggestionEntity>,
        typedInput: String
    ): List<SearchSuggestionEntity> {
        if (entities.size <= 1) return entities
        val needle = normalizeSuggestionText(typedInput)
        if (needle.isEmpty()) return entities

        return entities.mapIndexed { idx, entity ->
            val primaryText = when (entity) {
                is SearchSuggestionEntity.Artist -> entity.artist.name
                is SearchSuggestionEntity.Track -> entity.song.title
                is SearchSuggestionEntity.Album -> entity.album.title
            }
            val secondaryText = when (entity) {
                is SearchSuggestionEntity.Artist -> ""
                is SearchSuggestionEntity.Track -> entity.song.artist
                is SearchSuggestionEntity.Album -> entity.album.artistName
            }
            val normPrimary = normalizeSuggestionText(primaryText)
            val normSecondary = normalizeSuggestionText(secondaryText)

            val primaryWords = normPrimary.split(' ').filter { it.isNotEmpty() }
            val secondaryWords = normSecondary.split(' ').filter { it.isNotEmpty() }

            val relevanceScore = when {
                normPrimary == needle -> 40.0
                normPrimary.startsWith(needle) -> 28.0
                normSecondary.startsWith(needle) -> 22.0
                primaryWords.any { it.startsWith(needle) } -> 18.0
                secondaryWords.any { it.startsWith(needle) } -> 14.0
                normPrimary.contains(needle) || normSecondary.contains(needle) -> 10.0
                else -> -25.0
            }

            val popularityScore = if (entity.popularityCount > 0L) {
                log10(entity.popularityCount.toDouble().coerceAtLeast(10.0)) * 4.0
            } else {
                0.0
            }

            val nativeRankScore = (16.0 - idx * 2.5).coerceAtLeast(0.0)

            val qualityScore = when (entity) {
                is SearchSuggestionEntity.Artist -> 4.0
                is SearchSuggestionEntity.Album -> 3.0
                is SearchSuggestionEntity.Track -> when (entity.song.musicVideoType) {
                    MusicVideoType.ATV, MusicVideoType.OFFICIAL_SOURCE_MUSIC -> 4.0
                    MusicVideoType.UNKNOWN -> 1.0
                    MusicVideoType.OMV, MusicVideoType.UGC -> -12.0
                }
            }

            val totalScore = relevanceScore + popularityScore + nativeRankScore + qualityScore
            entity to totalScore
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun parseCardShelfSong(card: JsonObject): Song? {
        val titleObj = card.obj("title")
        val title = titleObj?.runsText()?.trim().orEmpty()
        if (title.isEmpty()) return null

        val subtitleObj = card.obj("subtitle")
        val subtitleRuns = subtitleObj?.extractRuns().orEmpty()
        val subtitleText = subtitleObj?.runsText()?.trim().orEmpty()
        if (hasSkippedSubtitleLabel(subtitleText)) return null

        val titleNav = titleObj?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
        val onTapNav = card.obj("onTap")
        val browseEp = titleNav?.obj("browseEndpoint") ?: onTapNav?.obj("browseEndpoint")
        val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
        val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")

        if (pageType in NON_MUSIC_SKIP_PAGE_TYPES || browseId?.startsWith("VL") == true) return null
        if (pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" || browseId?.startsWith("UC") == true) {
            return null
        }
        if (browseId != null && (pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb_") || browseId.startsWith("OLAK"))) {
            return null
        }

        val overlayWatchEp = card.obj("thumbnailOverlay")
            ?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")
            ?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")
            ?.obj("watchEndpoint")
        val buttonWatchEp = card.arr("buttons")?.firstNotNullOfOrNull { btnEl ->
            val btn = btnEl.asObj()?.obj("buttonRenderer")
            btn?.obj("command")?.obj("watchEndpoint")
                ?: btn?.obj("navigationEndpoint")?.obj("watchEndpoint")
        }
        val watchEndpoints = listOfNotNull(
            titleNav?.obj("watchEndpoint"),
            onTapNav?.obj("watchEndpoint"),
            overlayWatchEp,
            buttonWatchEp
        )
        val watchVideoId = watchEndpoints.firstNotNullOfOrNull { ep ->
            ep.str("videoId")?.takeIf { it.isNotBlank() }
        } ?: return null

        val mvType = watchEndpoints
            .map(::extractMusicVideoType)
            .firstOrNull { it != MusicVideoType.UNKNOWN }
            ?: MusicVideoType.UNKNOWN

        val thumb = card.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        val meta = extractMetadataFromRuns(
            runs = subtitleRuns,
            menuArtistBrowseId = extractMenuArtistBrowseId(card)
        )
        val baseSong = Song(
            videoId = watchVideoId,
            title = title,
            artist = meta.artistDisplay,
            album = meta.album,
            durationSeconds = meta.durationSeconds,
            thumbnailUrl = thumb,
            artistBrowseId = meta.artistBrowseId,
            artists = meta.artists,
            musicVideoType = mvType
        )
        return baseSong.copy(contentCategory = VideoContentClassifier.classify(baseSong))
    }

    private fun parseArtistListItem(renderer: JsonObject, browseId: String?): ArtistSummary? {
        val flexColumns = renderer.arr("flexColumns") ?: return null
        val name = flexColumns.getOrNull(0)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.runsText()
            ?.trim()
            .orEmpty()
        if (name.isEmpty()) return null

        val subtitle = flexColumns.getOrNull(1)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.runsText()
            ?.trim()
            .orEmpty()

        val thumb = renderer.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        return ArtistSummary(
            name = name,
            browseId = browseId,
            subtitle = subtitle,
            thumbnailUrl = thumb
        )
    }

    private fun parseAlbumListItem(renderer: JsonObject, shelfTitle: String = ""): ArtistAlbum? {
        val flexColumns = renderer.arr("flexColumns") ?: return null
        val topBrowseEp = renderer.obj("navigationEndpoint")?.obj("browseEndpoint")
        val titleBrowseEp = flexColumns.getOrNull(0)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.arr("runs")
            ?.firstOrNull()
            ?.asObj()
            ?.obj("navigationEndpoint")
            ?.obj("browseEndpoint")
        val browseEp = topBrowseEp ?: titleBrowseEp
        val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() } ?: return null
        val pageType = browseEp.obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")

        if (pageType in NON_MUSIC_SKIP_PAGE_TYPES) return null
        val looksLikeAlbum = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
            browseId.startsWith("MPREb_") ||
            browseId.startsWith("OLAK")
        if (!looksLikeAlbum) return null

        val title = flexColumns.getOrNull(0)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.runsText()
            ?.trim()
            .orEmpty()
        if (title.isEmpty()) return null

        val subtitleTextObj = flexColumns.getOrNull(1)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
        val subtitleRuns = subtitleTextObj?.extractRuns().orEmpty()
        val subtitleText = subtitleTextObj?.runsText()?.trim().orEmpty()

        val thumb = renderer.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        val (artistName, yearOrType, releaseType) = extractAlbumSubtitleMeta(
            runs = subtitleRuns,
            subtitleText = subtitleText,
            shelfTitle = shelfTitle
        )

        return ArtistAlbum(
            browseId = browseId,
            title = title,
            yearOrType = yearOrType,
            thumbnailUrl = thumb,
            artistName = artistName,
            releaseType = releaseType,
            playlistId = extractAlbumPlaylistId(renderer)
        )
    }

    fun detectReleaseType(
        runs: List<ParsedRun>,
        subtitleText: String,
        shelfTitle: String = ""
    ): ReleaseType {
        val nonArtistSegments = if (runs.isNotEmpty()) {
            splitRunsByBullet(runs)
                .filter { seg -> seg.none { it.isArtistEndpoint } }
                .map { seg -> seg.joinToString("") { it.text }.trim() }
                .filter { it.isNotEmpty() }
        } else {
            subtitleText.split("•", "·")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

        // First pass: exact segment token match (prevents artist names like "The Singles" after "Album • " from overriding)
        for (seg in nonArtistSegments) {
            when (seg.lowercase()) {
                "ep", "mini album" -> return ReleaseType.EP
                "single", "singel" -> return ReleaseType.SINGLE
                "album" -> return ReleaseType.ALBUM
            }
        }

        // Second pass: regex token match across non-artist segments
        val joined = nonArtistSegments.joinToString(" • ")
        if (joined.isNotBlank()) {
            when {
                EP_TOKEN_REGEX.containsMatchIn(joined) -> return ReleaseType.EP
                SINGLE_TOKEN_REGEX.containsMatchIn(joined) -> return ReleaseType.SINGLE
                ALBUM_TOKEN_REGEX.containsMatchIn(joined) -> return ReleaseType.ALBUM
            }
        }

        // Fallback to shelf header title
        if (shelfTitle.isNotBlank()) {
            when {
                SINGLE_TOKEN_REGEX.containsMatchIn(shelfTitle) -> return ReleaseType.SINGLE
                EP_TOKEN_REGEX.containsMatchIn(shelfTitle) -> return ReleaseType.EP
                ALBUM_TOKEN_REGEX.containsMatchIn(shelfTitle) -> return ReleaseType.ALBUM
            }
        }

        return ReleaseType.ALBUM
    }

    private fun extractAlbumSubtitleMeta(
        runs: List<ParsedRun>,
        subtitleText: String,
        shelfTitle: String = ""
    ): Triple<String, String, ReleaseType> {
        val segments = splitRunsByBullet(runs).ifEmpty {
            subtitleText.split("•", "·")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { listOf(ParsedRun(text = it)) }
        }
        val releaseType = detectReleaseType(runs, subtitleText, shelfTitle)

        var year = ""
        val artistNames = mutableListOf<String>()
        for (seg in segments) {
            val segText = seg.joinToString("") { it.text }.trim()
            if (segText.isEmpty()) continue
            val segLower = segText.lowercase()
            val hasArtistEndpoint = seg.any { it.isArtistEndpoint }

            when {
                hasArtistEndpoint -> artistNames.add(segText)
                YEAR_REGEX.matches(segText) -> if (year.isEmpty()) year = segText
                segLower in RELEASE_TYPE_SEGMENT_TOKENS -> Unit
                DURATION_REGEX.matches(segText) || STATS_REGEX.matches(segText) -> Unit
                else -> artistNames.add(segText)
            }
        }

        val artistName = artistNames.joinToString(", ").trim()
        val yearOrType = year.ifBlank { subtitleText.trim() }
        return Triple(artistName, yearOrType, releaseType)
    }

    private fun splitRunsByBullet(runs: List<ParsedRun>): List<List<ParsedRun>> {
        if (runs.isEmpty()) return emptyList()
        val segments = mutableListOf<List<ParsedRun>>()
        val current = mutableListOf<ParsedRun>()

        for (run in runs) {
            val trimmed = run.text.trim()
            if (trimmed == "•" || trimmed == "·") {
                if (current.isNotEmpty()) {
                    segments.add(current.toList())
                    current.clear()
                }
            } else if (run.browseId == null && ('•' in run.text || '·' in run.text)) {
                val parts = run.text.split('•', '·')
                parts.forEachIndexed { idx, part ->
                    if (part.isNotBlank()) {
                        current.add(run.copy(text = part.trim()))
                    }
                    if (idx < parts.lastIndex && current.isNotEmpty()) {
                        segments.add(current.toList())
                        current.clear()
                    }
                }
            } else {
                current.add(run)
            }
        }
        if (current.isNotEmpty()) {
            segments.add(current.toList())
        }
        return segments
    }

    private fun hasSkippedSubtitleLabel(subtitleText: String): Boolean {
        if (subtitleText.isBlank()) return false
        return subtitleText.split("•", "·")
            .any { it.trim().lowercase() in SKIP_SUBTITLE_LABELS }
    }

    private fun extractSearchSections(root: JsonObject): List<JsonElement> {
        val contents = root.obj("contents") ?: return emptyList()
        val sections = mutableListOf<JsonElement>()

        contents.obj("tabbedSearchResultsRenderer")
            ?.arr("tabs")
            ?.forEach { tabEl ->
                tabEl.asObj()
                    ?.obj("tabRenderer")
                    ?.obj("content")
                    ?.obj("sectionListRenderer")
                    ?.arr("contents")
                    ?.let { sections.addAll(it) }
            }

        if (sections.isEmpty()) {
            contents.obj("sectionListRenderer")
                ?.arr("contents")
                ?.let { sections.addAll(it) }
        }

        return sections
    }

    fun parseArtistPage(
        root: JsonObject,
        fallbackBrowseId: String? = null,
        fallbackName: String = ""
    ): ArtistPage {
        val headerObj = root.obj("header")
        val immersive = headerObj?.obj("musicImmersiveHeaderRenderer")
        val visual = headerObj?.obj("musicVisualHeaderRenderer")
        val standard = headerObj?.obj("musicHeaderRenderer")

        val name = immersive?.obj("title")?.runsText()?.trim()
            ?: visual?.obj("title")?.runsText()?.trim()
            ?: standard?.obj("title")?.runsText()?.trim()
            ?: fallbackName.ifBlank { "Artis" }

        var description = immersive?.obj("description")?.runsText()?.trim()?.takeIf { it.isNotBlank() }
            ?: visual?.obj("description")?.runsText()?.trim()
            ?: ""
        var views = ""

        val monthlyAudience = immersive?.obj("monthlyListenerCount")?.runsText()?.trim()
            ?: visual?.obj("monthlyListenerCount")?.runsText()?.trim()
            ?: ""

        val subButton = immersive?.obj("subscriptionButton")?.obj("subscribeButtonRenderer")
            ?: visual?.obj("subscriptionButton")?.obj("subscribeButtonRenderer")
        val subscribers = subButton?.obj("subscriberCountText")?.runsText()?.trim()
            ?: subButton?.obj("shortSubscriberCountText")?.runsText()?.trim()
            ?: subButton?.obj("longSubscriberCountText")?.runsText()?.trim()
            ?: ""

        val thumbnailUrl = immersive?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.extractBestThumbUrl()
            ?: visual?.obj("foregroundThumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.extractBestThumbUrl()
            ?: visual?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.extractBestThumbUrl()
            ?: standard?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.obj("thumbnail")?.extractBestThumbUrl()
            ?: ""

        val topSongs = mutableListOf<Song>()
        val seenSongIds = HashSet<String>()
        val musicVideos = mutableListOf<Song>()
        val seenMvIds = HashSet<String>()
        val livePerformances = mutableListOf<Song>()
        val seenLiveIds = HashSet<String>()
        var allSongsBrowseId: String? = null
        var allSongsParams: String? = null
        val albums = mutableListOf<ArtistAlbum>()
        val singles = mutableListOf<ArtistAlbum>()
        val seenAlbumIds = HashSet<String>()
        val relatedArtists = mutableListOf<ArtistSummary>()
        val seenArtistKeys = HashSet<String>()

        fun addCategorizedArtistSong(
            rawSong: Song,
            shelfTitle: String,
            forceVideo: Boolean = false,
            forceLive: Boolean = false
        ) {
            val enriched = enrichArtistFallback(rawSong, name, fallbackBrowseId)
            val classified = VideoContentClassifier.classify(enriched, shelfTitle)
            if (classified == ContentCategory.GAME_ANIME_CLIP) return

            val effectiveCategory = when {
                classified == ContentCategory.LIVE_PERFORMANCE -> ContentCategory.LIVE_PERFORMANCE
                classified == ContentCategory.MUSIC_VIDEO -> ContentCategory.MUSIC_VIDEO
                forceLive -> ContentCategory.LIVE_PERFORMANCE
                forceVideo -> ContentCategory.MUSIC_VIDEO
                else -> ContentCategory.OFFICIAL_TRACK
            }
            val finalSong = enriched.copy(contentCategory = effectiveCategory)
            when (effectiveCategory) {
                ContentCategory.LIVE_PERFORMANCE -> {
                    if (seenLiveIds.add(finalSong.videoId)) livePerformances.add(finalSong)
                }
                ContentCategory.MUSIC_VIDEO -> {
                    if (seenMvIds.add(finalSong.videoId)) musicVideos.add(finalSong)
                }
                ContentCategory.OFFICIAL_TRACK -> {
                    if (seenSongIds.add(finalSong.videoId)) topSongs.add(finalSong)
                }
                ContentCategory.GAME_ANIME_CLIP -> Unit
            }
        }

        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue

            val descShelf = secObj.obj("musicDescriptionShelfRenderer")
            if (descShelf != null) {
                if (description.isBlank()) {
                    description = descShelf.obj("description")?.runsText()?.trim().orEmpty()
                }
                if (views.isBlank()) {
                    views = descShelf.obj("subheader")?.runsText()?.trim().orEmpty()
                }
            }

            val shelf = secObj.obj("musicShelfRenderer")
            if (shelf != null) {
                val shelfTitle = shelf.obj("title")?.runsText()?.trim().orEmpty()
                val bottomBrowse = shelf.obj("bottomEndpoint")?.obj("browseEndpoint")
                val bottomId = bottomBrowse?.str("browseId")?.takeIf { it.isNotBlank() }
                if (bottomId != null && allSongsBrowseId == null) {
                    allSongsBrowseId = bottomId
                    allSongsParams = bottomBrowse.str("params")?.takeIf { it.isNotBlank() }
                }
                val shelfLower = shelfTitle.lowercase()
                val isVideoShelf = "video" in shelfLower
                val isLiveShelf = "live" in shelfLower || "langsung" in shelfLower || "performance" in shelfLower

                val items = shelf.arr("contents").orEmpty()
                for (itemEl in items) {
                    val renderer = itemEl.asObj()?.obj("musicResponsiveListItemRenderer") ?: continue
                    val parsed = parseResponsiveListItem(renderer) ?: continue
                    addCategorizedArtistSong(
                        rawSong = parsed,
                        shelfTitle = shelfTitle,
                        forceVideo = isVideoShelf,
                        forceLive = isLiveShelf
                    )
                }
                if (shelfTitle.isNotEmpty() && items.isEmpty()) continue
            }

            val carousel = secObj.obj("musicCarouselShelfRenderer")
            if (carousel != null) {
                val headerObj = carousel.obj("header")?.obj("musicCarouselShelfBasicHeaderRenderer")
                val headerTitle = headerObj
                    ?.obj("title")
                    ?.runsText()
                    ?.trim()
                    .orEmpty()
                val headerMoreBrowse = headerObj?.obj("moreContentButton")
                    ?.obj("buttonRenderer")
                    ?.obj("navigationEndpoint")
                    ?.obj("browseEndpoint")
                val headerLower = headerTitle.lowercase()
                val isSimilarArtistsSection = "like" in headerLower ||
                    "similar" in headerLower ||
                    "serupa" in headerLower ||
                    "artist" in headerLower ||
                    "artis" in headerLower
                val isPlaylistSection = "playlist" in headerLower || "featured" in headerLower
                val isLiveSection = "live" in headerLower || "langsung" in headerLower || "performance" in headerLower
                val isVideoSection = "video" in headerLower
                val isSongsSection = ("song" in headerLower || "lagu" in headerLower) && !isVideoSection && !isLiveSection

                if (isSongsSection && allSongsBrowseId == null && headerMoreBrowse != null) {
                    val moreId = headerMoreBrowse.str("browseId")?.takeIf { it.isNotBlank() }
                    if (moreId != null) {
                        allSongsBrowseId = moreId
                        allSongsParams = headerMoreBrowse.str("params")?.takeIf { it.isNotBlank() }
                    }
                }

                val contents = carousel.arr("contents").orEmpty()
                for (itemEl in contents) {
                    val itemObj = itemEl.asObj() ?: continue
                    val twoRow = itemObj.obj("musicTwoRowItemRenderer")
                    if (twoRow != null) {
                        val nav = twoRow.obj("navigationEndpoint")
                        val browseEp = nav?.obj("browseEndpoint")
                        val itemBrowseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
                        val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                            ?.obj("browseEndpointContextMusicConfig")
                            ?.str("pageType")
                        val watchVideoId = nav?.obj("watchEndpoint")?.str("videoId")?.takeIf { it.isNotBlank() }

                        val itemTitle = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                        val itemSubtitle = twoRow.obj("subtitle")?.runsText()?.trim().orEmpty()
                        val thumb = twoRow.obj("thumbnailRenderer")
                            ?.obj("musicThumbnailRenderer")
                            ?.obj("thumbnail")
                            ?.extractBestThumbUrl()
                            .orEmpty()

                        val looksLikeArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                            pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                            (itemBrowseId?.startsWith("UC") == true) ||
                            (isSimilarArtistsSection && itemBrowseId != null && !itemBrowseId.startsWith("MPREb_"))

                        val looksLikeAlbum = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                            (itemBrowseId?.startsWith("MPREb_") == true) ||
                            (itemBrowseId?.startsWith("OLAK") == true)

                        when {
                            looksLikeArtist && itemTitle.isNotEmpty() -> {
                                val key = itemBrowseId ?: itemTitle.lowercase()
                                if (seenArtistKeys.add(key)) {
                                    relatedArtists.add(
                                        ArtistSummary(
                                            name = itemTitle,
                                            browseId = itemBrowseId,
                                            subtitle = itemSubtitle,
                                            thumbnailUrl = thumb
                                        )
                                    )
                                }
                            }
                            looksLikeAlbum && itemBrowseId != null && itemTitle.isNotEmpty() -> {
                                if (seenAlbumIds.add(itemBrowseId)) {
                                    val subtitleRuns = twoRow.obj("subtitle")?.extractRuns().orEmpty()
                                    val releaseType = detectReleaseType(subtitleRuns, itemSubtitle, headerTitle)
                                    val albumObj = ArtistAlbum(
                                        browseId = itemBrowseId,
                                        title = itemTitle,
                                        yearOrType = itemSubtitle,
                                        thumbnailUrl = thumb,
                                        artistName = name,
                                        releaseType = releaseType,
                                        playlistId = extractAlbumPlaylistId(twoRow)
                                    )
                                    if (releaseType == ReleaseType.SINGLE || releaseType == ReleaseType.EP) {
                                        singles.add(albumObj)
                                    } else {
                                        albums.add(albumObj)
                                    }
                                }
                            }
                            watchVideoId != null && !isPlaylistSection -> {
                                val song = parseTwoRowItem(twoRow)
                                if (song != null) {
                                    addCategorizedArtistSong(
                                        rawSong = song,
                                        shelfTitle = headerTitle,
                                        forceVideo = isVideoSection,
                                        forceLive = isLiveSection
                                    )
                                }
                            }
                        }
                    }

                    val resp = itemObj.obj("musicResponsiveListItemRenderer")
                    if (resp != null && !isPlaylistSection) {
                        val song = parseResponsiveListItem(resp)
                        if (song != null) {
                            addCategorizedArtistSong(
                                rawSong = song,
                                shelfTitle = headerTitle,
                                forceVideo = isVideoSection,
                                forceLive = isLiveSection
                            )
                        }
                    }
                }
            }

            val grid = secObj.obj("gridRenderer")
            if (grid != null) {
                val items = grid.arr("items").orEmpty()
                for (itemEl in items) {
                    val twoRow = itemEl.asObj()?.obj("musicTwoRowItemRenderer") ?: continue
                    val browseEp = twoRow.obj("navigationEndpoint")?.obj("browseEndpoint")
                    val itemBrowseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() } ?: continue
                    val pageType = browseEp.obj("browseEndpointContextSupportedConfigs")
                        ?.obj("browseEndpointContextMusicConfig")
                        ?.str("pageType")
                    val itemTitle = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                    if (itemTitle.isEmpty()) continue
                    val itemSubtitle = twoRow.obj("subtitle")?.runsText()?.trim().orEmpty()
                    val thumb = twoRow.obj("thumbnailRenderer")
                        ?.obj("musicThumbnailRenderer")
                        ?.obj("thumbnail")
                        ?.extractBestThumbUrl()
                        .orEmpty()

                    if (pageType == "MUSIC_PAGE_TYPE_ARTIST" || itemBrowseId.startsWith("UC")) {
                        if (seenArtistKeys.add(itemBrowseId)) {
                            relatedArtists.add(ArtistSummary(itemTitle, itemBrowseId, itemSubtitle, thumb))
                        }
                    } else if (pageType == "MUSIC_PAGE_TYPE_ALBUM" || itemBrowseId.startsWith("MPREb_") || itemBrowseId.startsWith("OLAK")) {
                        if (seenAlbumIds.add(itemBrowseId)) {
                            val subtitleRuns = twoRow.obj("subtitle")?.extractRuns().orEmpty()
                            val releaseType = detectReleaseType(subtitleRuns, itemSubtitle)
                            val albumObj = ArtistAlbum(
                                browseId = itemBrowseId,
                                title = itemTitle,
                                yearOrType = itemSubtitle,
                                thumbnailUrl = thumb,
                                artistName = name,
                                releaseType = releaseType,
                                playlistId = extractAlbumPlaylistId(twoRow)
                            )
                            if (releaseType == ReleaseType.SINGLE || releaseType == ReleaseType.EP) {
                                singles.add(albumObj)
                            } else {
                                albums.add(albumObj)
                            }
                        }
                    }
                }
            }
        }

        val cleanTopSongs = VideoContentClassifier.filterAndDeduplicateOfficialTracks(topSongs, name)

        return ArtistPage(
            browseId = fallbackBrowseId,
            name = name,
            description = description,
            subscribers = subscribers,
            monthlyAudience = monthlyAudience,
            views = views,
            thumbnailUrl = thumbnailUrl,
            topSongs = cleanTopSongs,
            albums = albums,
            singles = singles,
            relatedArtists = relatedArtists,
            allSongsBrowseId = allSongsBrowseId,
            allSongsParams = allSongsParams,
            musicVideos = musicVideos,
            livePerformances = livePerformances
        )
    }

    private fun enrichArtistFallback(song: Song, artistName: String, browseId: String?): Song {
        val resolvedArtist = if (song.artist.isBlank() || song.artist.equals("Unknown Artist", ignoreCase = true)) {
            artistName
        } else {
            song.artist
        }
        val resolvedBrowse = song.artistBrowseId ?: browseId
        val resolvedList = if (song.artists.isNotEmpty()) {
            song.artists.mapIndexed { idx, ref ->
                if (idx == 0 && ref.browseId == null && resolvedBrowse != null &&
                    ref.name.equals(artistName, ignoreCase = true)
                ) {
                    ref.copy(browseId = resolvedBrowse)
                } else {
                    ref
                }
            }
        } else if (resolvedArtist.isNotBlank() && !resolvedArtist.equals("Unknown Artist", ignoreCase = true)) {
            listOf(ArtistRef(name = resolvedArtist, browseId = resolvedBrowse))
        } else {
            emptyList()
        }
        return song.copy(
            artist = resolvedArtist,
            artistBrowseId = resolvedBrowse,
            artists = resolvedList
        )
    }

    fun parseHomeQuickPicks(root: JsonObject): List<Song> {
        val result = mutableListOf<Song>()
        val seenIds = HashSet<String>()

        val tabs = root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs") ?: return emptyList()

        for (tabEl in tabs) {
            val sections = tabEl.asObj()
                ?.obj("tabRenderer")
                ?.obj("content")
                ?.obj("sectionListRenderer")
                ?.arr("contents") ?: continue

            for (secEl in sections) {
                val secObj = secEl.asObj() ?: continue
                val carouselItems = secObj.obj("musicCarouselShelfRenderer")?.arr("contents")
                if (carouselItems != null) {
                    for (itemEl in carouselItems) {
                        val itemObj = itemEl.asObj() ?: continue
                        val song = itemObj.obj("musicResponsiveListItemRenderer")
                            ?.let(::parseResponsiveListItem)
                            ?: itemObj.obj("musicTwoRowItemRenderer")
                                ?.let(::parseTwoRowItem)
                        if (song != null && seenIds.add(song.videoId)) {
                            result.add(song)
                        }
                    }
                }
                val shelfItems = secObj.obj("musicShelfRenderer")?.arr("contents")
                if (shelfItems != null) {
                    for (itemEl in shelfItems) {
                        val song = itemEl.asObj()
                            ?.obj("musicResponsiveListItemRenderer")
                            ?.let(::parseResponsiveListItem)
                        if (song != null && seenIds.add(song.videoId)) {
                            result.add(song)
                        }
                    }
                }
            }
        }
        return result
    }

    fun parseNextResult(root: JsonObject): NextResult {
        val songs = mutableListOf<Song>()
        val seenIds = HashSet<String>()
        var lyricsBrowseId: String? = null
        var relatedBrowseId: String? = null
        var continuationToken: String? = null
        var automixPlaylistId: String? = null

        // Handle continuation responses (`continuationContents.playlistPanelContinuation`)
        val contPanel = root.obj("continuationContents")?.obj("playlistPanelContinuation")
        if (contPanel != null) {
            continuationToken = extractContinuationToken(contPanel)
            val entries = contPanel.arr("contents").orEmpty()
            for (entryEl in entries) {
                val entryObj = entryEl.asObj() ?: continue
                val song = parsePanelEntryWithCounterpart(entryObj) ?: continue
                if (seenIds.add(song.videoId)) {
                    songs.add(song)
                }
            }
            return NextResult(
                songs = songs,
                lyricsBrowseId = null,
                continuationToken = continuationToken,
                automixPlaylistId = null,
                relatedBrowseId = null
            )
        }

        val tabs = root.obj("contents")
            ?.obj("singleColumnMusicWatchNextResultsRenderer")
            ?.obj("tabbedRenderer")
            ?.obj("watchNextTabbedResultsRenderer")
            ?.arr("tabs") ?: return NextResult(emptyList(), null)

        for (tabEl in tabs) {
            val tabRenderer = tabEl.asObj()?.obj("tabRenderer") ?: continue
            val browseId = tabRenderer.obj("endpoint")
                ?.obj("browseEndpoint")
                ?.str("browseId")

            if (browseId != null) {
                when {
                    browseId.startsWith("MPLYt_") -> lyricsBrowseId = browseId
                    browseId.startsWith("MPTRt_") -> relatedBrowseId = browseId
                }
            }

            val panel = tabRenderer.obj("content")
                ?.obj("musicQueueRenderer")
                ?.obj("content")
                ?.obj("playlistPanelRenderer") ?: continue

            if (continuationToken == null) {
                continuationToken = extractContinuationToken(panel)
            }

            val panelContents = panel.arr("contents") ?: continue
            for (entryEl in panelContents) {
                val entryObj = entryEl.asObj() ?: continue
                val automixId = entryObj.obj("automixPreviewVideoRenderer")
                    ?.obj("content")
                    ?.obj("automixPlaylistVideoRenderer")
                    ?.obj("navigationEndpoint")
                    ?.obj("watchPlaylistEndpoint")
                    ?.str("playlistId")
                    ?.takeIf { it.isNotBlank() }
                if (automixId != null && automixPlaylistId == null) {
                    automixPlaylistId = automixId
                }

                val song = parsePanelEntryWithCounterpart(entryObj) ?: continue
                if (seenIds.add(song.videoId)) {
                    songs.add(song)
                }
            }
        }

        return NextResult(
            songs = songs,
            lyricsBrowseId = lyricsBrowseId,
            continuationToken = continuationToken,
            automixPlaylistId = automixPlaylistId,
            relatedBrowseId = relatedBrowseId
        )
    }

    private fun parsePanelEntryWithCounterpart(entryObj: JsonObject): Song? {
        val directRenderer = entryObj.obj("playlistPanelVideoRenderer")
        if (directRenderer != null) {
            return parsePlaylistPanelVideo(directRenderer)
        }
        val wrapper = entryObj.obj("playlistPanelVideoWrapperRenderer") ?: return null
        val primaryRenderer = wrapper.obj("primaryRenderer")?.obj("playlistPanelVideoRenderer") ?: return null
        val primarySong = parsePlaylistPanelVideo(primaryRenderer) ?: return null

        var bestAtvId: String? = null
        var fallbackCounterpartId: String? = null
        for (cpEl in wrapper.arr("counterpart").orEmpty()) {
            val cpRenderer = cpEl.asObj()?.obj("counterpartRenderer")?.obj("playlistPanelVideoRenderer") ?: continue
            val cpSong = parsePlaylistPanelVideo(cpRenderer) ?: continue
            if (cpSong.videoId.isBlank() || cpSong.videoId == primarySong.videoId) continue
            if (cpSong.musicVideoType == MusicVideoType.ATV) {
                bestAtvId = cpSong.videoId
                break
            } else if (fallbackCounterpartId == null) {
                fallbackCounterpartId = cpSong.videoId
            }
        }
        val resolvedCounterpart = bestAtvId ?: fallbackCounterpartId
        return if (resolvedCounterpart != null) {
            primarySong.copy(counterpartVideoId = resolvedCounterpart)
        } else {
            primarySong
        }
    }

    private fun extractContinuationToken(panel: JsonObject): String? {
        val continuations = panel.arr("continuations") ?: return null
        for (contEl in continuations) {
            val contObj = contEl.asObj() ?: continue
            val token = contObj.obj("nextRadioContinuationData")?.str("continuation")
                ?: contObj.obj("nextContinuationData")?.str("continuation")
            if (!token.isNullOrBlank()) return token
        }
        return null
    }

    fun parseRelatedContext(root: JsonObject): RelatedContext {
        val songs = mutableListOf<Song>()
        val seenSongIds = HashSet<String>()
        val similarArtists = mutableListOf<ArtistSummary>()
        val seenArtistKeys = HashSet<String>()
        val playlistTitles = mutableListOf<String>()
        val seenPlaylistTitles = HashSet<String>()
        val playlists = mutableListOf<RelatedPlaylistRef>()
        val seenPlaylistIds = HashSet<String>()

        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val itemArrays = listOfNotNull(
                secObj.obj("musicCarouselShelfRenderer")?.arr("contents"),
                secObj.obj("musicShelfRenderer")?.arr("contents"),
                secObj.obj("gridRenderer")?.arr("items")
            )
            for (items in itemArrays) {
                for (itemEl in items) {
                    val itemObj = itemEl.asObj() ?: continue

                    itemObj.obj("musicResponsiveListItemRenderer")?.let { resp ->
                        val song = parseResponsiveListItem(resp)
                        if (song != null && seenSongIds.add(song.videoId)) {
                            songs.add(song)
                        }
                    }

                    itemObj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                        val nav = twoRow.obj("navigationEndpoint")
                        val browseEp = nav?.obj("browseEndpoint")
                        val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
                        val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                            ?.obj("browseEndpointContextMusicConfig")
                            ?.str("pageType")
                        val title = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                        val subtitle = twoRow.obj("subtitle")?.runsText()?.trim().orEmpty()
                        val thumb = twoRow.obj("thumbnailRenderer")
                            ?.obj("musicThumbnailRenderer")
                            ?.obj("thumbnail")
                            ?.extractBestThumbUrl()
                            .orEmpty()

                        val isArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                            pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                            (browseId?.startsWith("UC") == true)
                        val isPlaylist = pageType == "MUSIC_PAGE_TYPE_PLAYLIST" ||
                            (browseId?.startsWith("VL") == true) ||
                            (browseId?.startsWith("RD") == true) ||
                            (browseId?.startsWith("OLAK") == true)

                        when {
                            isArtist && title.isNotEmpty() -> {
                                val key = browseId ?: title.lowercase()
                                if (seenArtistKeys.add(key)) {
                                    similarArtists.add(
                                        ArtistSummary(
                                            name = title,
                                            browseId = browseId,
                                            subtitle = subtitle,
                                            thumbnailUrl = thumb
                                        )
                                    )
                                }
                            }
                            isPlaylist && title.isNotEmpty() -> {
                                if (seenPlaylistTitles.add(title.lowercase())) {
                                    playlistTitles.add(title)
                                }
                                if (!browseId.isNullOrBlank() && seenPlaylistIds.add(browseId)) {
                                    playlists.add(RelatedPlaylistRef(title = title, browseId = browseId))
                                }
                            }
                            nav?.obj("watchEndpoint")?.str("videoId")?.isNotBlank() == true -> {
                                val song = parseTwoRowItem(twoRow)
                                if (song != null && seenSongIds.add(song.videoId)) {
                                    songs.add(song)
                                }
                            }
                        }
                    }
                }
            }
        }

        return RelatedContext(
            songs = songs,
            similarArtists = similarArtists,
            playlistTitles = playlistTitles,
            playlists = playlists
        )
    }

    fun parseYouTubeLyrics(root: JsonObject): Pair<String, String?>? {
        val sections = root.obj("contents")
            ?.obj("sectionListRenderer")
            ?.arr("contents") ?: return null

        for (secEl in sections) {
            val shelf = secEl.asObj()?.obj("musicDescriptionShelfRenderer") ?: continue
            val text = shelf.obj("description")?.runsText()?.trim()
            if (!text.isNullOrEmpty()) {
                val footer = shelf.obj("footer")?.runsText()?.trim()
                return text to footer
            }
        }
        return null
    }

    fun parseAccountInfo(root: JsonObject): AccountInfo? {
        val actions = root.arr("actions") ?: return null
        for (actionEl in actions) {
            val header = actionEl.asObj()
                ?.obj("openPopupAction")
                ?.obj("popup")
                ?.obj("multiPageMenuRenderer")
                ?.obj("header")
                ?.obj("activeAccountHeaderRenderer")
                ?: continue

            val name = header.obj("accountName")?.runsText()?.trim().orEmpty()
            if (name.isEmpty()) continue
            val email = header.obj("accountEmail")?.runsText()?.trim().orEmpty()
            val handle = header.obj("channelHandle")?.runsText()?.trim().orEmpty()
            val avatar = header.obj("accountPhoto")
                ?.extractBestThumbUrl()
                .orEmpty()

            return AccountInfo(
                name = name,
                email = email,
                handle = handle,
                avatarUrl = avatar
            )
        }
        return null
    }

    fun parseLibraryPlaylists(root: JsonObject): List<RemotePlaylist> {
        val result = mutableListOf<RemotePlaylist>()
        val seen = HashSet<String>()

        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val itemArrays = listOfNotNull(
                secObj.obj("gridRenderer")?.arr("items"),
                secObj.obj("musicCarouselShelfRenderer")?.arr("contents"),
                secObj.obj("musicShelfRenderer")?.arr("contents")
            )
            for (items in itemArrays) {
                for (itemEl in items) {
                    val obj = itemEl.asObj() ?: continue
                    val twoRow = obj.obj("musicTwoRowItemRenderer")
                    if (twoRow != null) {
                        val browseId = twoRow.obj("navigationEndpoint")
                            ?.obj("browseEndpoint")
                            ?.str("browseId")
                            ?.takeIf { it.isNotBlank() }
                            ?: continue
                        // Skip "New playlist" placeholder buttons
                        if (!browseId.startsWith("VL") && !browseId.startsWith("FE")) continue
                        val title = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                        if (title.isEmpty()) continue
                        val subtitle = twoRow.obj("subtitle")?.runsText()?.trim().orEmpty()
                        val thumb = twoRow.obj("thumbnailRenderer")
                            ?.obj("musicThumbnailRenderer")
                            ?.obj("thumbnail")
                            ?.extractBestThumbUrl()
                            .orEmpty()

                        if (seen.add(browseId)) {
                            result.add(
                                RemotePlaylist(
                                    browseId = browseId,
                                    title = title,
                                    subtitle = subtitle,
                                    thumbnailUrl = thumb
                                )
                            )
                        }
                    }
                }
            }
        }
        return result
    }

    fun parseHomeFeed(root: JsonObject): HomeFeedData {
        val quickPicks = mutableListOf<Song>()
        val seenQuickPickIds = HashSet<String>()
        val todayRecs = mutableListOf<Song>()
        val seenRecIds = HashSet<String>()
        val artists = mutableListOf<ArtistSummary>()
        val seenArtistKeys = HashSet<String>()
        val albums = mutableListOf<ArtistAlbum>()
        val eps = mutableListOf<ArtistAlbum>()
        val seenAlbumIds = HashSet<String>()
        val explicitCommunityPlaylists = mutableListOf<CommunityPlaylistItem>()
        val structuralPlaylistShelves = mutableListOf<List<CommunityPlaylistItem>>()
        val seenPlaylistIds = HashSet<String>()
        val shelves = mutableListOf<HomeShelf>()

        fun addSongForSection(song: Song, isRecSection: Boolean, isQuickPicksSection: Boolean) {
            if (VideoContentClassifier.isGameOrAnimeClip(song)) return
            if (isRecSection && !isQuickPicksSection) {
                if (seenRecIds.add(song.videoId)) todayRecs.add(song)
            } else {
                if (seenQuickPickIds.add(song.videoId)) quickPicks.add(song)
            }
        }

        val sections = extractBrowseSections(root)
        sections.forEachIndexed { secIndex, secEl ->
            val secObj = secEl.asObj() ?: return@forEachIndexed
            val carousel = secObj.obj("musicCarouselShelfRenderer")
            val shelf = secObj.obj("musicShelfRenderer")
            val grid = secObj.obj("gridRenderer")

            val headerObj = carousel?.obj("header")?.obj("musicCarouselShelfBasicHeaderRenderer")
            val headerTitle = headerObj?.obj("title")?.runsText()?.trim()
                ?: shelf?.obj("title")?.runsText()?.trim()
                ?: grid?.obj("header")?.obj("gridHeaderRenderer")?.obj("title")?.runsText()?.trim()
                ?: ""
            val headerLower = headerTitle.lowercase()
            val hasMoreEndpoint = headerObj?.obj("moreContentButton") != null ||
                shelf?.obj("bottomEndpoint") != null

            val isQuickPicksSection = "quick pick" in headerLower ||
                "pilihan cepat" in headerLower ||
                "listen again" in headerLower ||
                "putar lagi" in headerLower ||
                "start radio" in headerLower
            val isRecSection = "recommend" in headerLower ||
                "rekomendasi" in headerLower ||
                "mixed for you" in headerLower ||
                "forgotten" in headerLower ||
                "trending" in headerLower ||
                "new release" in headerLower ||
                "rilis baru" in headerLower ||
                "today" in headerLower ||
                "hari ini" in headerLower ||
                "untuk anda" in headerLower ||
                "untuk kamu" in headerLower ||
                "chart" in headerLower ||
                "mood" in headerLower ||
                "discover" in headerLower
            val isCommunityHeader = "community" in headerLower ||
                "komunitas" in headerLower

            val items = carousel?.arr("contents")
                ?: shelf?.arr("contents")
                ?: grid?.arr("items")
                ?: return@forEachIndexed

            val shelfPlaylists = mutableListOf<CommunityPlaylistItem>()
            val shelfItems = mutableListOf<HomeShelfItem>()
            var twoRowCount = 0

            for (itemEl in items) {
                val itemObj = itemEl.asObj() ?: continue

                itemObj.obj("musicResponsiveListItemRenderer")?.let { resp ->
                    val navBrowse = resp.obj("navigationEndpoint")?.obj("browseEndpoint")
                    val browseId = navBrowse?.str("browseId")?.takeIf { it.isNotBlank() }
                    val pageType = navBrowse?.obj("browseEndpointContextSupportedConfigs")
                        ?.obj("browseEndpointContextMusicConfig")
                        ?.str("pageType")

                    when {
                        pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId?.startsWith("UC") == true -> {
                            parseArtistListItem(resp, browseId)?.let { art ->
                                shelfItems.add(HomeShelfItem.ArtistItem(art))
                                val key = art.browseId ?: art.name.lowercase()
                                if (seenArtistKeys.add(key)) artists.add(art)
                            }
                        }
                        pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId?.startsWith("MPREb_") == true || browseId?.startsWith("OLAK") == true -> {
                            parseAlbumListItem(resp, headerTitle)?.let { alb ->
                                shelfItems.add(HomeShelfItem.AlbumItem(alb))
                                if (seenAlbumIds.add(alb.browseId)) {
                                    if (alb.releaseType == ReleaseType.EP || alb.releaseType == ReleaseType.SINGLE) {
                                        eps.add(alb)
                                    } else {
                                        albums.add(alb)
                                    }
                                }
                            }
                        }
                        else -> {
                            parseResponsiveListItem(resp)?.let { song ->
                                if (!VideoContentClassifier.isGameOrAnimeClip(song)) {
                                    shelfItems.add(HomeShelfItem.SongItem(song))
                                }
                                addSongForSection(song, isRecSection, isQuickPicksSection)
                            }
                        }
                    }
                }

                itemObj.obj("musicTwoRowItemRenderer")?.let { twoRow ->
                    twoRowCount++
                    val nav = twoRow.obj("navigationEndpoint")
                    val browseEp = nav?.obj("browseEndpoint")
                    val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
                    val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                        ?.obj("browseEndpointContextMusicConfig")
                        ?.str("pageType")
                    val title = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                    val subtitleObj = twoRow.obj("subtitle")
                    val subtitleRuns = subtitleObj?.extractRuns().orEmpty()
                    val subtitle = subtitleObj?.runsText()?.trim().orEmpty()
                    val thumb = twoRow.obj("thumbnailRenderer")
                        ?.obj("musicThumbnailRenderer")
                        ?.obj("thumbnail")
                        ?.extractBestThumbUrl()
                        .orEmpty()

                    val isArtist = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                        pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                        (browseId?.startsWith("UC") == true)
                    val isAlbum = browseId != null && (
                        pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                            browseId.startsWith("MPREb_") ||
                            browseId.startsWith("OLAK")
                        )
                    val isPlaylist = browseId != null && !isAlbum && !isArtist && (
                        pageType == "MUSIC_PAGE_TYPE_PLAYLIST" ||
                            browseId.startsWith("VL") ||
                            browseId.startsWith("PL") ||
                            browseId.startsWith("RDCLAK")
                        )

                    when {
                        isArtist && title.isNotEmpty() -> {
                            val artObj = ArtistSummary(
                                name = title,
                                browseId = browseId,
                                subtitle = subtitle,
                                thumbnailUrl = thumb
                            )
                            shelfItems.add(HomeShelfItem.ArtistItem(artObj))
                            val key = browseId ?: title.lowercase()
                            if (seenArtistKeys.add(key)) {
                                artists.add(artObj)
                            }
                        }
                        isAlbum && browseId != null && title.isNotEmpty() -> {
                            val (artistName, yearOrType, releaseType) = extractAlbumSubtitleMeta(
                                runs = subtitleRuns,
                                subtitleText = subtitle,
                                shelfTitle = headerTitle
                            )
                            val albumObj = ArtistAlbum(
                                browseId = browseId,
                                title = title,
                                yearOrType = yearOrType,
                                thumbnailUrl = thumb,
                                artistName = artistName,
                                releaseType = releaseType,
                                playlistId = extractAlbumPlaylistId(twoRow)
                            )
                            shelfItems.add(HomeShelfItem.AlbumItem(albumObj))
                            if (seenAlbumIds.add(browseId)) {
                                if (releaseType == ReleaseType.EP || releaseType == ReleaseType.SINGLE) {
                                    eps.add(albumObj)
                                } else {
                                    albums.add(albumObj)
                                }
                            }
                        }
                        isPlaylist && browseId != null && title.isNotEmpty() -> {
                            val plItem = CommunityPlaylistItem(
                                browseId = browseId,
                                title = title,
                                subtitle = subtitle,
                                thumbnailUrl = thumb
                            )
                            shelfItems.add(HomeShelfItem.PlaylistItem(plItem))
                            if (isCommunityHeader) {
                                if (seenPlaylistIds.add(browseId)) {
                                    explicitCommunityPlaylists.add(plItem)
                                }
                            } else {
                                shelfPlaylists.add(plItem)
                            }
                        }
                        else -> {
                            parseTwoRowItem(twoRow)?.let { song ->
                                if (!VideoContentClassifier.isGameOrAnimeClip(song)) {
                                    shelfItems.add(HomeShelfItem.SongItem(song))
                                }
                                addSongForSection(song, isRecSection, isQuickPicksSection)
                            }
                        }
                    }

                    // Also extract any embedded artist references inside subtitles
                    for (run in subtitleRuns) {
                        if (run.isArtistEndpoint && run.text.isNotBlank()) {
                            val artKey = run.browseId ?: run.text.lowercase()
                            if (seenArtistKeys.add(artKey)) {
                                artists.add(ArtistSummary(name = run.text, browseId = run.browseId))
                            }
                        }
                    }
                }
            }

            if (!isCommunityHeader && shelfPlaylists.size >= 2 && (twoRowCount == shelfPlaylists.size || !hasMoreEndpoint)) {
                structuralPlaylistShelves.add(shelfPlaylists)
            }

            if (shelfItems.isNotEmpty()) {
                val songCount = shelfItems.count { it is HomeShelfItem.SongItem }
                val playlistCount = shelfItems.count { it is HomeShelfItem.PlaylistItem }
                val layout = when {
                    songCount * 2 >= shelfItems.size -> HomeShelfLayout.SONG_COLUMNS
                    isCommunityHeader || (playlistCount == shelfItems.size && shelfPlaylists.size >= 2 && (twoRowCount == shelfPlaylists.size || !hasMoreEndpoint)) ->
                        HomeShelfLayout.COMMUNITY_CARDS
                    else -> HomeShelfLayout.CAROUSEL_CARDS
                }
                val resolvedTitle = headerTitle.ifBlank {
                    when {
                        isQuickPicksSection -> "Quick Picks"
                        isRecSection -> "Rekomendasi"
                        isCommunityHeader -> "Playlist Komunitas"
                        playlistCount == shelfItems.size -> "Playlist"
                        else -> "Pilihan Untukmu"
                    }
                }
                val slug = resolvedTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                shelves.add(
                    HomeShelf(
                        id = "shelf_${secIndex}_${slug.ifEmpty { "section" }}",
                        title = resolvedTitle,
                        layout = layout,
                        items = shelfItems
                    )
                )
            }
        }

        val finalPlaylists = if (explicitCommunityPlaylists.isNotEmpty()) {
            explicitCommunityPlaylists
        } else {
            val picked = mutableListOf<CommunityPlaylistItem>()
            for (shelfList in structuralPlaylistShelves) {
                for (item in shelfList) {
                    if (seenPlaylistIds.add(item.browseId)) picked.add(item)
                }
            }
            picked
        }

        return HomeFeedData(
            quickPicks = quickPicks,
            todayRecommendations = todayRecs,
            artists = artists,
            albums = albums,
            eps = eps,
            communityPlaylists = finalPlaylists,
            shelves = shelves,
            continuationToken = extractHomeContinuationToken(root)
        )
    }

    private fun extractContinuationsToken(continuations: JsonArray?): String? =
        continuations
            ?.firstOrNull()
            ?.asObj()
            ?.obj("nextContinuationData")
            ?.str("continuation")
            ?.takeIf { it.isNotBlank() }

    fun extractHomeContinuationToken(root: JsonObject): String? {
        root.obj("continuationContents")
            ?.obj("sectionListContinuation")
            ?.arr("continuations")
            ?.let(::extractContinuationsToken)
            ?.let { return it }

        root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs")
            ?.forEach { tabEl ->
                tabEl.asObj()
                    ?.obj("tabRenderer")
                    ?.obj("content")
                    ?.obj("sectionListRenderer")
                    ?.arr("continuations")
                    ?.let(::extractContinuationsToken)
                    ?.let { return it }
            }

        return root.obj("contents")
            ?.obj("sectionListRenderer")
            ?.arr("continuations")
            ?.let(::extractContinuationsToken)
    }

    fun parseLikedAlbums(root: JsonObject): List<ArtistAlbum> {
        val result = mutableListOf<ArtistAlbum>()
        val seen = HashSet<String>()
        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val itemArrays = listOfNotNull(
                secObj.obj("gridRenderer")?.arr("items"),
                secObj.obj("musicCarouselShelfRenderer")?.arr("contents"),
                secObj.obj("musicShelfRenderer")?.arr("contents")
            )
            for (items in itemArrays) {
                for (itemEl in items) {
                    val obj = itemEl.asObj() ?: continue
                    obj.obj("musicResponsiveListItemRenderer")?.let { resp ->
                        parseAlbumListItem(resp)?.let { alb ->
                            if (seen.add(alb.browseId)) result.add(alb)
                        }
                    }
                    val twoRow = obj.obj("musicTwoRowItemRenderer") ?: continue
                    val browseEp = twoRow.obj("navigationEndpoint")?.obj("browseEndpoint") ?: continue
                    val browseId = browseEp.str("browseId")?.takeIf { it.isNotBlank() } ?: continue
                    val pageType = browseEp.obj("browseEndpointContextSupportedConfigs")
                        ?.obj("browseEndpointContextMusicConfig")
                        ?.str("pageType")
                    val looksLikeAlbum = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
                        browseId.startsWith("MPREb_") ||
                        browseId.startsWith("OLAK")
                    if (!looksLikeAlbum) continue

                    val title = twoRow.obj("title")?.runsText()?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val subtitleObj = twoRow.obj("subtitle")
                    val subtitleRuns = subtitleObj?.extractRuns().orEmpty()
                    val subtitleText = subtitleObj?.runsText()?.trim().orEmpty()
                    val thumb = twoRow.obj("thumbnailRenderer")
                        ?.obj("musicThumbnailRenderer")
                        ?.obj("thumbnail")
                        ?.extractBestThumbUrl()
                        .orEmpty()
                    val (artistName, yearOrType, releaseType) = extractAlbumSubtitleMeta(
                        runs = subtitleRuns,
                        subtitleText = subtitleText
                    )
                    if (seen.add(browseId)) {
                        result.add(
                            ArtistAlbum(
                                browseId = browseId,
                                title = title,
                                yearOrType = yearOrType,
                                thumbnailUrl = thumb,
                                artistName = artistName,
                                releaseType = releaseType,
                                playlistId = extractAlbumPlaylistId(twoRow)
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    fun parsePlaylistSongs(root: JsonObject): List<Song> = parsePlaylistPage(root).first

    fun parsePlaylistPage(root: JsonObject): Pair<List<Song>, String?> {
        val result = mutableListOf<Song>()
        val seen = HashSet<String>()
        var continuationToken: String? = null

        fun inspectItems(items: JsonArray?) {
            if (items == null) return
            for (itemEl in items) {
                val itemObj = itemEl.asObj() ?: continue
                if (continuationToken == null) {
                    val tokenFromItem = itemObj.obj("continuationItemRenderer")
                        ?.obj("continuationEndpoint")
                        ?.obj("continuationCommand")
                        ?.str("token")
                        ?.takeIf { it.isNotBlank() }
                    if (tokenFromItem != null) {
                        continuationToken = tokenFromItem
                    }
                }
                val song = itemObj.obj("musicResponsiveListItemRenderer")
                    ?.let(::parseResponsiveListItem)
                    ?: itemObj.obj("musicTwoRowItemRenderer")
                        ?.let(::parseTwoRowItem)
                if (song != null && seen.add(song.videoId)) {
                    result.add(song)
                }
            }
        }

        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val musicShelf = secObj.obj("musicShelfRenderer")
            val playlistShelf = secObj.obj("musicPlaylistShelfRenderer")
            val carouselShelf = secObj.obj("musicCarouselShelfRenderer")

            inspectItems(musicShelf?.arr("contents"))
            inspectItems(playlistShelf?.arr("contents"))
            inspectItems(carouselShelf?.arr("contents"))

            if (continuationToken == null) {
                continuationToken = extractContinuationsToken(playlistShelf?.arr("continuations"))
                    ?: extractContinuationsToken(musicShelf?.arr("continuations"))
            }
        }

        val contContents = root.obj("continuationContents")
        contContents?.obj("musicPlaylistShelfContinuation")?.let { cont ->
            inspectItems(cont.arr("contents"))
            if (continuationToken == null) {
                continuationToken = extractContinuationsToken(cont.arr("continuations"))
            }
        }
        contContents?.obj("musicShelfContinuation")?.let { cont ->
            inspectItems(cont.arr("contents"))
            if (continuationToken == null) {
                continuationToken = extractContinuationsToken(cont.arr("continuations"))
            }
        }

        root.arr("onResponseReceivedActions")?.forEach { actionEl ->
            val contItems = actionEl.asObj()
                ?.obj("appendContinuationItemsAction")
                ?.arr("continuationItems")
            inspectItems(contItems)
        }

        if (continuationToken == null) {
            continuationToken = extractHomeContinuationToken(root)
        }

        return result to continuationToken
    }

    fun parseAlbumTracksAndPlaylistId(root: JsonObject): AlbumTracksResult {
        val songs = extractSongsFromBrowseSections(root)
        val playlistId = findOlakPlaylistId(root.obj("header"))
            ?: findOlakPlaylistId(root.obj("contents")?.obj("twoColumnBrowseResultsRenderer")?.arr("tabs"))
            ?: findOlakPlaylistId(root)
        return AlbumTracksResult(songs = songs, playlistId = playlistId)
    }

    private fun findOlakPlaylistId(element: JsonElement?): String? {
        when (element) {
            is JsonObject -> {
                val direct = element.str("playlistId")?.takeIf { it.startsWith("OLAK") }
                if (direct != null) return direct
                for ((_, value) in element) {
                    val nested = findOlakPlaylistId(value)
                    if (nested != null) return nested
                }
            }
            is JsonArray -> {
                for (item in element) {
                    val nested = findOlakPlaylistId(item)
                    if (nested != null) return nested
                }
            }
            else -> Unit
        }
        return null
    }

    fun parseHistorySongs(root: JsonObject): List<Song> = extractSongsFromBrowseSections(root)

    fun parsePlaybackTracking(root: JsonObject): PlaybackTrackingUrls? {
        val tracking = root.obj("playbackTracking") ?: return null
        val playbackUrl = tracking.obj("videostatsPlaybackUrl")
            ?.str("baseUrl")
            ?.let(Song::normalizeThumbnailUrl)
            .orEmpty()
        val watchtimeUrl = tracking.obj("videostatsWatchtimeUrl")
            ?.str("baseUrl")
            ?.let(Song::normalizeThumbnailUrl)
            .orEmpty()
        if (playbackUrl.isBlank() && watchtimeUrl.isBlank()) return null

        val lengthSeconds = root.obj("videoDetails")
            ?.str("lengthSeconds")
            ?.toIntOrNull()
            ?.coerceAtLeast(0)
            ?: 0

        return PlaybackTrackingUrls(
            videostatsPlaybackUrl = playbackUrl,
            videostatsWatchtimeUrl = watchtimeUrl,
            lengthSeconds = lengthSeconds
        )
    }

    private fun extractSongsFromBrowseSections(root: JsonObject): List<Song> {
        val result = mutableListOf<Song>()
        val seen = HashSet<String>()

        val sections = extractBrowseSections(root)
        for (secEl in sections) {
            val secObj = secEl.asObj() ?: continue
            val itemArrays = listOfNotNull(
                secObj.obj("musicShelfRenderer")?.arr("contents"),
                secObj.obj("musicPlaylistShelfRenderer")?.arr("contents"),
                secObj.obj("musicCarouselShelfRenderer")?.arr("contents")
            )
            for (items in itemArrays) {
                for (itemEl in items) {
                    val itemObj = itemEl.asObj() ?: continue
                    val song = itemObj.obj("musicResponsiveListItemRenderer")
                        ?.let(::parseResponsiveListItem)
                        ?: itemObj.obj("musicTwoRowItemRenderer")
                            ?.let(::parseTwoRowItem)
                    if (song != null && seen.add(song.videoId)) {
                        result.add(song)
                    }
                }
            }
        }
        return result
    }

    private fun extractBrowseSections(root: JsonObject): List<JsonElement> {
        val sections = mutableListOf<JsonElement>()
        val contents = root.obj("contents")

        if (contents != null) {
            // Single-column layout (mobile / standard browse)
            contents.obj("singleColumnBrowseResultsRenderer")
                ?.arr("tabs")
                ?.forEach { tabEl ->
                    tabEl.asObj()
                        ?.obj("tabRenderer")
                        ?.obj("content")
                        ?.obj("sectionListRenderer")
                        ?.arr("contents")
                        ?.let { sections.addAll(it) }
                }

            // Two-column layout (modern WEB_REMIX playlists, albums & liked songs)
            val twoCol = contents.obj("twoColumnBrowseResultsRenderer")
            twoCol?.obj("secondaryContents")
                ?.obj("sectionListRenderer")
                ?.arr("contents")
                ?.let { sections.addAll(it) }
            twoCol?.arr("tabs")
                ?.forEach { tabEl ->
                    tabEl.asObj()
                        ?.obj("tabRenderer")
                        ?.obj("content")
                        ?.obj("sectionListRenderer")
                        ?.arr("contents")
                        ?.let { sections.addAll(it) }
                }

            // Direct sectionListRenderer fallback
            contents.obj("sectionListRenderer")
                ?.arr("contents")
                ?.let { sections.addAll(it) }
        }

        // Continuation response (sectionListContinuation)
        root.obj("continuationContents")
            ?.obj("sectionListContinuation")
            ?.arr("contents")
            ?.let { sections.addAll(it) }

        return sections
    }

    fun extractVisitorData(root: JsonObject): String? {
        return root.obj("responseContext")?.str("visitorData")?.takeIf { it.isNotBlank() }
    }

    fun parseDurationToSeconds(text: String?): Int {
        val trimmed = text?.trim() ?: return 0
        if (!DURATION_REGEX.matches(trimmed)) return 0
        val parts = trimmed.split(':', '.')
        return try {
            when (parts.size) {
                2 -> parts[0].toInt() * 60 + parts[1].toInt()
                3 -> parts[0].toInt() * 3600 + parts[1].toInt() * 60 + parts[2].toInt()
                else -> 0
            }
        } catch (_: NumberFormatException) {
            0
        }
    }

    private fun parseResponsiveListItem(renderer: JsonObject): Song? {
        val overlayWatchEp = renderer.obj("overlay")
            ?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")
            ?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")
            ?.obj("watchEndpoint")
        val directWatchEp = renderer.obj("navigationEndpoint")?.obj("watchEndpoint")
        val titleRunWatchEp = renderer.arr("flexColumns")
            ?.firstOrNull()
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.arr("runs")
            ?.firstNotNullOfOrNull { runEl ->
                runEl.asObj()?.obj("navigationEndpoint")?.obj("watchEndpoint")
            }
        val menuWatchEp = renderer.obj("menu")
            ?.obj("menuRenderer")
            ?.arr("items")
            ?.firstNotNullOfOrNull { itemEl ->
                itemEl.asObj()
                    ?.obj("menuNavigationItemRenderer")
                    ?.obj("navigationEndpoint")
                    ?.obj("watchEndpoint")
            }

        val videoId = renderer.obj("playlistItemData")?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: overlayWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: directWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: titleRunWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: menuWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: return null

        if (videoId.isBlank()) return null

        val mvType = listOfNotNull(overlayWatchEp, directWatchEp, titleRunWatchEp, menuWatchEp)
            .map(::extractMusicVideoType)
            .firstOrNull { it != MusicVideoType.UNKNOWN }
            ?: MusicVideoType.UNKNOWN

        val flexColumns = renderer.arr("flexColumns") ?: return null
        val title = flexColumns.getOrNull(0)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.runsText()
            ?.trim()
            .orEmpty()
        if (title.isEmpty()) return null

        val subtitleRuns = flexColumns.getOrNull(1)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.extractRuns()
            .orEmpty()

        val thirdColRuns = flexColumns.getOrNull(2)
            ?.asObj()
            ?.obj("musicResponsiveListItemFlexColumnRenderer")
            ?.obj("text")
            ?.extractRuns()
            .orEmpty()

        // Also check fixedColumns for duration if present
        val fixedDuration = renderer.arr("fixedColumns")
            ?.firstOrNull()
            ?.asObj()
            ?.obj("musicResponsiveListItemFixedColumnRenderer")
            ?.obj("text")
            ?.runsText()
            ?.trim()

        val menuArtistBrowseId = extractMenuArtistBrowseId(renderer)
        val meta = extractMetadataFromRuns(
            runs = subtitleRuns,
            extraAlbumRuns = thirdColRuns,
            menuArtistBrowseId = menuArtistBrowseId,
            explicitDuration = fixedDuration
        )

        val thumb = renderer.obj("thumbnail")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        val baseSong = Song(
            videoId = videoId,
            title = title,
            artist = meta.artistDisplay,
            album = meta.album,
            durationSeconds = meta.durationSeconds,
            thumbnailUrl = thumb,
            artistBrowseId = meta.artistBrowseId,
            artists = meta.artists,
            musicVideoType = mvType
        )
        return baseSong.copy(contentCategory = VideoContentClassifier.classify(baseSong))
    }

    private fun parseTwoRowItem(renderer: JsonObject): Song? {
        val navWatchEp = renderer.obj("navigationEndpoint")?.obj("watchEndpoint")
        val overlayWatchEp = renderer.obj("thumbnailOverlay")
            ?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")
            ?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")
            ?.obj("watchEndpoint")
        val videoId = navWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: overlayWatchEp?.str("videoId")?.takeIf { it.isNotBlank() }
            ?: return null

        val mvType = listOfNotNull(navWatchEp, overlayWatchEp)
            .map(::extractMusicVideoType)
            .firstOrNull { it != MusicVideoType.UNKNOWN }
            ?: MusicVideoType.UNKNOWN

        val title = renderer.obj("title")?.runsText()?.trim().orEmpty()
        if (title.isEmpty()) return null

        val subtitleRuns = renderer.obj("subtitle")?.extractRuns().orEmpty()
        val menuArtistBrowseId = extractMenuArtistBrowseId(renderer)
        val meta = extractMetadataFromRuns(
            runs = subtitleRuns,
            menuArtistBrowseId = menuArtistBrowseId,
            explicitDuration = null
        )

        val thumb = renderer.obj("thumbnailRenderer")
            ?.obj("musicThumbnailRenderer")
            ?.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        val baseSong = Song(
            videoId = videoId,
            title = title,
            artist = meta.artistDisplay,
            album = meta.album,
            durationSeconds = meta.durationSeconds,
            thumbnailUrl = thumb,
            artistBrowseId = meta.artistBrowseId,
            artists = meta.artists,
            musicVideoType = mvType
        )
        return baseSong.copy(contentCategory = VideoContentClassifier.classify(baseSong))
    }

    private fun parsePlaylistPanelVideo(renderer: JsonObject): Song? {
        val videoId = renderer.str("videoId")?.takeIf { it.isNotBlank() } ?: return null
        val title = renderer.obj("title")?.runsText()?.trim().orEmpty()
        if (title.isEmpty()) return null

        val mvType = extractMusicVideoType(renderer.obj("navigationEndpoint")?.obj("watchEndpoint"))
        val durationText = renderer.obj("lengthText")?.runsText()?.trim()
        val bylineRuns = (renderer.obj("longBylineText") ?: renderer.obj("shortBylineText"))
            ?.extractRuns()
            .orEmpty()
        val menuArtistBrowseId = extractMenuArtistBrowseId(renderer)

        val meta = extractMetadataFromRuns(
            runs = bylineRuns,
            menuArtistBrowseId = menuArtistBrowseId,
            explicitDuration = durationText
        )

        val thumb = renderer.obj("thumbnail")
            ?.extractBestThumbUrl()
            .orEmpty()

        val baseSong = Song(
            videoId = videoId,
            title = title,
            artist = meta.artistDisplay,
            album = meta.album,
            durationSeconds = meta.durationSeconds,
            thumbnailUrl = thumb,
            artistBrowseId = meta.artistBrowseId,
            artists = meta.artists,
            musicVideoType = mvType
        )
        return baseSong.copy(contentCategory = VideoContentClassifier.classify(baseSong))
    }

    private fun extractMusicVideoType(watchEndpoint: JsonObject?): MusicVideoType {
        val raw = watchEndpoint
            ?.obj("watchEndpointMusicSupportedConfigs")
            ?.obj("watchEndpointMusicConfig")
            ?.str("musicVideoType")
            ?: return MusicVideoType.UNKNOWN
        return when (raw) {
            "MUSIC_VIDEO_TYPE_ATV" -> MusicVideoType.ATV
            "MUSIC_VIDEO_TYPE_OMV" -> MusicVideoType.OMV
            "MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC" -> MusicVideoType.OFFICIAL_SOURCE_MUSIC
            "MUSIC_VIDEO_TYPE_UGC" -> MusicVideoType.UGC
            else -> MusicVideoType.UNKNOWN
        }
    }

    private fun extractAlbumPlaylistId(renderer: JsonObject): String? {
        val overlayEp = renderer.obj("thumbnailOverlay")
            ?.obj("musicItemThumbnailOverlayRenderer")
            ?.obj("content")
            ?.obj("musicPlayButtonRenderer")
            ?.obj("playNavigationEndpoint")
            ?: renderer.obj("overlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
        val directId = overlayEp?.obj("watchPlaylistEndpoint")?.str("playlistId")
            ?: overlayEp?.obj("watchEndpoint")?.str("playlistId")
        return directId?.takeIf { it.isNotBlank() }
    }

    private fun extractMenuArtistBrowseId(renderer: JsonObject): String? {
        val items = renderer.obj("menu")
            ?.obj("menuRenderer")
            ?.arr("items")
            ?: return null

        for (itemEl in items) {
            val nav = itemEl.asObj()
                ?.obj("menuNavigationItemRenderer")
                ?.obj("navigationEndpoint")
                ?.obj("browseEndpoint")
                ?: continue
            val browseId = nav.str("browseId")?.takeIf { it.isNotBlank() } ?: continue
            val pageType = nav.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
            if (pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId.startsWith("UC")) {
                return browseId
            }
        }
        return null
    }

    private fun extractMetadataFromRuns(
        runs: List<ParsedRun>,
        extraAlbumRuns: List<ParsedRun> = emptyList(),
        menuArtistBrowseId: String? = null,
        explicitDuration: String? = null
    ): ExtractedSongMeta {
        var duration = parseDurationToSeconds(explicitDuration)

        // Split runs into segments separated by bullet markers ("•" / "·")
        val segments = mutableListOf<List<ParsedRun>>()
        val current = mutableListOf<ParsedRun>()
        for (run in runs) {
            val trimmed = run.text.trim()
            if (trimmed == "•" || trimmed == "·") {
                if (current.isNotEmpty()) {
                    segments.add(current.toList())
                    current.clear()
                }
            } else {
                current.add(run)
            }
        }
        if (current.isNotEmpty()) {
            segments.add(current.toList())
        }

        val artistSegments = mutableListOf<List<ParsedRun>>()
        var albumText = ""
        val fallbackTextSegments = mutableListOf<List<ParsedRun>>()

        for (seg in segments) {
            val segText = seg.joinToString("") { it.text }.trim()
            if (segText.isEmpty()) continue
            val segLower = segText.lowercase()
            if (segLower in NON_ARTIST_SEGMENT_LABELS) continue
            if (DURATION_REGEX.matches(segText)) {
                if (duration == 0) duration = parseDurationToSeconds(segText)
                continue
            }
            if (STATS_REGEX.matches(segText)) continue
            if (YEAR_REGEX.matches(segText)) continue

            val hasArtistEndpoint = seg.any { it.isArtistEndpoint }
            val hasAlbumEndpoint = seg.any { it.isAlbumEndpoint }

            when {
                hasArtistEndpoint -> artistSegments.add(seg)
                hasAlbumEndpoint -> if (albumText.isEmpty()) albumText = segText
                else -> fallbackTextSegments.add(seg)
            }
        }

        // Resolve unlabeled segments: first non-endpoint segment becomes artist if no explicit artist segment was found
        var usedFallbackIdx = 0
        if (artistSegments.isEmpty() && fallbackTextSegments.isNotEmpty()) {
            artistSegments.add(fallbackTextSegments[0])
            usedFallbackIdx = 1
        }
        if (albumText.isEmpty() && usedFallbackIdx < fallbackTextSegments.size) {
            albumText = fallbackTextSegments[usedFallbackIdx].joinToString("") { it.text }.trim()
        }
        if (albumText.isEmpty() && extraAlbumRuns.isNotEmpty()) {
            val extraText = extraAlbumRuns.joinToString("") { it.text }.trim()
            if (extraText.isNotEmpty() &&
                !DURATION_REGEX.matches(extraText) &&
                !STATS_REGEX.matches(extraText) &&
                !YEAR_REGEX.matches(extraText)
            ) {
                albumText = extraText
            }
        }

        val parsedArtists = mutableListOf<ArtistRef>()
        val seenArtistNames = HashSet<String>()
        val displayBuilder = StringBuilder()

        for ((segIdx, seg) in artistSegments.withIndex()) {
            val segJoined = seg.joinToString("") { it.text }.trim()
            if (segJoined.isNotEmpty()) {
                if (displayBuilder.isNotEmpty()) displayBuilder.append(", ")
                displayBuilder.append(segJoined)
            }

            val endpointRuns = seg.filter { it.isArtistEndpoint && it.text.trim().isNotEmpty() }
            if (endpointRuns.isNotEmpty()) {
                // Collect explicit artist endpoint runs AND any unlinked non-connector artist runs in the same collaboration segment
                for (run in seg) {
                    val t = run.text.trim()
                    if (t.isEmpty() || t.lowercase() in CONNECTOR_TOKENS) continue
                    if (run.isArtistEndpoint || run.browseId == null) {
                        val subParts = if (run.isArtistEndpoint) {
                            listOf(t)
                        } else {
                            t.split(ARTIST_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
                        }
                        for (part in subParts) {
                            if (seenArtistNames.add(part.lowercase())) {
                                parsedArtists.add(ArtistRef(name = part, browseId = run.browseId))
                            }
                        }
                    }
                }
            } else {
                // Plain text segment without browseId links
                val splitParts = segJoined.split(ARTIST_SPLIT_REGEX)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it.lowercase() !in CONNECTOR_TOKENS }
                for ((partIdx, part) in splitParts.withIndex()) {
                    if (seenArtistNames.add(part.lowercase())) {
                        val bId = if (segIdx == 0 && partIdx == 0) menuArtistBrowseId else null
                        parsedArtists.add(ArtistRef(name = part, browseId = bId))
                    }
                }
            }
        }

        // Apply menuArtistBrowseId fallback if primary artist still lacks a browseId
        val finalArtists = if (parsedArtists.isNotEmpty() &&
            parsedArtists[0].browseId == null &&
            !menuArtistBrowseId.isNullOrBlank()
        ) {
            listOf(parsedArtists[0].copy(browseId = menuArtistBrowseId)) + parsedArtists.drop(1)
        } else {
            parsedArtists
        }

        val primaryBrowseId = finalArtists.firstNotNullOfOrNull { it.browseId } ?: menuArtistBrowseId
        val artistDisplay = displayBuilder.toString().trim().ifEmpty { "Unknown Artist" }

        return ExtractedSongMeta(
            artistDisplay = artistDisplay,
            artists = finalArtists,
            artistBrowseId = primaryBrowseId,
            album = albumText,
            durationSeconds = duration
        )
    }

    // Minimal zero-overhead Json helpers
    private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.extractBestThumbUrl(): String? =
        arr("thumbnails")
            ?.lastOrNull()
            ?.asObj()
            ?.str("url")

    private fun JsonObject.runsText(): String? {
        val runs = arr("runs") ?: return str("simpleText")
        val sb = StringBuilder()
        for (el in runs) {
            val t = el.asObj()?.str("text") ?: continue
            sb.append(t)
        }
        return sb.toString().ifEmpty { null }
    }

    private fun JsonObject.extractRuns(): List<ParsedRun> {
        val runs = arr("runs")
        if (runs == null) {
            val simple = str("simpleText")?.takeIf { it.isNotBlank() } ?: return emptyList()
            return listOf(ParsedRun(text = simple))
        }
        return runs.mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            val text = obj.str("text") ?: return@mapNotNull null
            val browseEp = obj.obj("navigationEndpoint")?.obj("browseEndpoint")
            val browseId = browseEp?.str("browseId")?.takeIf { it.isNotBlank() }
            val pageType = browseEp?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")
            ParsedRun(text = text, browseId = browseId, pageType = pageType)
        }
    }
}
