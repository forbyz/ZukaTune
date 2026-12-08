package com.zukatune.app.data.spotify

import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.network.awaitResponse
import com.zukatune.app.model.SpotifyAccountInfo
import com.zukatune.app.model.SpotifyAlbum
import com.zukatune.app.model.SpotifyArtistItem
import com.zukatune.app.model.SpotifyPlaylist
import com.zukatune.app.model.SpotifyTimeRange
import com.zukatune.app.model.SpotifyTrack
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

    suspend fun getSavedTracks(limit: Int = 50, offset: Int = 0): List<SpotifyTrack> {
        runCatching {
            val vars = buildJsonObject {
                put("offset", offset)
                put("limit", limit)
            }
            val resp = graphqlPost("fetchLibraryTracks", vars)
            val tracksObj = resp.obj("data")?.obj("me")?.obj("library")?.obj("tracks")
            if (tracksObj != null) {
                return tracksObj.arr("items").orEmpty().mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("track") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uriOverride = wrapper.str("_uri") ?: wrapper.str("uri")
                    parseGqlTrack(data, uriOverride = uriOverride)
                }
            }
        }

        val rest = restGet("me/tracks", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
            parseRestTrack(trackObj)
        }
    }

    suspend fun getSavedAlbums(limit: Int = 50, offset: Int = 0): List<SpotifyAlbum> {
        runCatching {
            val vars = buildLibraryV3Variables(filter = "Albums", limit = limit, offset = offset, flatten = true)
            val resp = graphqlPost("libraryV3", vars)
            val items = resp.obj("data")?.obj("me")?.obj("libraryV3")?.arr("items")
            if (items != null) {
                val parsed = items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uri = wrapper.str("_uri") ?: data.str("uri") ?: return@mapNotNull null
                    val id = uri.substringAfterLast(":")
                    val title = data.str("name").orEmpty()
                    if (title.isBlank()) return@mapNotNull null
                    val artistNames = data.obj("artists")?.arr("items").orEmpty().mapNotNull {
                        it.jsonObject.obj("profile")?.str("name")?.takeIf { n -> n.isNotBlank() }
                    }
                    SpotifyAlbum(
                        id = id,
                        title = title,
                        artistName = artistNames.joinToString(", "),
                        year = data.obj("date")?.int("year")?.toString().orEmpty(),
                        thumbnailUrl = pickBestImageUrl(data.obj("coverArt")?.arr("sources")),
                        uri = uri
                    )
                }
                if (parsed.isNotEmpty()) return parsed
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

    suspend fun getPlaylists(limit: Int = 50, offset: Int = 0): List<SpotifyPlaylist> {
        runCatching {
            val vars = buildLibraryV3Variables(filter = "Playlists", limit = limit, offset = offset, flatten = true)
            val resp = graphqlPost("libraryV3", vars)
            val items = resp.obj("data")?.obj("me")?.obj("libraryV3")?.arr("items")
            if (items != null) {
                return items.mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
                    if (wrapper.str("__typename") != "PlaylistResponseWrapper") return@mapNotNull null
                    parseGqlPlaylistWrapper(wrapper)
                }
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
                trackCount = obj.obj("tracks")?.int("total") ?: 0,
                thumbnailUrl = pickBestImageUrl(obj.arr("images")),
                uri = obj.str("uri").orEmpty()
            )
        }
    }

    suspend fun getPlaylistTracks(playlistId: String, limit: Int = 100, offset: Int = 0): List<SpotifyTrack> {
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
                return content.arr("items").orEmpty().mapNotNull { elem ->
                    val wrapper = elem.jsonObject.obj("itemV2") ?: return@mapNotNull null
                    val data = wrapper.obj("data") ?: return@mapNotNull null
                    val uriOverride = wrapper.str("_uri") ?: wrapper.str("uri")
                    parseGqlTrack(data, uriOverride = uriOverride)
                }
            }
        }

        val rest = restGet("playlists/$playlistId/tracks", mapOf("limit" to limit.toString(), "offset" to offset.toString()))
        return rest.arr("items").orEmpty().mapNotNull { elem ->
            val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
            parseRestTrack(trackObj)
        }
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
                return albumData.obj("tracksV2")?.arr("items").orEmpty().mapNotNull { elem ->
                    val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
                    parseGqlTrack(
                        trackData = trackObj,
                        fallbackAlbumTitle = albumTitle,
                        fallbackAlbumId = albumId,
                        fallbackThumbUrl = albumArt
                    )
                }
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

    private suspend fun requireAccessToken(forceRefresh: Boolean = false): String {
        val (spDc, spKey) = credentialsProvider()
            ?: throw SpotifyAuthException(401, "Akun Spotify belum terhubung")
        return authClient.getValidAccessToken(spDc = spDc, spKey = spKey, forceRefresh = forceRefresh).accessToken
    }

    private suspend fun graphqlPost(
        operationName: String,
        variables: JsonObject = buildJsonObject {}
    ): JsonObject {
        var token = requireAccessToken(forceRefresh = false)
        val hashes = hashStore.candidatesFor(operationName)
        if (hashes.isEmpty()) {
            throw SpotifyAuthException(412, "Hash GQL tidak ditemukan untuk $operationName")
        }

        for (hash in hashes) {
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
                val req = Request.Builder()
                    .url(GQL_ENDPOINT)
                    .post(payload.toRequestBody("application/json; charset=UTF-8".toMediaType()))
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
                    if (attempt < 2 && waitSec <= 5L) {
                        delay(waitSec * 1000L)
                        continue
                    }
                    throw SpotifyAuthException(429, "Spotify rate limited (429)")
                }
                if (code == 412) {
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
                    throw SpotifyAuthException(400, "Spotify GQL: $msg")
                }
                return root
            }
        }
        throw SpotifyAuthException(412, "PersistedQueryNotFound untuk $operationName")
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

    private fun buildLibraryV3Variables(
        filter: String,
        limit: Int,
        offset: Int,
        flatten: Boolean
    ): JsonObject = buildJsonObject {
        putJsonArray("filters") { add(filter) }
        put("order", null as String?)
        put("textFilter", "")
        putJsonArray("features") {
            add("LIKED_SONGS")
            add("YOUR_EPISODES_V2")
            add("PRERELEASES")
            add("EVENTS")
        }
        put("limit", limit)
        put("offset", offset)
        put("flatten", flatten)
        putJsonArray("expandedFolders") {}
        put("folderUri", null as String?)
        put("includeFoldersWhenFlattening", !flatten)
    }

    private fun parseGqlPlaylistWrapper(wrapper: JsonObject): SpotifyPlaylist? {
        val data = wrapper.obj("data") ?: return null
        if (data.str("__typename") != "Playlist") return null
        val playlistUri = wrapper.str("_uri") ?: return null
        val playlistId = playlistUri.substringAfterLast(":")
        val ownerName = data.obj("ownerV2")?.obj("data")?.str("name").orEmpty()
        val images = data.obj("images")?.arr("items")
            ?.firstOrNull()
            ?.jsonObject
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
            title = data.str("name").orEmpty(),
            ownerName = ownerName,
            trackCount = total,
            thumbnailUrl = images,
            uri = playlistUri
        )
    }

    private fun parseGqlTrack(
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
            elem.jsonObject.obj("profile")?.str("name")?.takeIf { it.isNotBlank() }
        }
        val albumObj = trackData.obj("albumOfTrack")
        val albumUri = albumObj?.str("uri").orEmpty()
        val albumId = albumUri.substringAfterLast(":").ifBlank { fallbackAlbumId }
        val albumName = albumObj?.str("name").orEmpty().ifBlank { fallbackAlbumTitle }
        val thumb = pickBestImageUrl(albumObj?.obj("coverArt")?.arr("sources")).ifBlank { fallbackThumbUrl }

        val durationMs = trackData.obj("duration")?.int("totalMilliseconds")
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
            elem.jsonObject.str("name")?.takeIf { it.isNotBlank() }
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

    private fun pickBestImageUrl(sources: JsonArray?): String {
        if (sources.isNullOrEmpty()) return ""
        val parsed = sources.mapNotNull { elem ->
            val o = elem.jsonObject
            val url = o.str("url") ?: return@mapNotNull null
            val width = o.int("width") ?: 0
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

    companion object {
        private const val GQL_ENDPOINT = "https://api-partner.spotify.com/pathfinder/v2/query"
        private const val REST_BASE_URL = "https://api.spotify.com/v1/"
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
    }
}
