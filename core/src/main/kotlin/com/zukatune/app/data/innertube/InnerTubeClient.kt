package com.zukatune.app.data.innertube

import com.zukatune.app.data.auth.AuthSession
import com.zukatune.app.data.auth.SapisidAuth
import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.network.awaitResponse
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
import com.zukatune.app.model.NextResult
import com.zukatune.app.model.PlaybackTrackingUrls
import com.zukatune.app.model.RelatedContext
import com.zukatune.app.model.ReleaseType
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.SearchSuggestionsResult
import com.zukatune.app.model.Song
import com.zukatune.app.model.UnifiedSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Locale

data class PlayerClientProfile(
    val id: String,
    val clientName: String,
    val clientVersion: String,
    val clientNameHeader: String,
    val userAgent: String,
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val androidSdkVersion: Int? = null,
    val embedUrl: String? = null
)

class InnerTubeClient(
    private val httpClient: OkHttpClient = NetworkClient.okHttpClient,
    private val sessionProvider: () -> AuthSession? = { null },
    private val onInvalidDataSyncId: () -> Unit = {},
    private val onAuthExpired: () -> Unit = {}
) : PlaybackTrackingGateway {
    private data class PostOutcome(
        val statusCode: Int,
        val json: JsonObject?
    )
    @Volatile
    private var cachedVisitorData: String? = null

    private val hl: String
        get() = Locale.getDefault().language.ifBlank { "en" }

    private val gl: String
        get() = Locale.getDefault().country.ifBlank { "ID" }

    override val clientVersion: String
        get() = WEB_REMIX_VERSION

    override val languageCode: String
        get() = hl

    override val countryCode: String
        get() = gl

    suspend fun searchSongs(query: String): List<Song> =
        searchSongsOrNull(query) ?: emptyList()

    suspend fun searchVideos(query: String): List<Song> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val response = postWebRemix(
            endpointPath = "search?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("query", trimmed)
            put("params", SEARCH_VIDEOS_PARAMS)
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseSearchSongs(response)
    }

    suspend fun getSearchSuggestions(input: String): SearchSuggestionsResult = withContext(Dispatchers.IO) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return@withContext SearchSuggestionsResult()

        val response = postWebRemix(
            endpointPath = "music/get_search_suggestions?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("input", trimmed)
        } ?: return@withContext SearchSuggestionsResult(query = trimmed)

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseSearchSuggestions(response, typedInput = trimmed)
    }

    private suspend fun searchSongsOrNull(query: String): List<Song>? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val response = postWebRemix(
            endpointPath = "search?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("query", trimmed)
            put("params", SEARCH_SONGS_PARAMS)
        } ?: return@withContext null

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseSearchSongs(response)
    }

    suspend fun searchArtists(query: String): List<ArtistSummary> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val response = postWebRemix(
            endpointPath = "search?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("query", trimmed)
            put("params", SEARCH_ARTISTS_PARAMS)
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseSearchArtists(response)
    }

    suspend fun searchAlbums(query: String): List<ArtistAlbum> =
        searchAlbumsOrNull(query) ?: emptyList()

    private suspend fun searchAlbumsOrNull(query: String): List<ArtistAlbum>? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val response = postWebRemix(
            endpointPath = "search?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("query", trimmed)
            put("params", SEARCH_ALBUMS_PARAMS)
        } ?: return@withContext null

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseSearchAlbums(response)
    }

    suspend fun searchUnified(query: String): UnifiedSearchResult =
        searchUnifiedOrNull(query) ?: UnifiedSearchResult()

    suspend fun searchUnifiedOrNull(query: String): UnifiedSearchResult? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext UnifiedSearchResult()

        // Run unified, dedicated Songs (ATV), and dedicated Albums/Singles in parallel
        // so first paint has complete Songs, Artists, Albums, and Singles & EPs in 1 fast wave
        val (unifiedResponse, dedicatedSongs, dedicatedAlbums) = coroutineScope {
            val unifiedDeferred = async {
                postWebRemix(
                    endpointPath = "search?prettyPrint=false",
                    allowAnonymousFallback = true
                ) {
                    put("query", trimmed)
                }
            }
            val songsDeferred = async {
                runCatching { searchSongsOrNull(trimmed) }.getOrNull()
            }
            val albumsDeferred = async {
                runCatching { searchAlbumsOrNull(trimmed) }.getOrNull()
            }
            Triple(unifiedDeferred.await(), songsDeferred.await(), albumsDeferred.await())
        }

        if (unifiedResponse == null && dedicatedSongs == null && dedicatedAlbums == null) {
            return@withContext null
        }

        unifiedResponse?.let(InnerTubeParsers::extractVisitorData)?.let { cachedVisitorData = it }
        val base = unifiedResponse?.let(InnerTubeParsers::parseUnifiedSearch) ?: UnifiedSearchResult()
        val baseWithSongs = if (!dedicatedSongs.isNullOrEmpty()) {
            mergeSearchSongs(base, dedicatedSongs)
        } else {
            base
        }
        val mergedWave1 = if (!dedicatedAlbums.isNullOrEmpty()) {
            mergeUnifiedEnrichment(
                base = baseWithSongs,
                artistPage = null,
                searchedAlbums = dedicatedAlbums
            )
        } else {
            baseWithSongs
        }

        SearchResultRanker.rank(mergedWave1, trimmed)
    }

    /**
     * Optional non-blocking Phase 2 enrichment: fetches the top matched artist's discography
     * to backfill missing artist thumbnail, latest albums/singles, or top songs without blocking Wave 1 UI.
     */
    suspend fun enrichUnifiedSearchWithArtistDiscography(
        query: String,
        base: UnifiedSearchResult
    ): UnifiedSearchResult? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext null
        val topArtist = base.artists.firstOrNull { it.browseId?.startsWith("UC") == true }
            ?: return@withContext null

        val normQuery = trimmed.lowercase()
        val normArtist = topArtist.name.lowercase().trimStart('.', ' ')
        val artistMatchesQuery = normArtist.isNotEmpty() && (
            normQuery.contains(normArtist) ||
                normArtist.contains(normQuery)
            )
        val needsEnrichment = topArtist.thumbnailUrl.isBlank() ||
            (artistMatchesQuery && (base.albums.size < 3 || base.singlesAndEps.size < 3 || base.songs.size < 6))

        if (!needsEnrichment) return@withContext null

        val artistPage = runCatching {
            fetchBrowseArtistPage(topArtist.browseId!!, topArtist.name)
        }.getOrNull() ?: return@withContext null

        val enriched = mergeUnifiedEnrichment(
            base = base,
            artistPage = artistPage,
            searchedAlbums = emptyList()
        )
        SearchResultRanker.rank(enriched, trimmed)
    }

    private fun mergeSearchSongs(
        base: UnifiedSearchResult,
        dedicatedSongs: List<Song>
    ): UnifiedSearchResult {
        val seenIds = HashSet<String>(base.songs.size + dedicatedSongs.size)
        val merged = ArrayList<Song>(base.songs.size + dedicatedSongs.size)
        // Prioritize dedicated YT Music "Songs" (ATV) hits first so exact official tracks never get buried by MVs/clips
        for (song in dedicatedSongs) {
            if (song.videoId.isNotBlank() && seenIds.add(song.videoId)) {
                merged.add(song)
            }
        }
        // Keep additional unique songs discovered in unified search (e.g. non-ATV / video-only releases)
        for (song in base.songs) {
            if (song.videoId.isNotBlank() && seenIds.add(song.videoId)) {
                merged.add(song)
            }
        }
        return base.copy(songs = merged)
    }

    private fun mergeUnifiedEnrichment(
        base: UnifiedSearchResult,
        artistPage: ArtistPage?,
        searchedAlbums: List<ArtistAlbum>
    ): UnifiedSearchResult {
        val pageThumb = artistPage?.thumbnailUrl.orEmpty()
        val pageBrowseId = artistPage?.browseId
        val artists = if (pageThumb.isNotBlank()) {
            base.artists.mapIndexed { idx, summary ->
                val matchesTop = (pageBrowseId != null && summary.browseId == pageBrowseId) ||
                    (idx == 0 && summary.browseId?.startsWith("UC") == true)
                if (matchesTop && summary.thumbnailUrl.isBlank()) {
                    summary.copy(thumbnailUrl = pageThumb)
                } else {
                    summary
                }
            }
        } else {
            base.artists
        }

        val seenAlbumIds = HashSet<String>()
        val albums = mutableListOf<ArtistAlbum>()
        val singlesAndEps = mutableListOf<ArtistAlbum>()

        for (item in base.albums) {
            if (seenAlbumIds.add(item.browseId)) albums.add(item)
        }
        for (item in base.singlesAndEps) {
            if (seenAlbumIds.add(item.browseId)) singlesAndEps.add(item)
        }

        artistPage?.albums.orEmpty().forEach { item ->
            if (seenAlbumIds.add(item.browseId)) albums.add(item)
        }
        artistPage?.singles.orEmpty().forEach { item ->
            if (seenAlbumIds.add(item.browseId)) singlesAndEps.add(item)
        }
        searchedAlbums.forEach { item ->
            if (seenAlbumIds.add(item.browseId)) {
                if (item.releaseType == ReleaseType.ALBUM) {
                    albums.add(item)
                } else {
                    singlesAndEps.add(item)
                }
            }
        }

        val seenSongIds = HashSet<String>()
        val songs = mutableListOf<Song>()
        for (song in base.songs) {
            if (seenSongIds.add(song.videoId)) songs.add(song)
        }
        if (base.songs.size < 5 && artistPage != null) {
            for (song in artistPage.topSongs) {
                if (seenSongIds.add(song.videoId)) songs.add(song)
            }
        }

        return UnifiedSearchResult(
            artists = artists,
            songs = songs,
            albums = albums,
            singlesAndEps = singlesAndEps
        )
    }

    /**
     * 3-tier Artist lookup (`FR-2.4`):
     *  1. Direct `/browse(browseId)` if valid `UC...`
     *  2. `/search` Artists category to discover `UC...` -> `/browse(foundBrowseId)`
     *  3. Filtered `searchSongs(artistName)` fallback so ArtistScreen always renders songs
     */
    suspend fun getArtistPage(
        browseId: String?,
        artistName: String
    ): ArtistPage = withContext(Dispatchers.IO) {
        val cleanName = artistName.trim()
        val directId = browseId?.trim()?.takeIf { it.startsWith("UC") }

        // Tier 1: Direct /browse(browseId)
        if (directId != null) {
            val directPage = fetchBrowseArtistPage(directId, cleanName)
            if (directPage != null && directPage.hasContent()) {
                return@withContext directPage
            }
        }

        // Tier 2: /search Artists -> /browse(UC...)
        if (cleanName.isNotBlank()) {
            val artistHits = searchArtists(cleanName)
            val bestHit = artistHits.firstOrNull { hit ->
                !hit.browseId.isNullOrBlank() && hit.name.equals(cleanName, ignoreCase = true)
            } ?: artistHits.firstOrNull { !it.browseId.isNullOrBlank() }

            val discoveredId = bestHit?.browseId?.takeIf { it.startsWith("UC") && it != directId }
            if (discoveredId != null) {
                val searchedPage = fetchBrowseArtistPage(discoveredId, bestHit.name.ifBlank { cleanName })
                if (searchedPage != null && searchedPage.hasContent()) {
                    return@withContext searchedPage
                }
            }
        }

        // Tier 3: Filtered searchSongs fallback
        val officialHits = mutableListOf<Song>()
        val mvHits = mutableListOf<Song>()
        val liveHits = mutableListOf<Song>()
        if (cleanName.isNotBlank()) {
            val rawHits = searchSongs(cleanName)
            val artistMatched = rawHits.filter { song ->
                song.artist.contains(cleanName, ignoreCase = true) ||
                    song.resolvedArtists().any { it.name.equals(cleanName, ignoreCase = true) }
            }.ifEmpty { rawHits }

            for (song in artistMatched) {
                when (VideoContentClassifier.classify(song)) {
                    ContentCategory.GAME_ANIME_CLIP -> Unit
                    ContentCategory.MUSIC_VIDEO -> mvHits.add(song.copy(contentCategory = ContentCategory.MUSIC_VIDEO))
                    ContentCategory.LIVE_PERFORMANCE -> liveHits.add(song.copy(contentCategory = ContentCategory.LIVE_PERFORMANCE))
                    ContentCategory.OFFICIAL_TRACK -> officialHits.add(song.copy(contentCategory = ContentCategory.OFFICIAL_TRACK))
                }
            }
        }

        val cleanTop = VideoContentClassifier.filterAndDeduplicateOfficialTracks(officialHits, cleanName)
        val fallbackThumb = (cleanTop.firstOrNull() ?: mvHits.firstOrNull() ?: liveHits.firstOrNull())?.thumbnailUrl.orEmpty()
        ArtistPage(
            browseId = directId,
            name = cleanName.ifBlank { "Artis" },
            thumbnailUrl = fallbackThumb,
            topSongs = cleanTop,
            musicVideos = mvHits.distinctBy { it.videoId },
            livePerformances = liveHits.distinctBy { it.videoId }
        )
    }

    private suspend fun fetchBrowseArtistPage(browseId: String, fallbackName: String): ArtistPage? {
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", browseId)
        } ?: return null

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        val basePage = InnerTubeParsers.parseArtistPage(response, fallbackBrowseId = browseId, fallbackName = fallbackName)

        val allSongsBrowseId = basePage.allSongsBrowseId
        if (allSongsBrowseId.isNullOrBlank() || basePage.topSongs.size >= 15) {
            return basePage
        }

        val expandedRaw = runCatching {
            getBrowseSongsWithParams(browseId = allSongsBrowseId, params = basePage.allSongsParams)
        }.getOrDefault(emptyList())
        if (expandedRaw.isEmpty()) {
            return basePage
        }

        val officialCatalog = mutableListOf<Song>().apply { addAll(basePage.topSongs) }
        val extraMvs = LinkedHashMap<String, Song>().apply {
            basePage.musicVideos.forEach { put(it.videoId, it) }
        }
        val extraLives = LinkedHashMap<String, Song>().apply {
            basePage.livePerformances.forEach { put(it.videoId, it) }
        }

        for (raw in expandedRaw) {
            val enriched = enrichExpandedArtistSong(raw, basePage.name, browseId)
            val category = VideoContentClassifier.classify(enriched)
            when (category) {
                ContentCategory.GAME_ANIME_CLIP -> Unit
                ContentCategory.MUSIC_VIDEO -> extraMvs.putIfAbsent(enriched.videoId, enriched.copy(contentCategory = category))
                ContentCategory.LIVE_PERFORMANCE -> extraLives.putIfAbsent(enriched.videoId, enriched.copy(contentCategory = category))
                ContentCategory.OFFICIAL_TRACK -> officialCatalog.add(enriched.copy(contentCategory = category))
            }
        }

        return basePage.copy(
            topSongs = VideoContentClassifier.filterAndDeduplicateOfficialTracks(officialCatalog, basePage.name),
            musicVideos = extraMvs.values.toList(),
            livePerformances = extraLives.values.toList()
        )
    }

    private fun enrichExpandedArtistSong(song: Song, artistName: String, browseId: String?): Song {
        val cleanArtist = if (song.artist.isBlank() || song.artist.equals("Unknown Artist", ignoreCase = true)) {
            artistName
        } else {
            song.artist
        }
        val cleanBrowse = song.artistBrowseId ?: browseId
        val cleanList = song.artists.ifEmpty {
            if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
                listOf(ArtistRef(cleanArtist, cleanBrowse))
            } else {
                emptyList()
            }
        }
        return song.copy(artist = cleanArtist, artistBrowseId = cleanBrowse, artists = cleanList)
    }

    private fun ArtistPage.hasContent(): Boolean =
        topSongs.isNotEmpty() || musicVideos.isNotEmpty() || livePerformances.isNotEmpty() ||
            albums.isNotEmpty() || singles.isNotEmpty() || relatedArtists.isNotEmpty()

    suspend fun getHomeQuickPicks(): List<Song> = withContext(Dispatchers.IO) {
        val homeSongs = fetchBrowseSongs("FEmusic_home")
        if (homeSongs.size >= 5) {
            return@withContext homeSongs
        }
        // Anonymous FEmusic_home sometimes serves only playlist carousels; merge FEmusic_explore Trending songs.
        val exploreSongs = fetchBrowseSongs("FEmusic_explore")
        if (homeSongs.isEmpty()) return@withContext exploreSongs

        val seen = HashSet<String>(homeSongs.size + exploreSongs.size)
        buildList {
            for (s in homeSongs) if (seen.add(s.videoId)) add(s)
            for (s in exploreSongs) if (seen.add(s.videoId)) add(s)
        }
    }

    suspend fun getHomeFeed(): HomeFeedData = withContext(Dispatchers.IO) {
        val homeResp = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", "FEmusic_home")
        }
        homeResp?.let(InnerTubeParsers::extractVisitorData)?.let { cachedVisitorData = it }
        var current = homeResp?.let(InnerTubeParsers::parseHomeFeed) ?: HomeFeedData()

        // Load one initial continuation page when home returns only 1-2 shelves initially
        val page1Token = current.continuationToken
        if (page1Token != null && current.shelves.size < 6) {
            val page2Resp = postWebRemix(
                endpointPath = "browse?prettyPrint=false",
                allowAnonymousFallback = true
            ) {
                put("continuation", page1Token)
            }
            page2Resp?.let(InnerTubeParsers::extractVisitorData)?.let { cachedVisitorData = it }
            val page2 = page2Resp?.let(InnerTubeParsers::parseHomeFeed)
            if (page2 != null) {
                current = mergeHomeFeeds(current, page2, preferSecondaryToken = true)
            }
        }

        val needsExplore = current.quickPicks.size < 6 ||
            current.todayRecommendations.size < 4 ||
            current.albums.size < 4 ||
            current.communityPlaylists.isEmpty()

        val merged = if (needsExplore) {
            val exploreResp = postWebRemix(
                endpointPath = "browse?prettyPrint=false",
                allowAnonymousFallback = true
            ) {
                put("browseId", "FEmusic_explore")
            }
            exploreResp?.let(InnerTubeParsers::extractVisitorData)?.let { cachedVisitorData = it }
            val explore = exploreResp?.let(InnerTubeParsers::parseHomeFeed) ?: HomeFeedData()
            mergeHomeFeeds(current, explore, preferSecondaryToken = false)
        } else {
            current
        }

        enrichHomeFeedCommunityPreviews(merged)
    }

    suspend fun getHomeFeedContinuation(continuationToken: String): HomeFeedData = withContext(Dispatchers.IO) {
        if (continuationToken.isBlank()) return@withContext HomeFeedData()
        val resp = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("continuation", continuationToken)
        } ?: return@withContext HomeFeedData()
        InnerTubeParsers.extractVisitorData(resp)?.let { cachedVisitorData = it }
        val parsed = InnerTubeParsers.parseHomeFeed(resp)
        enrichHomeFeedCommunityPreviews(parsed)
    }

    private suspend fun enrichHomeFeedCommunityPreviews(feed: HomeFeedData): HomeFeedData {
        if (feed.communityPlaylists.isEmpty()) return feed
        val enrichedPlaylists = enrichCommunityPlaylistPreviews(feed.communityPlaylists)
        val previewByBrowseId = enrichedPlaylists
            .filter { it.previewSongs.isNotEmpty() }
            .associateBy { it.browseId }
        if (previewByBrowseId.isEmpty()) {
            return feed.copy(communityPlaylists = enrichedPlaylists)
        }
        val enrichedShelves = feed.shelves.map { shelf ->
            val hasPlaylists = shelf.items.any { it is HomeShelfItem.PlaylistItem }
            if (!hasPlaylists) {
                shelf
            } else {
                shelf.copy(
                    items = shelf.items.map { item ->
                        if (item is HomeShelfItem.PlaylistItem) {
                            val updated = previewByBrowseId[item.playlist.browseId]
                            if (updated != null) HomeShelfItem.PlaylistItem(updated) else item
                        } else {
                            item
                        }
                    }
                )
            }
        }
        return feed.copy(
            communityPlaylists = enrichedPlaylists,
            shelves = enrichedShelves
        )
    }

    fun mergeHomeFeeds(
        primary: HomeFeedData,
        fallback: HomeFeedData,
        preferSecondaryToken: Boolean = true
    ): HomeFeedData {
        fun <T, K> mergeUnique(first: List<T>, second: List<T>, keyFn: (T) -> K): List<T> {
            val seen = HashSet<K>(first.size + second.size)
            return buildList {
                for (item in first) if (seen.add(keyFn(item))) add(item)
                for (item in second) if (seen.add(keyFn(item))) add(item)
            }
        }
        val mergedShelves = mergeUnique(primary.shelves, fallback.shelves) { shelf ->
            val titleKey = shelf.title.trim().lowercase()
            if (titleKey.isNotEmpty()) "${shelf.layout.name}:$titleKey" else shelf.id
        }
        val nextToken = if (preferSecondaryToken) {
            fallback.continuationToken ?: primary.continuationToken
        } else {
            primary.continuationToken ?: fallback.continuationToken
        }
        return HomeFeedData(
            quickPicks = mergeUnique(primary.quickPicks, fallback.quickPicks) { it.videoId },
            todayRecommendations = mergeUnique(primary.todayRecommendations, fallback.todayRecommendations) { it.videoId },
            artists = mergeUnique(primary.artists, fallback.artists) { it.browseId ?: it.name.lowercase() },
            albums = mergeUnique(primary.albums, fallback.albums) { it.browseId },
            eps = mergeUnique(primary.eps, fallback.eps) { it.browseId },
            communityPlaylists = mergeUnique(primary.communityPlaylists, fallback.communityPlaylists) { it.browseId },
            shelves = mergedShelves,
            continuationToken = nextToken
        )
    }

    private suspend fun enrichCommunityPlaylistPreviews(
        playlists: List<CommunityPlaylistItem>
    ): List<CommunityPlaylistItem> = supervisorScope {
        val semaphore = Semaphore(COMMUNITY_PREVIEW_CONCURRENCY)
        val targets = playlists.take(MAX_COMMUNITY_PREVIEW_ITEMS)
        val previewsById = targets.map { item ->
            async {
                if (item.previewSongs.isNotEmpty()) {
                    item.browseId to item.previewSongs
                } else {
                    val tracks = semaphore.withPermit {
                        runCatching { getPlaylistSongs(item.browseId, maxPages = 1).take(3) }.getOrDefault(emptyList())
                    }
                    item.browseId to tracks
                }
            }
        }.awaitAll().toMap()

        playlists.map { item ->
            val preview = previewsById[item.browseId]
            if (!preview.isNullOrEmpty()) item.copy(previewSongs = preview) else item
        }
    }

    suspend fun getLikedAlbums(): List<ArtistAlbum> = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext emptyList()
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("browseId", "FEmusic_liked_albums")
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseLikedAlbums(response)
    }

    suspend fun getAccountInfo(): AccountInfo? = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext null
        val response = postWebRemix(
            endpointPath = "account/account_menu?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("deviceTheme", "DEVICE_THEME_SUPPORTED")
            put("userInterfaceTheme", "USER_INTERFACE_THEME_DARK")
        } ?: return@withContext null

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseAccountInfo(response)
    }

    suspend fun getLikedSongs(): List<Song> = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext emptyList()
        val likedFromLm = getPlaylistSongs("VLLM")
        if (likedFromLm.isNotEmpty()) return@withContext likedFromLm
        getPlaylistSongs("FEmusic_liked_videos")
    }

    suspend fun getLibraryPlaylists(): List<RemotePlaylist> = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext emptyList()
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("browseId", "FEmusic_liked_playlists")
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseLibraryPlaylists(response)
    }

    suspend fun getListeningHistory(): List<Song> = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext emptyList()
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("browseId", "FEmusic_history")
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseHistorySongs(response)
    }

    override suspend fun fetchAuthenticatedPlaybackTracking(
        videoId: String,
        cpn: String
    ): PlaybackTrackingUrls? = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext null
        if (videoId.isBlank() || cpn.isBlank()) return@withContext null
        val response = postWebRemix(
            endpointPath = "player?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("videoId", videoId)
            put("cpn", cpn)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        } ?: return@withContext null

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parsePlaybackTracking(response)
    }

    override suspend fun sendAuthenticatedPlaybackPing(
        url: String,
        params: Map<String, String>
    ): Int = withContext(Dispatchers.IO) {
        val session = sessionProvider()?.takeIf { it.isLoggedIn } ?: return@withContext -1
        val parsed = url.toHttpUrlOrNull() ?: return@withContext -1
        if (parsed.scheme != "https" || !isAllowedAuthHost(parsed.host)) {
            return@withContext -1
        }
        val urlBuilder = parsed.newBuilder()
        params.forEach { (k, v) -> urlBuilder.setQueryParameter(k, v) }
        val finalUrl = urlBuilder.build()

        val firstCode = getStatus(finalUrl, webRemixHeaders(authenticated = true, includeDataSyncId = true))
        if (firstCode in 200..299) return@withContext firstCode

        if (firstCode in setOf(400, 401, 403) && !session.dataSyncId.isNullOrBlank()) {
            val retryCode = getStatus(finalUrl, webRemixHeaders(authenticated = true, includeDataSyncId = false))
            if (retryCode in 200..299) {
                onInvalidDataSyncId()
                return@withContext retryCode
            }
            if (retryCode in setOf(401, 403)) {
                onAuthExpired()
            }
            return@withContext retryCode
        }

        if (firstCode in setOf(401, 403)) {
            onAuthExpired()
        }
        firstCode
    }

    suspend fun getBrowseSongsWithParams(browseId: String, params: String? = null): List<Song> = withContext(Dispatchers.IO) {
        if (browseId.isBlank()) return@withContext emptyList()
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", browseId)
            if (!params.isNullOrBlank()) {
                put("params", params)
            }
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        paginatePlaylistBrowse(
            firstResponse = response,
            allowAnonymousFallback = true,
            maxPages = MAX_CATALOG_PAGES,
            maxTracks = MAX_PLAYLIST_TRACKS
        )
    }

    suspend fun getPlaylistSongs(browseId: String, maxPages: Int = MAX_PLAYLIST_PAGES): List<Song> = withContext(Dispatchers.IO) {
        val isPrivateLibrary = browseId == "VLLM" || browseId == "FEmusic_liked_videos"
        val allowAnon = !isPrivateLibrary
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = allowAnon
        ) {
            put("browseId", browseId)
        } ?: return@withContext emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        paginatePlaylistBrowse(
            firstResponse = response,
            allowAnonymousFallback = allowAnon,
            maxPages = maxPages.coerceAtLeast(1),
            maxTracks = MAX_PLAYLIST_TRACKS
        )
    }

    private suspend fun paginatePlaylistBrowse(
        firstResponse: JsonObject,
        allowAnonymousFallback: Boolean,
        maxPages: Int,
        maxTracks: Int
    ): List<Song> {
        val (firstSongs, firstToken) = InnerTubeParsers.parsePlaylistPage(firstResponse)
        val result = ArrayList<Song>(firstSongs.size)
        val seenIds = HashSet<String>(firstSongs.size * 2)
        for (song in firstSongs) {
            if (seenIds.add(song.videoId)) {
                result.add(song)
            }
        }
        var nextToken = firstToken
        val usedTokens = HashSet<String>()
        var page = 1
        while (!nextToken.isNullOrBlank() &&
            page < maxPages &&
            result.size < maxTracks &&
            usedTokens.add(nextToken)
        ) {
            val contResp = postWebRemix(
                endpointPath = "browse?prettyPrint=false",
                allowAnonymousFallback = allowAnonymousFallback
            ) {
                put("continuation", nextToken)
            } ?: break
            InnerTubeParsers.extractVisitorData(contResp)?.let { cachedVisitorData = it }
            val (pageSongs, pageNextToken) = InnerTubeParsers.parsePlaylistPage(contResp)
            var addedCount = 0
            for (song in pageSongs) {
                if (result.size >= maxTracks) break
                if (seenIds.add(song.videoId)) {
                    result.add(song)
                    addedCount++
                }
            }
            if (addedCount == 0) break
            nextToken = pageNextToken
            page++
        }
        return result
    }

    suspend fun getAlbumTracksAndPlaylistId(browseId: String): AlbumTracksResult = withContext(Dispatchers.IO) {
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", browseId)
        } ?: return@withContext AlbumTracksResult(emptyList(), null)

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseAlbumTracksAndPlaylistId(response)
    }

    suspend fun getRelatedContext(relatedBrowseId: String): RelatedContext = withContext(Dispatchers.IO) {
        if (relatedBrowseId.isBlank()) return@withContext RelatedContext()
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", relatedBrowseId)
        } ?: return@withContext RelatedContext()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseRelatedContext(response)
    }

    suspend fun setLikeStatus(videoId: String, liked: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null || videoId.isBlank()) return@withContext false
        val endpoint = if (liked) "like/like" else "like/removelike"
        postWebRemix(
            endpointPath = "$endpoint?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            putJsonObject("target") {
                put("videoId", videoId)
            }
        } != null
    }

    suspend fun createPlaylist(
        title: String,
        videoIds: List<String>,
        privacyStatus: String = "PRIVATE"
    ): String? = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null || title.isBlank()) return@withContext null
        val cleanIds = videoIds.filter { it.isNotBlank() }.distinct()
        val firstChunk = cleanIds.take(100)
        val response = postWebRemix(
            endpointPath = "playlist/create?prettyPrint=false",
            allowAnonymousFallback = false
        ) {
            put("title", title.trim())
            put("privacyStatus", privacyStatus)
            if (firstChunk.isNotEmpty()) {
                putJsonArray("videoIds") {
                    firstChunk.forEach { add(it) }
                }
            }
        } ?: return@withContext null

        val playlistId = response["playlistId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val remaining = cleanIds.drop(firstChunk.size)
        if (remaining.isNotEmpty()) {
            addSongsToPlaylist(playlistId, remaining)
        }
        playlistId
    }

    suspend fun addSongsToPlaylist(playlistId: String, videoIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (sessionProvider()?.takeIf { it.isLoggedIn } == null) return@withContext false
        val rawId = playlistId.removePrefix("VL").trim()
        val cleanIds = videoIds.filter { it.isNotBlank() }.distinct()
        if (rawId.isBlank() || cleanIds.isEmpty()) return@withContext false

        for (chunk in cleanIds.chunked(50)) {
            val response = postWebRemix(
                endpointPath = "browse/edit_playlist?prettyPrint=false",
                allowAnonymousFallback = false
            ) {
                put("playlistId", rawId)
                putJsonArray("actions") {
                    chunk.forEach { vid ->
                        addJsonObject {
                            put("action", "ACTION_ADD_VIDEO")
                            put("addedVideoId", vid)
                        }
                    }
                }
            } ?: return@withContext false
            if (response.containsKey("error")) return@withContext false
        }
        true
    }

    private suspend fun fetchBrowseSongs(browseId: String): List<Song> {
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", browseId)
        } ?: return emptyList()

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        return InnerTubeParsers.parseHomeQuickPicks(response)
    }

    suspend fun getNextQueueAndLyricsId(
        videoId: String,
        includeRadio: Boolean = true,
        playlistIdOverride: String? = null,
        continuationToken: String? = null,
        paramsOverride: String? = null
    ): NextResult = withContext(Dispatchers.IO) {
        val response = postWebRemix(
            endpointPath = "next?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            if (!continuationToken.isNullOrBlank()) {
                put("continuation", continuationToken)
            } else {
                put("videoId", videoId)
                if (!paramsOverride.isNullOrBlank()) {
                    put("params", paramsOverride)
                }
                if (includeRadio) {
                    val pl = playlistIdOverride?.takeIf { it.isNotBlank() } ?: "RDAMVM$videoId"
                    put("playlistId", pl)
                    put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
                }
            }
            put("isAudioOnly", true)
            put("enablePersistentPlaylistPanel", true)
        } ?: return@withContext NextResult(emptyList(), null)

        InnerTubeParsers.extractVisitorData(response)?.let { cachedVisitorData = it }
        InnerTubeParsers.parseNextResult(response)
    }

    suspend fun getYouTubeLyrics(browseId: String): Pair<String, String?>? = withContext(Dispatchers.IO) {
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", browseId)
        } ?: return@withContext null

        InnerTubeParsers.parseYouTubeLyrics(response)
    }

    suspend fun ensureVisitorData(): String? = withContext(Dispatchers.IO) {
        cachedVisitorData?.let { return@withContext it }
        sessionProvider()?.visitorData?.takeIf { it.isNotBlank() }?.let {
            cachedVisitorData = it
            return@withContext it
        }
        val response = postWebRemix(
            endpointPath = "browse?prettyPrint=false",
            allowAnonymousFallback = true
        ) {
            put("browseId", "FEmusic_home")
        }
        val vd = response?.let(InnerTubeParsers::extractVisitorData)
        if (!vd.isNullOrBlank()) {
            cachedVisitorData = vd
        }
        vd
    }

    /**
     * Player endpoint intentionally stays unauthenticated for ANDROID_VR / IOS direct audio URLs
     * (ANDROID_VR rejects cookies with LOGIN_REQUIRED).
     */
    suspend fun fetchPlayerResponse(
        videoId: String,
        profile: PlayerClientProfile
    ): JsonObject? = withContext(Dispatchers.IO) {
        val visitorData = cachedVisitorData ?: ensureVisitorData()
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", profile.clientName)
                    put("clientVersion", profile.clientVersion)
                    put("hl", "en")
                    put("gl", gl)
                    visitorData?.let { put("visitorData", it) }
                    profile.deviceMake?.let { put("deviceMake", it) }
                    profile.deviceModel?.let { put("deviceModel", it) }
                    profile.osName?.let { put("osName", it) }
                    profile.osVersion?.let { put("osVersion", it) }
                    profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
                }
                profile.embedUrl?.let { embed ->
                    putJsonObject("thirdParty") {
                        put("embedUrl", embed)
                    }
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }

        val headers = mutableMapOf(
            "User-Agent" to profile.userAgent,
            "X-YouTube-Client-Name" to profile.clientNameHeader,
            "X-YouTube-Client-Version" to profile.clientVersion
        )
        visitorData?.let { headers["X-Goog-Visitor-Id"] = it }

        postJson(
            url = "$YOUTUBEI_API_URL/player?prettyPrint=false",
            body = payload,
            headers = headers
        )
    }

    private suspend fun postWebRemix(
        endpointPath: String,
        allowAnonymousFallback: Boolean,
        buildBody: JsonObjectBuilder.() -> Unit
    ): JsonObject? {
        val url = "$YTM_BASE_URL/$endpointPath"
        val session = sessionProvider()?.takeIf { it.isLoggedIn }

        if (session == null) {
            val payload = buildJsonObject {
                put("context", buildWebRemixContext(authenticated = false, includeDataSyncId = false))
                buildBody()
            }
            val outcome = postJsonWithStatus(
                url = url,
                body = payload,
                headers = webRemixHeaders(authenticated = false, includeDataSyncId = false)
            )
            if (outcome.json != null) return outcome.json
            if (allowAnonymousFallback && (outcome.statusCode == -1 || outcome.statusCode == 400 || outcome.statusCode in 500..599)) {
                if (outcome.statusCode == 400) cachedVisitorData = null
                delay(220L)
                val retryPayload = buildJsonObject {
                    put("context", buildWebRemixContext(authenticated = false, includeDataSyncId = false))
                    buildBody()
                }
                return postJsonWithStatus(
                    url = url,
                    body = retryPayload,
                    headers = webRemixHeaders(authenticated = false, includeDataSyncId = false)
                ).json
            }
            return null
        }

        val firstPayload = buildJsonObject {
            put("context", buildWebRemixContext(authenticated = true, includeDataSyncId = true))
            buildBody()
        }
        val first = postJsonWithStatus(
            url = url,
            body = firstPayload,
            headers = webRemixHeaders(authenticated = true, includeDataSyncId = true)
        )
        if (first.json != null) return first.json

        if (allowAnonymousFallback && (first.statusCode == -1 || first.statusCode in 500..599)) {
            delay(220L)
            val transientRetry = postJsonWithStatus(
                url = url,
                body = firstPayload,
                headers = webRemixHeaders(authenticated = true, includeDataSyncId = true)
            )
            if (transientRetry.json != null) return transientRetry.json
        }

        val authRejected = first.statusCode in setOf(400, 401, 403)
        if (authRejected && !session.dataSyncId.isNullOrBlank()) {
            val noPagePayload = buildJsonObject {
                put("context", buildWebRemixContext(authenticated = true, includeDataSyncId = false))
                buildBody()
            }
            val retried = postJsonWithStatus(
                url = url,
                body = noPagePayload,
                headers = webRemixHeaders(authenticated = true, includeDataSyncId = false)
            )
            if (retried.json != null) {
                onInvalidDataSyncId()
                return retried.json
            }
            if (allowAnonymousFallback && retried.statusCode in setOf(400, 401, 403)) {
                val anonPayload = buildJsonObject {
                    put("context", buildWebRemixContext(authenticated = false, includeDataSyncId = false))
                    buildBody()
                }
                return postJsonWithStatus(
                    url = url,
                    body = anonPayload,
                    headers = webRemixHeaders(authenticated = false, includeDataSyncId = false)
                ).json
            }
            if (!allowAnonymousFallback && retried.statusCode in setOf(401, 403)) {
                onAuthExpired()
            }
            return null
        }

        if (allowAnonymousFallback && authRejected) {
            val anonPayload = buildJsonObject {
                put("context", buildWebRemixContext(authenticated = false, includeDataSyncId = false))
                buildBody()
            }
            return postJsonWithStatus(
                url = url,
                body = anonPayload,
                headers = webRemixHeaders(authenticated = false, includeDataSyncId = false)
            ).json
        }
        if (!allowAnonymousFallback && first.statusCode in setOf(401, 403)) {
            onAuthExpired()
        }
        return null
    }

    private fun buildWebRemixContext(
        authenticated: Boolean = true,
        includeDataSyncId: Boolean = true
    ): JsonObject {
        val session = if (authenticated) sessionProvider()?.takeIf { it.isLoggedIn } else null
        val visitor = cachedVisitorData ?: session?.visitorData
        return buildJsonObject {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", WEB_REMIX_VERSION)
                put("hl", hl)
                put("gl", gl)
                visitor?.let { put("visitorData", it) }
            }
            val delegated = if (includeDataSyncId) session?.dataSyncId else null
            if (!delegated.isNullOrBlank()) {
                putJsonObject("user") {
                    put("onBehalfOfUser", delegated)
                }
            }
        }
    }

    private fun webRemixHeaders(
        authenticated: Boolean = true,
        includeDataSyncId: Boolean = true
    ): Map<String, String> = buildMap {
        put("Origin", SapisidAuth.YTM_ORIGIN)
        put("Referer", "${SapisidAuth.YTM_ORIGIN}/")
        put("User-Agent", WEB_USER_AGENT)
        put("X-YouTube-Client-Name", "67")
        put("X-YouTube-Client-Version", WEB_REMIX_VERSION)

        val session = if (authenticated) sessionProvider()?.takeIf { it.isLoggedIn } else null
        val visitor = cachedVisitorData ?: session?.visitorData
        visitor?.let { put("X-Goog-Visitor-Id", it) }

        if (session != null) {
            put("Cookie", session.cookie)
            put("X-Origin", SapisidAuth.YTM_ORIGIN)
            put("X-Goog-AuthUser", "0")
            SapisidAuth.buildAuthorizationHeader(session.cookie)?.let { auth ->
                put("Authorization", auth)
            }
            if (includeDataSyncId) {
                session.dataSyncId?.takeIf { it.isNotBlank() }?.let { pageId ->
                    put("X-Goog-PageId", pageId)
                }
            }
        }
    }

    private suspend fun getStatus(
        url: HttpUrl,
        headers: Map<String, String>
    ): Int {
        return try {
            val reqBuilder = Request.Builder()
                .url(url)
                .get()
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

            httpClient.newCall(reqBuilder.build()).awaitResponse().use { resp ->
                resp.code
            }
        } catch (_: IOException) {
            -1
        } catch (_: Exception) {
            -1
        }
    }

    private suspend fun postJson(
        url: String,
        body: JsonObject,
        headers: Map<String, String>
    ): JsonObject? = postJsonWithStatus(url, body, headers).json

    private suspend fun postJsonWithStatus(
        url: String,
        body: JsonObject,
        headers: Map<String, String>
    ): PostOutcome {
        return try {
            val requestBody = body.toString().toRequestBody(JSON_MEDIA_TYPE)
            val reqBuilder = Request.Builder()
                .url(url)
                .post(requestBody)
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

            httpClient.newCall(reqBuilder.build()).awaitResponse().use { resp ->
                if (!resp.isSuccessful) {
                    return PostOutcome(resp.code, null)
                }
                val raw = resp.body?.string() ?: return PostOutcome(resp.code, null)
                PostOutcome(resp.code, NetworkClient.json.parseToJsonElement(raw) as? JsonObject)
            }
        } catch (_: IOException) {
            PostOutcome(-1, null)
        } catch (_: Exception) {
            PostOutcome(-1, null)
        }
    }

    companion object {
        private const val YTM_BASE_URL = "https://music.youtube.com/youtubei/v1"
        private const val YOUTUBEI_API_URL = "https://youtubei.googleapis.com/youtubei/v1"
        private const val WEB_REMIX_VERSION = "1.20250310.01.00"
        private const val COMMUNITY_PREVIEW_CONCURRENCY = 3
        private const val MAX_COMMUNITY_PREVIEW_ITEMS = 6
        private const val MAX_PLAYLIST_PAGES = 8
        private const val MAX_CATALOG_PAGES = 4
        private const val MAX_PLAYLIST_TRACKS = 500
        private const val SEARCH_SONGS_PARAMS = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="
        private const val SEARCH_VIDEOS_PARAMS = "EgWKAQIQAWoKEAkQBRAKEAMQBA=="
        private const val SEARCH_ARTISTS_PARAMS = "EgWKAQIgAWoKEAkQBRAKEAMQBA=="
        private const val SEARCH_ALBUMS_PARAMS = "EgWKAQIYAWoKEAkQBRAKEAMQBA=="
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun isAllowedAuthHost(host: String): Boolean {
            val normalized = host.trim().lowercase(Locale.US)
            return normalized == "youtube.com" || normalized.endsWith(".youtube.com")
        }

        val CLIENT_VISIONOS = PlayerClientProfile(
            id = "VISIONOS",
            clientName = "VISIONOS",
            clientVersion = "0.1",
            clientNameHeader = "101",
            userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
            deviceMake = "Apple",
            deviceModel = "RealityDevice14,1",
            osName = "visionOS",
            osVersion = "1.3.21O771"
        )

        val CLIENT_ANDROID_VR = PlayerClientProfile(
            id = "ANDROID_VR",
            clientName = "ANDROID_VR",
            clientVersion = "1.65.10",
            clientNameHeader = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            androidSdkVersion = 32
        )

        val CLIENT_IOS = PlayerClientProfile(
            id = "IOS",
            clientName = "IOS",
            clientVersion = "20.10.4",
            clientNameHeader = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82"
        )

        val CLIENT_TV_EMBEDDED = PlayerClientProfile(
            id = "TVHTML5_SIMPLY_EMBEDDED",
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientVersion = "2.0",
            clientNameHeader = "85",
            userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            embedUrl = "https://www.youtube.com/"
        )
    }
}
