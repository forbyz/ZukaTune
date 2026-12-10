package com.zukatune.app.data.spotify

import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.network.awaitResponse
import com.zukatune.app.model.SpotifyAccountInfo
import com.zukatune.app.model.SpotifyAlbum
import com.zukatune.app.model.SpotifyArtistItem
import com.zukatune.app.model.SpotifyHomeFeed
import com.zukatune.app.model.SpotifyHomeItem
import com.zukatune.app.model.SpotifyHomeSection
import com.zukatune.app.model.SpotifyPlaylist
import com.zukatune.app.model.SpotifyTimeRange
import com.zukatune.app.model.SpotifyTrack
import java.net.URLEncoder
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class SpotifyApiClient(
    private val authClient: SpotifyAuthClient,
    private val hashStore: SpotifyHashStore = SpotifyHashStore(),
    private val httpClient: OkHttpClient = NetworkClient.okHttpClient,
    private val credentialsProvider: () -> Pair<String, String>?
) {
    suspend fun getProfile(): SpotifyAccountInfo {
        runCatching {
            val gql = graphqlPost("profileAttributes")
            val profile = gql.obj("data")?.obj("me")?.obj("profile")
            if (profile != null) {
                val uri = profile.str("uri").orEmpty()
                val avatar = pickBestImageUrl(profile.obj("avatar")?.arr("sources"))
                return SpotifyAccountInfo(
                    id = uri.substringAfterLast(":"),
                    displayName = profile.str("name").orEmpty().ifBlank { "Pengguna Spotify" },
                    avatarUrl = avatar
                )
            }
        }
        val rest = restGet("me")
        return SpotifyAccountInfo(
            id = rest.str("id").orEmpty(),
            displayName = rest.str("display_name").orEmpty().ifBlank { "Pengguna Spotify" },
            email = rest.str("email").orEmpty(),
            avatarUrl = pickBestImageUrl(rest.arr("images"))
        )
    }

    suspend fun getHomeFeed(
        sectionItemsLimit: Int = 15,
        facet: String = ""
    ): SpotifyHomeFeed {
        val spT = resolveSpT()
        val timeZone = runCatching { TimeZone.getDefault().id }.getOrNull().orEmpty().ifBlank { "UTC" }
        val fullVars = buildJsonObject {
            put("timeZone", timeZone)
            put("sp_t", spT)
            put("facet", facet)
            put("sectionItemsLimit", sectionItemsLimit)
            put("homeEndUserIntegration", "INTEGRATION_WEB_PLAYER")
            put("includeHomeChapterVideoCards", false)
            put("includeEpisodeContentRatingsV2", true)
        }
        val resp = try {
            graphqlPost("home", fullVars, spT = spT)
        } catch (e: SpotifyAuthException) {
            if (e.statusCode == 400) {
                val minimalVars = buildJsonObject {
                    put("timeZone", timeZone)
                    put("sp_t", spT)
                    put("facet", facet)
                    put("sectionItemsLimit", sectionItemsLimit)
                }
                graphqlPost("home", minimalVars, spT = spT)
            } else {
                throw e
            }
        }
        return parseHomeFeedJson(resp)
    }

    suspend fun getWhatsNewReleases(limit: Int = 20): List<SpotifyAlbum> {
        val vars = buildJsonObject {
            put("offset", 0)
            put("limit", limit.coerceIn(1, 50))
            put("onlyUnPlayedItems", false)
            putJsonArray("includedContentTypes") {
                add("ALBUM")
            }
        }
        val resp = graphqlPost("queryWhatsNewFeed", vars)
        return parseWhatsNewReleasesJson(resp)
    }

    suspend fun getSavedTracks(limit: Int = 50, offset: Int = 0): List<SpotifyTrack> {
        if (offset > 0) {
            return fetchSavedTracksPage(limit = limit, offset = offset).first
        }
        val all = ArrayList<SpotifyTrack>()
        val seenIds = HashSet<String>()
        var curOffset = 0
        val maxTotal = 200
        while (curOffset < maxTotal) {
            val pageSize = minOf(limit, maxTotal - curOffset)
            val (pageTracks, totalCount) = if (curOffset == 0) {
                fetchSavedTracksPage(limit = pageSize, offset = curOffset)
            } else {
                runCatching { fetchSavedTracksPage(limit = pageSize, offset = curOffset) }.getOrNull() ?: break
            }
            if (pageTracks.isEmpty()) break
            for (t in pageTracks) {
                if (seenIds.add(t.id)) all.add(t)
            }
            curOffset += pageTracks.size
            if (pageTracks.size < pageSize || (totalCount != null && curOffset >= totalCount)) {
                break
            }
        }
        return all
    }

    private suspend fun fetchSavedTracksPage(limit: Int, offset: Int): Pair<List<SpotifyTrack>, Int?> {
        runCatching {
            val vars = buildJsonObject {
                put("offset", offset)
                put("limit", limit)
            }
            val resp = graphqlPost("fetchLibraryTracks", vars)
            val tracksObj = resp.obj("data")?.obj("me")?.obj("library")?.obj("tracks")
            if (tracksObj != null) {
                val parsed = tracksObj.arr("items").orEmpty().mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("track") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uriOverride = wrapper.str("_uri") ?: wrapper.str("uri")
                    parseGqlTrack(data, uriOverride = uriOverride)
                }
                val totalCount = tracksObj.int("totalCount")
                if (parsed.isNotEmpty() || totalCount == 0) {
                    return parsed to totalCount
                }
            }
        }

        val rest = restGet("me/tracks", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        val parsed = rest.arr("items").orEmpty().mapNotNull { elem ->
            val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
            parseRestTrack(trackObj)
        }
        return parsed to rest.int("total")
    }

    suspend fun getSavedAlbums(limit: Int = 50, offset: Int = 0): List<SpotifyAlbum> {
        runCatching {
            val vars = buildLibraryV3Variables(filter = "Albums", limit = limit, offset = offset, flatten = true)
            val resp = graphqlPost("libraryV3", vars)
            val libraryObj = resp.obj("data")?.obj("me")?.obj("libraryV3")
            val items = libraryObj?.arr("items")
            if (items != null) {
                val parsed = items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    parseGqlAlbumWrapper(wrapper)
                }
                val totalCount = libraryObj.int("totalCount")
                if (parsed.isNotEmpty() || totalCount == 0) return parsed
            }
        }

        val rest = restGet("me/albums", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            val alb = elem.jsonObject.obj("album") ?: return@mapNotNull null
            val id = alb.str("id").orEmpty()
            val title = alb.str("name").orEmpty()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            val artistNames = alb.arr("artists").orEmpty().mapNotNull { it.jsonObject.str("name") }
            SpotifyAlbum(
                id = id,
                title = title,
                artistName = artistNames.joinToString(", "),
                year = alb.str("release_date").orEmpty().take(4),
                thumbnailUrl = pickBestImageUrl(alb.arr("images")),
                trackCount = alb.int("total_tracks") ?: 0,
                uri = alb.str("uri").orEmpty()
            )
        }
    }

    suspend fun getFollowedArtists(limit: Int = 50, offset: Int = 0): List<SpotifyArtistItem> {
        runCatching {
            val vars = buildLibraryV3Variables(filter = "Artists", limit = limit, offset = offset, flatten = true)
            val resp = graphqlPost("libraryV3", vars)
            val libraryObj = resp.obj("data")?.obj("me")?.obj("libraryV3")
            val items = libraryObj?.arr("items")
            if (items != null) {
                val parsed = items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    parseGqlArtistWrapper(wrapper)
                }
                val totalCount = libraryObj.int("totalCount")
                if (parsed.isNotEmpty() || totalCount == 0) return parsed
            }
        }

        val rest = restGet(
            endpoint = "me/following",
            queryParams = mapOf("type" to "artist", "limit" to limit.coerceIn(1, 50).toString()),
            failFastOn429 = true
        )
        return rest.obj("artists")?.arr("items").orEmpty().mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj.str("id").orEmpty()
            val name = obj.str("name").orEmpty()
            if (name.isBlank()) return@mapNotNull null
            SpotifyArtistItem(
                id = id.ifBlank { name },
                name = name,
                thumbnailUrl = pickBestImageUrl(obj.arr("images")),
                genres = obj.arr("genres").orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }
            )
        }
    }

    suspend fun getPlaylists(limit: Int = 50, offset: Int = 0): List<SpotifyPlaylist> {
        runCatching {
            val vars = buildLibraryV3Variables(filter = "Playlists", limit = limit, offset = offset, flatten = true)
            val resp = graphqlPost("libraryV3", vars)
            val libraryObj = resp.obj("data")?.obj("me")?.obj("libraryV3")
            val items = libraryObj?.arr("items")
            if (items != null) {
                val parsed = items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    if (wrapper.str("__typename") != "PlaylistResponseWrapper") return@mapNotNull null
                    parseGqlPlaylistWrapper(wrapper)
                }
                val totalCount = libraryObj.int("totalCount")
                if (parsed.isNotEmpty() || totalCount == 0) return parsed
            }
        }

        val rest = restGet("me/playlists", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj.str("id").orEmpty()
            val name = obj.str("name").orEmpty()
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            SpotifyPlaylist(
                id = id,
                title = name,
                ownerName = obj.obj("owner")?.str("display_name").orEmpty(),
                description = stripHtml(obj.str("description").orEmpty()),
                trackCount = obj.obj("tracks")?.int("total") ?: 0,
                thumbnailUrl = pickBestImageUrl(obj.arr("images")),
                uri = obj.str("uri").orEmpty()
            )
        }
    }

    suspend fun getPlaylistTracks(playlistId: String, limit: Int = 100, offset: Int = 0): List<SpotifyTrack> {
        if (offset > 0) {
            return fetchPlaylistTracksPage(playlistId = playlistId, limit = limit, offset = offset).first
        }
        val all = ArrayList<SpotifyTrack>()
        val seenIds = HashSet<String>()
        var curOffset = 0
        val maxTotal = 300
        while (curOffset < maxTotal) {
            val pageSize = minOf(limit, maxTotal - curOffset)
            val (pageTracks, totalCount) = if (curOffset == 0) {
                fetchPlaylistTracksPage(playlistId = playlistId, limit = pageSize, offset = curOffset)
            } else {
                runCatching {
                    fetchPlaylistTracksPage(playlistId = playlistId, limit = pageSize, offset = curOffset)
                }.getOrNull() ?: break
            }
            if (pageTracks.isEmpty()) break
            for (t in pageTracks) {
                if (seenIds.add(t.id)) all.add(t)
            }
            curOffset += pageTracks.size
            if (pageTracks.size < pageSize || (totalCount != null && curOffset >= totalCount)) {
                break
            }
        }
        return all
    }

    private suspend fun fetchPlaylistTracksPage(
        playlistId: String,
        limit: Int,
        offset: Int
    ): Pair<List<SpotifyTrack>, Int?> {
        runCatching {
            val vars = buildJsonObject {
                put("uri", "spotify:playlist:$playlistId")
                put("offset", offset)
                put("limit", limit)
                put("enableWatchFeedEntrypoint", false)
            }
            val resp = graphqlPost("fetchPlaylist", vars)
            val content = resp.obj("data")?.obj("playlistV2")?.obj("content")
            if (content != null) {
                val parsed = content.arr("items").orEmpty().mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("itemV2") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uriOverride = wrapper.str("_uri") ?: wrapper.str("uri")
                    parseGqlTrack(data, uriOverride = uriOverride)
                }
                val totalCount = content.int("totalCount")
                if (parsed.isNotEmpty() || totalCount == 0) {
                    return parsed to totalCount
                }
            }
        }

        val rest = restGet("playlists/$playlistId/tracks", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        val parsed = rest.arr("items").orEmpty().mapNotNull { elem ->
            val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
            parseRestTrack(trackObj)
        }
        return parsed to rest.int("total")
    }

    suspend fun getAlbumTracks(albumId: String): List<SpotifyTrack> {
        runCatching {
            val vars = buildJsonObject {
                put("uri", "spotify:album:$albumId")
                put("locale", "")
                put("offset", 0)
                put("limit", 50)
            }
            val resp = graphqlPost("getAlbum", vars)
            val albumData = resp.obj("data")?.obj("albumUnion")
            if (albumData != null) {
                val albumTitle = albumData.str("name").orEmpty()
                val albumArt = pickBestImageUrl(albumData.obj("coverArt")?.arr("sources"))
                val parsed = albumData.obj("tracksV2")?.arr("items").orEmpty().mapNotNull { elem ->
                    val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
                    parseGqlTrack(
                        trackData = trackObj,
                        fallbackAlbumTitle = albumTitle,
                        fallbackAlbumId = albumId,
                        fallbackThumbUrl = albumArt
                    )
                }
                if (parsed.isNotEmpty()) return parsed
            }
        }

        val rest = restGet("albums/$albumId")
        val albumTitle = rest.str("name").orEmpty()
        val albumArt = pickBestImageUrl(rest.arr("images"))
        return rest.obj("tracks")?.arr("items").orEmpty().mapNotNull { elem ->
            parseRestTrack(
                obj = elem.jsonObject,
                fallbackAlbumTitle = albumTitle,
                fallbackAlbumId = albumId,
                fallbackThumbUrl = albumArt
            )
        }
    }

    suspend fun getRecentlyPlayed(limit: Int = 20): List<SpotifyTrack> {
        val bounded = limit.coerceIn(1, 50)
        runCatching {
            val vars = buildJsonObject {
                putJsonArray("uris") { add("spotify:list:recents:page") }
                put("offset", 0)
                put("limit", bounded)
            }
            val resp = graphqlPost("recents", vars)
            val parsed = parseRecentsTracksJson(resp)
            if (parsed.isNotEmpty()) return parsed
        }

        val rest = restGet(
            endpoint = "me/player/recently-played",
            queryParams = mapOf("limit" to bounded.toString()),
            failFastOn429 = true
        )
        val seenIds = HashSet<String>()
        val out = ArrayList<SpotifyTrack>()
        for (elem in rest.arr("items").orEmpty()) {
            val trackObj = elem.jsonObject.obj("track") ?: continue
            val parsed = parseRestTrack(trackObj) ?: continue
            if (seenIds.add(parsed.id)) {
                out.add(parsed)
            }
        }
        return out
    }

    suspend fun getTopTracks(
        timeRange: SpotifyTimeRange = SpotifyTimeRange.MEDIUM_TERM,
        limit: Int = 20
    ): List<SpotifyTrack> {
        val rest = restGet(
            endpoint = "me/top/tracks",
            queryParams = mapOf(
                "time_range" to timeRange.apiValue,
                "limit" to limit.toString(),
                "offset" to "0"
            ),
            failFastOn429 = true
        )
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            parseRestTrack(elem.jsonObject)
        }
    }

    suspend fun getTopArtists(
        timeRange: SpotifyTimeRange = SpotifyTimeRange.MEDIUM_TERM,
        limit: Int = 20
    ): List<SpotifyArtistItem> {
        val rest = restGet(
            endpoint = "me/top/artists",
            queryParams = mapOf(
                "time_range" to timeRange.apiValue,
                "limit" to limit.toString(),
                "offset" to "0"
            ),
            failFastOn429 = true
        )
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj.str("id").orEmpty()
            val name = obj.str("name").orEmpty()
            if (name.isBlank()) return@mapNotNull null
            SpotifyArtistItem(
                id = id.ifBlank { name },
                name = name,
                thumbnailUrl = pickBestImageUrl(obj.arr("images")),
                genres = obj.arr("genres").orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }
            )
        }
    }

    suspend fun searchTracks(query: String, limit: Int = 5): List<SpotifyTrack> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()
        val boundedLimit = limit.coerceIn(1, 20)

        runCatching {
            val vars = buildJsonObject {
                put("searchTerm", cleanQuery)
                put("offset", 0)
                put("limit", boundedLimit)
                put("numberOfTopResults", boundedLimit)
                put("includeAudiobooks", false)
                put("includeArtistHasConcertsField", false)
                put("includePreReleases", false)
                put("includeLocalConcertsField", false)
                put("includeAuthors", false)
            }
            val resp = graphqlPost("searchDesktop", vars)
            val items = resp.obj("data")?.obj("searchV2")?.obj("tracksV2")?.arr("items")
            if (items != null) {
                val parsed = items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uriOverride = wrapper.str("_uri") ?: wrapper.str("uri")
                    parseGqlTrack(data, uriOverride = uriOverride)
                }
                if (parsed.isNotEmpty()) return parsed
            }
        }

        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val rest = restGet(
            endpoint = "search",
            queryParams = mapOf(
                "q" to encoded,
                "type" to "track",
                "limit" to boundedLimit.toString()
            ),
            failFastOn429 = true
        )
        return rest.obj("tracks")?.arr("items").orEmpty().mapNotNull { elem ->
            parseRestTrack(elem.jsonObject)
        }
    }

    suspend fun createPlaylist(
        name: String,
        description: String = "Disinkronkan dari ZukaTune",
        isPublic: Boolean = false
    ): SpotifyPlaylist {
        val trimmedName = name.trim().ifBlank { "Playlist ZukaTune" }
        val userId = runCatching { getProfile().id }.getOrDefault("")
        val endpoint = if (userId.isNotBlank()) "users/$userId/playlists" else "me/playlists"
        val body = buildJsonObject {
            put("name", trimmedName)
            put("description", description)
            put("public", isPublic)
        }.toString()
        val obj = restPost(endpoint = endpoint, bodyJson = body)
        val id = obj.str("id").orEmpty()
        if (id.isBlank()) {
            throw SpotifyAuthException(500, "Gagal membuat playlist di Spotify")
        }
        return SpotifyPlaylist(
            id = id,
            title = obj.str("name").orEmpty().ifBlank { trimmedName },
            ownerName = obj.obj("owner")?.str("display_name").orEmpty(),
            description = stripHtml(obj.str("description").orEmpty()),
            trackCount = 0,
            thumbnailUrl = pickBestImageUrl(obj.arr("images")),
            uri = obj.str("uri").orEmpty().ifBlank { "spotify:playlist:$id" }
        )
    }

    suspend fun addTracksToPlaylist(playlistId: String, trackUris: List<String>): Int {
        val cleanId = playlistId.trim()
        val cleanUris = trackUris.filter { it.startsWith("spotify:track:") }.distinct()
        if (cleanId.isBlank() || cleanUris.isEmpty()) return 0
        for (chunk in cleanUris.chunked(100)) {
            val body = buildJsonObject {
                putJsonArray("uris") {
                    chunk.forEach { add(it) }
                }
            }.toString()
            restPost(endpoint = "playlists/$cleanId/tracks", bodyJson = body)
        }
        return cleanUris.size
    }

    private suspend fun requireAccessToken(forceRefresh: Boolean = false): String {
        val (spDc, spKey) = credentialsProvider()
            ?: throw SpotifyAuthException(401, "Akun Spotify belum terhubung")
        return authClient.getValidAccessToken(spDc = spDc, spKey = spKey, forceRefresh = forceRefresh).accessToken
    }

    private suspend fun resolveSpT(): String {
        val (spDc, spKey) = credentialsProvider() ?: return ""
        return runCatching { authClient.getOrFetchSpT(spDc = spDc, spKey = spKey) }.getOrDefault("")
    }

    private fun buildCookieHeader(spT: String? = null): String {
        val creds = credentialsProvider()
        return buildString {
            val dc = creds?.first?.trim().orEmpty()
            val key = creds?.second?.trim().orEmpty()
            val t = spT?.trim().orEmpty()
            if (dc.isNotEmpty()) append("sp_dc=").append(dc)
            if (key.isNotEmpty()) {
                if (isNotEmpty()) append("; ")
                append("sp_key=").append(key)
            }
            if (t.isNotEmpty()) {
                if (isNotEmpty()) append("; ")
                append("sp_t=").append(t)
            }
        }
    }

    private suspend fun graphqlPost(
        operationName: String,
        variables: JsonObject = buildJsonObject {},
        spT: String? = null
    ): JsonObject {
        var token = requireAccessToken(forceRefresh = false)
        val cookieHeader = buildCookieHeader(spT = spT)
        val triedHashes = LinkedHashSet<String>()
        var refreshedBundle = false

        while (true) {
            val candidates = hashStore.candidatesFor(operationName).filter { it !in triedHashes }
            if (candidates.isEmpty()) {
                if (!refreshedBundle) {
                    refreshedBundle = true
                    hashStore.refreshFromWebPlayerBundle(httpClient)
                    val refreshedCandidates = hashStore.candidatesFor(operationName).filter { it !in triedHashes }
                    if (refreshedCandidates.isNotEmpty()) continue
                }
                throw SpotifyAuthException(412, "PersistedQueryNotFound untuk $operationName")
            }

            for (hash in candidates) {
                triedHashes.add(hash)
                val payload = buildJsonObject {
                    put("variables", variables)
                    put("operationName", operationName)
                    putJsonObject("extensions") {
                        putJsonObject("persistedQuery") {
                            put("version", 1)
                            put("sha256Hash", hash)
                        }
                    }
                }.toString()

                var authRefreshed = false
                for (attempt in 0 until 3) {
                    val reqBuilder = Request.Builder()
                        .url(GQL_ENDPOINT)
                        .post(payload.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                        .header("Authorization", "Bearer $token")
                        .header("User-Agent", WEB_UA)
                        .header("app-platform", "WebPlayer")
                        .header("Origin", "https://open.spotify.com")
                        .header("Referer", "https://open.spotify.com/")
                        .header("Accept", "application/json")
                    if (cookieHeader.isNotBlank()) {
                        reqBuilder.header("Cookie", cookieHeader)
                    }
                    val req = reqBuilder.build()

                    val resp = httpClient.newCall(req).awaitResponse()
                    val (code, retryAfter, bodyText) = resp.use { r ->
                        Triple(
                            r.code,
                            r.header("Retry-After")?.toLongOrNull(),
                            r.body?.string().orEmpty()
                        )
                    }

                    if (code == 401 && !authRefreshed) {
                        authRefreshed = true
                        token = requireAccessToken(forceRefresh = true)
                        continue
                    }
                    if (code == 401) {
                        throw SpotifyAuthException(401, "Token Spotify kedaluwarsa")
                    }
                    if (code == 429) {
                        val waitSec = retryAfter ?: (2L * (attempt + 1))
                        if (attempt < 2 && waitSec <= 5L) {
                            delay(waitSec * 1000L)
                            continue
                        }
                        throw SpotifyAuthException(429, "Spotify rate limited (429)")
                    }
                    if (code == 412 || bodyText.contains("PersistedQueryNotFound", ignoreCase = true)) {
                        break
                    }
                    if (code !in 200..299) {
                        throw SpotifyAuthException(code, "Spotify GQL error $code")
                    }

                    val root = NetworkClient.json.parseToJsonElement(bodyText).jsonObject
                    val errs = root.arr("errors")
                    if (!errs.isNullOrEmpty()) {
                        val msg = errs[0].jsonObject.str("message").orEmpty()
                        if (msg.contains("PersistedQueryNotFound", ignoreCase = true)) {
                            break
                        }
                        // Partial GraphQL responses can contain data alongside non-fatal field errors
                        if (root.obj("data") == null) {
                            throw SpotifyAuthException(400, "Spotify GQL: $msg")
                        }
                    }
                    hashStore.promote(operationName, hash)
                    return root
                }
            }
        }
    }

    private suspend fun restGet(
        endpoint: String,
        queryParams: Map<String, String> = emptyMap(),
        failFastOn429: Boolean = false
    ): JsonObject {
        var token = requireAccessToken(forceRefresh = false)
        val url = buildString {
            append(REST_BASE_URL).append(endpoint.trimStart('/'))
            if (queryParams.isNotEmpty()) {
                append('?')
                append(queryParams.entries.joinToString("&") { (k, v) -> "$k=$v" })
            }
        }

        var authRefreshed = false
        val maxAttempts = if (failFastOn429) 2 else 3
        for (attempt in 0 until maxAttempts) {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", "Bearer $token")
                .header("User-Agent", WEB_UA)
                .header("app-platform", "WebPlayer")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .header("Accept", "application/json")
                .build()

            val resp = httpClient.newCall(req).awaitResponse()
            val (code, retryAfter, bodyText) = resp.use { r ->
                Triple(
                    r.code,
                    r.header("Retry-After")?.toLongOrNull(),
                    r.body?.string().orEmpty()
                )
            }

            if (code == 401 && !authRefreshed) {
                authRefreshed = true
                token = requireAccessToken(forceRefresh = true)
                continue
            }
            if (code == 401) {
                throw SpotifyAuthException(401, "Token Spotify kedaluwarsa")
            }
            if (code == 429) {
                val waitSec = retryAfter ?: (2L * (attempt + 1))
                if (failFastOn429 || waitSec > 3L || attempt >= maxAttempts - 1) {
                    throw SpotifyAuthException(429, "Spotify REST rate limited")
                }
                delay(waitSec * 1000L)
                continue
            }
            if (code !in 200..299) {
                throw SpotifyAuthException(code, "Spotify REST error $code")
            }
            return NetworkClient.json.parseToJsonElement(bodyText).jsonObject
        }
        throw SpotifyAuthException(429, "Spotify REST rate limited")
    }

    private suspend fun restPost(
        endpoint: String,
        bodyJson: String
    ): JsonObject {
        var token = requireAccessToken(forceRefresh = false)
        val url = "$REST_BASE_URL${endpoint.trimStart('/')}"
        var authRefreshed = false
        for (attempt in 0 until 3) {
            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .header("Authorization", "Bearer $token")
                .header("User-Agent", WEB_UA)
                .header("app-platform", "WebPlayer")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .header("Accept", "application/json")
                .build()

            val resp = httpClient.newCall(req).awaitResponse()
            val (code, retryAfter, bodyText) = resp.use { r ->
                Triple(
                    r.code,
                    r.header("Retry-After")?.toLongOrNull(),
                    r.body?.string().orEmpty()
                )
            }

            if (code == 401 && !authRefreshed) {
                authRefreshed = true
                token = requireAccessToken(forceRefresh = true)
                continue
            }
            if (code == 401) {
                throw SpotifyAuthException(401, "Token Spotify kedaluwarsa")
            }
            if (code == 429) {
                val waitSec = retryAfter ?: (2L * (attempt + 1))
                if (waitSec > 5L || attempt >= 2) {
                    throw SpotifyAuthException(429, "Spotify rate limited (429)")
                }
                delay(waitSec * 1000L)
                continue
            }
            if (code !in 200..299) {
                throw SpotifyAuthException(code, "Spotify REST error $code: ${bodyText.take(180)}")
            }
            if (bodyText.isBlank()) return JsonObject(emptyMap())
            return NetworkClient.json.parseToJsonElement(bodyText).jsonObject
        }
        throw SpotifyAuthException(429, "Spotify REST rate limited")
    }

    private fun buildLibraryV3Variables(
        filter: String,
        limit: Int,
        offset: Int,
        flatten: Boolean
    ): JsonObject = buildJsonObject {
        putJsonArray("filters") { add(filter) }
        put("order", null as String?)
        put("textFilter", "")
        putJsonArray("features") {}
        put("limit", limit)
        put("offset", offset)
        put("flatten", flatten)
        putJsonArray("expandedFolders") {}
        put("folderUri", null as String?)
        put("includeFoldersWhenFlattening", true)
    }

    companion object {
        private const val GQL_ENDPOINT = "https://api-partner.spotify.com/pathfinder/v2/query"
        private const val REST_BASE_URL = "https://api.spotify.com/v1/"
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        private val HTML_TAG_REGEX = Regex("<[^>]*>")

        fun parseHomeFeedJson(root: JsonObject): SpotifyHomeFeed {
            val home = root.obj("data")?.obj("home") ?: return SpotifyHomeFeed()
            val greeting = home.obj("greeting")?.str("transformedLabel").orEmpty().trim()
            val rawSections = home.obj("sectionContainer")?.obj("sections")?.arr("items").orEmpty()

            val parsedSections = ArrayList<SpotifyHomeSection>()
            rawSections.forEachIndexed { idx, elem ->
                val secObj = runCatching { elem.jsonObject }.getOrNull() ?: return@forEachIndexed
                val dataObj = secObj.obj("data")
                val typename = dataObj?.str("__typename").orEmpty()
                val isShortcuts = typename == "HomeShortsSectionData"
                val isRecentlyPlayed = typename == "HomeRecentlyPlayedSectionData"
                val rawTitle = dataObj?.obj("title")?.str("transformedLabel").orEmpty().trim()
                val subtitle = stripHtml(dataObj?.obj("subtitle")?.str("transformedLabel").orEmpty())
                val uri = secObj.str("uri").orEmpty().ifBlank { "section_$idx" }

                val rawItems = secObj.obj("sectionItems")?.arr("items").orEmpty()
                val seenItemIds = HashSet<String>()
                val sectionItems = ArrayList<SpotifyHomeItem>()
                for (itemElem in rawItems) {
                    val itemObj = runCatching { itemElem.jsonObject }.getOrNull() ?: continue
                    val fallbackUri = itemObj.str("uri").orEmpty()
                    val content = itemObj.obj("content") ?: continue
                    val parsedItem = parseHomeContentWrapper(content, fallbackUri) ?: continue
                    if (seenItemIds.add(parsedItem.stableId)) {
                        sectionItems.add(parsedItem)
                    }
                }
                if (sectionItems.isEmpty()) return@forEachIndexed

                val resolvedTitle = when {
                    rawTitle.isNotBlank() -> rawTitle
                    isShortcuts -> "Akses Cepat"
                    isRecentlyPlayed -> "Baru Diputar"
                    else -> return@forEachIndexed
                }

                parsedSections.add(
                    SpotifyHomeSection(
                        id = uri,
                        title = resolvedTitle,
                        subtitle = subtitle,
                        isShortcuts = isShortcuts,
                        isRecentlyPlayed = isRecentlyPlayed,
                        items = sectionItems
                    )
                )
            }
            return SpotifyHomeFeed(greeting = greeting, sections = parsedSections)
        }

        fun parseWhatsNewReleasesJson(root: JsonObject): List<SpotifyAlbum> {
            val items = root.obj("data")?.obj("whatsNewFeedItems")?.arr("items").orEmpty()
            val seenIds = HashSet<String>()
            val out = ArrayList<SpotifyAlbum>()
            for (elem in items) {
                val obj = runCatching { elem.jsonObject }.getOrNull() ?: continue
                val content = obj.obj("content") ?: continue
                val album = parseGqlAlbumWrapper(content) ?: continue
                if (seenIds.add(album.id)) {
                    out.add(album)
                }
            }
            return out
        }

        fun parseRecentsTracksJson(root: JsonObject): List<SpotifyTrack> {
            val lists = root.obj("data")?.arr("lists") ?: return emptyList()
            val firstList = runCatching { lists.firstOrNull()?.jsonObject }.getOrNull() ?: return emptyList()
            val items = firstList.obj("items")?.arr("items").orEmpty()
            val seenIds = HashSet<String>()
            val out = ArrayList<SpotifyTrack>()
            for (elem in items) {
                val row = runCatching { elem.jsonObject }.getOrNull() ?: continue
                val entityWrapper = row.obj("entity") ?: continue
                val uri = entityWrapper.str("_uri") ?: entityWrapper.str("uri") ?: ""
                val data = entityWrapper.obj("data") ?: continue
                val typeStr = data.obj("entityTypeTrait")?.str("type").orEmpty()
                val isTrack = typeStr == "ENTITY_TYPE_TRACK" || uri.startsWith("spotify:track:")
                if (!isTrack) continue

                val id = uri.substringAfterLast(":")
                if (id.isBlank()) continue
                val identity = data.obj("identityTrait") ?: continue
                val title = identity.str("name").orEmpty().trim()
                if (title.isBlank()) continue

                val artistNames = identity.obj("contributors")?.arr("items").orEmpty().mapNotNull { cElem ->
                    val cObj = runCatching { cElem.jsonObject }.getOrNull() ?: return@mapNotNull null
                    cObj.str("name")
                        ?: cObj.obj("profile")?.str("name")
                        ?: cObj.obj("data")?.obj("profile")?.str("name")
                }.filter { it.isNotBlank() }

                val parent = identity.obj("contentHierarchyParent")
                val albumName = parent?.obj("identityTrait")?.str("name").orEmpty()
                val albumUri = parent?.str("uri").orEmpty()
                val albumId = if (albumUri.startsWith("spotify:album:")) albumUri.substringAfterLast(":") else ""

                val visual = data.obj("visualIdentityTrait")
                val sqCover = visual?.obj("squareCoverImage")
                val thumb = pickBestImageUrl(sqCover?.obj("image")?.obj("data")?.arr("sources"))
                    .ifBlank {
                        sqCover?.arr("originalInstances").orEmpty().firstNotNullOfOrNull { inst ->
                            runCatching { inst.jsonObject.obj("flatFile")?.str("cdnUrl") }.getOrNull()
                                ?.takeIf { it.isNotBlank() }
                        }.orEmpty()
                    }

                val durationObj = data.obj("consumptionExperienceTrait")?.obj("duration")
                val durationMs = if (durationObj != null) {
                    val secs = durationObj.long("seconds") ?: 0L
                    val nanos = durationObj.long("nanoSeconds") ?: 0L
                    (secs * 1000L + nanos / 1_000_000L).toInt().coerceAtLeast(0)
                } else {
                    0
                }

                if (seenIds.add(id)) {
                    out.add(
                        SpotifyTrack(
                            id = id,
                            title = title,
                            artist = artistNames.joinToString(", ").ifBlank { "Unknown Artist" },
                            artists = artistNames,
                            album = albumName,
                            albumId = albumId,
                            durationMs = durationMs,
                            thumbnailUrl = thumb,
                            uri = uri
                        )
                    )
                }
            }
            return out
        }

        private fun parseHomeContentWrapper(content: JsonObject, fallbackUri: String): SpotifyHomeItem? {
            return when (content.str("__typename")) {
                "PlaylistResponseWrapper" -> parseGqlPlaylistWrapper(content, fallbackUri)?.let {
                    SpotifyHomeItem.PlaylistItem(it)
                }

                "AlbumResponseWrapper" -> parseGqlAlbumWrapper(content, fallbackUri)?.let {
                    SpotifyHomeItem.AlbumItem(it)
                }

                "ArtistResponseWrapper" -> parseGqlArtistWrapper(content, fallbackUri)?.let {
                    SpotifyHomeItem.ArtistItem(it)
                }

                "TrackResponseWrapper" -> {
                    val data = content.obj("data") ?: return null
                    val uriOverride = content.str("_uri") ?: content.str("uri") ?: fallbackUri.takeIf { it.isNotBlank() }
                    parseGqlTrack(data, uriOverride = uriOverride)?.let { SpotifyHomeItem.TrackItem(it) }
                }

                else -> null
            }
        }

        fun parseGqlAlbumWrapper(wrapper: JsonObject, fallbackUri: String = ""): SpotifyAlbum? {
            val wrapperType = wrapper.str("__typename").orEmpty()
            if (wrapperType.isNotEmpty() && wrapperType != "AlbumResponseWrapper") return null
            val data = wrapper.obj("data") ?: return null
            val dataType = data.str("__typename").orEmpty()
            if (dataType.isNotEmpty() && dataType != "Album") return null
            val uri = wrapper.str("_uri") ?: data.str("uri") ?: fallbackUri
            if (uri.isBlank() || (uri.startsWith("spotify:") && !uri.startsWith("spotify:album:"))) return null
            val id = uri.substringAfterLast(":").ifBlank { return null }
            val title = data.str("name").orEmpty().trim()
            if (title.isBlank()) return null

            val artistNames = data.obj("artists")?.arr("items").orEmpty().mapNotNull {
                runCatching { it.jsonObject.obj("profile")?.str("name") }.getOrNull()?.takeIf { n -> n.isNotBlank() }
            }
            val dateObj = data.obj("date")
            val year = dateObj?.str("isoString")?.take(4)?.takeIf { it.all(Char::isDigit) }
                ?: dateObj?.int("year")?.toString()
                ?: data.str("albumType").orEmpty().lowercase().replaceFirstChar { it.uppercase() }
            val trackCount = data.obj("tracks")?.int("totalCount")
                ?: data.obj("tracksV2")?.int("totalCount")
                ?: 0

            return SpotifyAlbum(
                id = id,
                title = title,
                artistName = artistNames.joinToString(", "),
                year = year,
                thumbnailUrl = pickBestImageUrl(data.obj("coverArt")?.arr("sources")),
                trackCount = trackCount,
                uri = uri
            )
        }

        fun parseGqlArtistWrapper(wrapper: JsonObject, fallbackUri: String = ""): SpotifyArtistItem? {
            val wrapperType = wrapper.str("__typename").orEmpty()
            if (wrapperType.isNotEmpty() && wrapperType != "ArtistResponseWrapper") return null
            val data = wrapper.obj("data") ?: return null
            val dataType = data.str("__typename").orEmpty()
            if (dataType.isNotEmpty() && dataType != "Artist") return null
            val uri = wrapper.str("_uri") ?: data.str("uri") ?: fallbackUri
            val id = uri.substringAfterLast(":").ifBlank { return null }
            val name = data.obj("profile")?.str("name").orEmpty().trim()
            if (name.isBlank()) return null
            val thumb = pickBestImageUrl(data.obj("visuals")?.obj("avatarImage")?.arr("sources"))
            return SpotifyArtistItem(
                id = id,
                name = name,
                thumbnailUrl = thumb
            )
        }

        fun parseGqlPlaylistWrapper(wrapper: JsonObject, fallbackUri: String = ""): SpotifyPlaylist? {
            val data = wrapper.obj("data") ?: return null
            val dataType = data.str("__typename").orEmpty()
            if (dataType.isNotEmpty() && dataType != "Playlist") return null
            val playlistUri = wrapper.str("_uri") ?: data.str("uri") ?: fallbackUri
            if (playlistUri.isBlank()) return null
            val playlistId = playlistUri.substringAfterLast(":").ifBlank { return null }
            val title = data.str("name").orEmpty().trim()
            if (title.isBlank()) return null
            val ownerName = data.obj("ownerV2")?.obj("data")?.str("name").orEmpty()
            val description = stripHtml(data.str("description").orEmpty())
            val images = data.obj("images")?.arr("items")
                ?.firstOrNull()
                ?.let { runCatching { it.jsonObject }.getOrNull() }
                ?.arr("sources")
                ?.let(::pickBestImageUrl)
                .orEmpty()
            val total = data.obj("content")?.int("totalCount")
                ?: data.obj("contents")?.int("totalCount")
                ?: data.obj("tracks")?.int("totalCount")
                ?: data.int("totalCount")
                ?: 0
            return SpotifyPlaylist(
                id = playlistId,
                title = title,
                ownerName = ownerName,
                description = description,
                trackCount = total,
                thumbnailUrl = images,
                uri = playlistUri
            )
        }

        fun parseGqlTrack(
            trackData: JsonObject,
            uriOverride: String? = null,
            fallbackAlbumTitle: String = "",
            fallbackAlbumId: String = "",
            fallbackThumbUrl: String = ""
        ): SpotifyTrack? {
            val uri = uriOverride ?: trackData.str("uri") ?: trackData.str("_uri") ?: ""
            val id = uri.substringAfterLast(":").ifBlank { return null }
            if (uri.startsWith("spotify:local:")) return null
            val title = trackData.str("name").orEmpty()
            if (title.isBlank()) return null

            val artistNames = trackData.obj("artists")?.arr("items").orEmpty().mapNotNull { elem ->
                runCatching { elem.jsonObject.obj("profile")?.str("name") }.getOrNull()?.takeIf { it.isNotBlank() }
            }
            val albumObj = trackData.obj("albumOfTrack")
            val albumUri = albumObj?.str("uri").orEmpty()
            val albumId = albumUri.substringAfterLast(":").ifBlank { fallbackAlbumId }
            val albumName = albumObj?.str("name").orEmpty().ifBlank { fallbackAlbumTitle }
            val thumb = pickBestImageUrl(albumObj?.obj("coverArt")?.arr("sources")).ifBlank { fallbackThumbUrl }

            val durationMs = trackData.obj("duration")?.int("totalMilliseconds")
                ?: trackData.obj("trackDuration")?.int("totalMilliseconds")
                ?: trackData.int("durationMs")
                ?: trackData.int("duration_ms")
                ?: trackData.int("duration")?.let { it * 1000 }
                ?: 0

            return SpotifyTrack(
                id = id,
                title = title,
                artist = artistNames.joinToString(", ").ifBlank { "Unknown Artist" },
                artists = artistNames,
                album = albumName,
                albumId = albumId,
                durationMs = durationMs,
                thumbnailUrl = thumb,
                uri = uri
            )
        }

        private fun parseRestTrack(
            obj: JsonObject,
            fallbackAlbumTitle: String = "",
            fallbackAlbumId: String = "",
            fallbackThumbUrl: String = ""
        ): SpotifyTrack? {
            val id = obj.str("id").orEmpty()
            val title = obj.str("name").orEmpty()
            if (id.isBlank() || title.isBlank()) return null
            val artistNames = obj.arr("artists").orEmpty().mapNotNull { elem ->
                runCatching { elem.jsonObject.str("name") }.getOrNull()?.takeIf { it.isNotBlank() }
            }
            val albumObj = obj.obj("album")
            val thumb = pickBestImageUrl(albumObj?.arr("images")).ifBlank { fallbackThumbUrl }
            return SpotifyTrack(
                id = id,
                title = title,
                artist = artistNames.joinToString(", ").ifBlank { "Unknown Artist" },
                artists = artistNames,
                album = albumObj?.str("name").orEmpty().ifBlank { fallbackAlbumTitle },
                albumId = albumObj?.str("id").orEmpty().ifBlank { fallbackAlbumId },
                durationMs = obj.int("duration_ms") ?: 0,
                thumbnailUrl = thumb,
                uri = obj.str("uri").orEmpty()
            )
        }

        private fun stripHtml(raw: String): String =
            if (raw.isBlank()) "" else raw.replace(HTML_TAG_REGEX, "").replace("&amp;", "&").trim()

        private fun pickBestImageUrl(sources: JsonArray?): String {
            if (sources.isNullOrEmpty()) return ""
            val parsed = sources.mapNotNull { elem ->
                val o = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                val url = o.str("url") ?: return@mapNotNull null
                val width = o.int("width") ?: o.int("maxWidth") ?: 0
                url to width
            }
            return parsed.firstOrNull { (_, w) -> w in 200..640 }?.first
                ?: parsed.maxByOrNull { it.second }?.first
                ?: parsed.firstOrNull()?.first
                .orEmpty()
        }

        private fun JsonObject.obj(key: String): JsonObject? =
            runCatching { this[key]?.takeIf { it !is JsonNull }?.jsonObject }.getOrNull()

        private fun JsonObject.arr(key: String): JsonArray? =
            runCatching { this[key]?.takeIf { it !is JsonNull }?.jsonArray }.getOrNull()

        private fun JsonObject.str(key: String): String? =
            runCatching { this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull }.getOrNull()

        private fun JsonObject.int(key: String): Int? =
            runCatching { this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull }.getOrNull()

        private fun JsonObject.long(key: String): Long? =
            runCatching { this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.longOrNull }.getOrNull()
    }
}
