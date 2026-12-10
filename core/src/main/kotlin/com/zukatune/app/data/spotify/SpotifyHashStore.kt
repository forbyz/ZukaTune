package com.zukatune.app.data.spotify

import com.zukatune.app.data.network.awaitResponse
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class SpotifyHashEntry(
    val hash: String,
    val fallbackHashes: List<String> = emptyList()
) {
    val previousHash: String?
        get() = fallbackHashes.firstOrNull()
}

class SpotifyHashStore {
    private val refreshMutex = Mutex()
    @Volatile
    private var lastBundleRefreshNanos: Long = 0L

    private val entries = ConcurrentHashMap<String, SpotifyHashEntry>().apply {
        put(
            "profileAttributes",
            SpotifyHashEntry(
                hash = "08ffb4730af3746e04a8301396f20875dbbce10c75243803091a9274eacc8ac0",
                fallbackHashes = listOf("53bcb064f6cd18c23f752bc324a791194d20df612d8e1239c735144ab0399ced")
            )
        )
        put(
            "libraryV3",
            SpotifyHashEntry(
                hash = "83c39c86ce0bd2f045ba068154ef1bf7a75483951fa1c7f1bf28a77b9540f38c",
                fallbackHashes = listOf(
                    "390c78e5b951029bad359785e69b07b536a509c581cbcd0aded5e5067f187455",
                    "973e511ca44261fda7eebac8b653155e7caee3675abb4fb110cc1b8c78b091c3"
                )
            )
        )
        put(
            "fetchPlaylist",
            SpotifyHashEntry(
                hash = "9d10e82a075b6d371a5a8161fc8b1b802ca55971d52bb79d127a0251a432c57e",
                fallbackHashes = listOf(
                    "cd2275433b29f7316176e7b5b5e098ae7744724e1a52d63549c76636b3257749",
                    "346811f856fb0b7e4f6c59f8ebea78dd081c6e2fb01b77c954b26259d5fc6763"
                )
            )
        )
        put(
            "fetchLibraryTracks",
            SpotifyHashEntry(
                hash = "087278b20b743578a6262c2b0b4bcd20d879c503cc359a2285baf083ef944240"
            )
        )
        put(
            "getAlbum",
            SpotifyHashEntry(
                hash = "0b6ce3511e1b02e4a40fa95440f992acbe85080eb308af9194322d708fc1914f",
                fallbackHashes = listOf("b9bfabef66ed756e5e13f68a942deb60bd4125ec1f1be8cc42769dc0259b4b10")
            )
        )
        put(
            "searchDesktop",
            SpotifyHashEntry(
                hash = "d9f785900f0710b31c07818d617f4f7600c1e21217e80f5b043d1e78d74e6026",
                fallbackHashes = listOf("4801118d4a100f756e833d33984436a3899cff359c532f8fd3aaf174b60b3b49")
            )
        )
        put(
            "queryArtistOverview",
            SpotifyHashEntry(
                hash = "eafb1620d783ece118e72fbfede2b0064483e029d3c1aafafa1c2de0e25a89e7",
                fallbackHashes = listOf(
                    "7f86ff63e38c24973a2842b672abe44c910c1973978dc8a4a0cb648edef34527",
                    "5b9e64f43843fa3a9b6a98543600299b0a2cbbbccfdcdcef2402eb9c1017ca4c"
                )
            )
        )
        put(
            "home",
            SpotifyHashEntry(
                hash = "b15801631eddd11480e2ffff75f2e7e68678c3f2fa4e9893829ee6b7dff1ff0b",
                fallbackHashes = listOf("3357ffed7961629ba92b4e0a41514e4d5004a14355c964c23ce442205c9e44a1")
            )
        )
        put(
            "homeSection",
            SpotifyHashEntry(
                hash = "b15801631eddd11480e2ffff75f2e7e68678c3f2fa4e9893829ee6b7dff1ff0b",
                fallbackHashes = listOf("d62af2714f2623c923cc9eeca4b9545b4363abaa9188a9e94e2b63b823419a2c")
            )
        )
        put(
            "queryWhatsNewFeed",
            SpotifyHashEntry(
                hash = "d889c8c936ab192af8ced595427f5ba2acdf63478fdc0a181c8d477f8322630e",
                fallbackHashes = listOf("3b53dede3c6054e8b7c962dd280eb6761c5d1c82b06b039f4110d76a62b4966b")
            )
        )
        put(
            "recents",
            SpotifyHashEntry(
                hash = "94be830be40f0f3759ef83a4ea6e4dd1bef1f6108f7502c11ee1fa7fb1bb1658"
            )
        )
    }

    fun allOperations(): Map<String, SpotifyHashEntry> = HashMap(entries)

    fun candidatesFor(operationName: String): List<String> {
        val entry = entries[operationName] ?: return emptyList()
        return (listOf(entry.hash) + entry.fallbackHashes)
            .filter { isValidSha256(it) }
            .distinct()
    }

    fun update(operationName: String, hash: String, previousHash: String? = null) {
        val cleanHash = hash.trim().lowercase()
        if (!isValidSha256(cleanHash)) return
        val old = entries[operationName]
        val fallbacks = buildList {
            previousHash?.trim()?.lowercase()?.takeIf { isValidSha256(it) && it != cleanHash }?.let { add(it) }
            old?.hash?.takeIf { isValidSha256(it) && it != cleanHash }?.let { add(it) }
            old?.fallbackHashes?.forEach { h ->
                if (isValidSha256(h) && h != cleanHash) add(h)
            }
        }.distinct().take(4)
        entries[operationName] = SpotifyHashEntry(
            hash = cleanHash,
            fallbackHashes = fallbacks
        )
    }

    fun promote(operationName: String, winningHash: String) {
        val current = entries[operationName] ?: return
        if (current.hash == winningHash) return
        update(operationName, winningHash)
    }

    /**
     * Fetches Spotify's live public web-player JS bundle and refreshes all persisted query hashes.
     * Rate-limited by [BUNDLE_REFRESH_COOLDOWN_NANOS] so concurrent PersistedQueryNotFound errors
     * only trigger a single fetch.
     */
    suspend fun refreshFromWebPlayerBundle(
        httpClient: OkHttpClient,
        force: Boolean = false
    ): Int = refreshMutex.withLock {
        val now = System.nanoTime()
        if (!force && lastBundleRefreshNanos > 0L && (now - lastBundleRefreshNanos) < BUNDLE_REFRESH_COOLDOWN_NANOS) {
            return@withLock 0
        }
        lastBundleRefreshNanos = now
        withContext(Dispatchers.IO) {
            runCatching {
                val htmlReq = Request.Builder()
                    .url(OPEN_SPOTIFY_URL)
                    .get()
                    .header("User-Agent", WEB_UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()
                val html = httpClient.newCall(htmlReq).awaitResponse().use { resp ->
                    if (!resp.isSuccessful) return@runCatching 0
                    resp.body?.string().orEmpty()
                }
                val bundleUrl = WEB_PLAYER_SCRIPT_REGEX.find(html)?.value ?: return@runCatching 0
                val jsReq = Request.Builder()
                    .url(bundleUrl)
                    .get()
                    .header("User-Agent", WEB_UA)
                    .header("Accept", "application/javascript, */*")
                    .build()
                val jsBody = httpClient.newCall(jsReq).awaitResponse().use { resp ->
                    if (!resp.isSuccessful) return@runCatching 0
                    resp.body?.string().orEmpty()
                }
                val extracted = extractHashesFromBundle(jsBody)
                var updated = 0
                extracted.forEach { (op, hash) ->
                    val existing = entries[op]?.hash
                    if (existing != hash) {
                        update(op, hash)
                        updated++
                    }
                }
                updated
            }.getOrDefault(0)
        }
    }

    companion object {
        private const val OPEN_SPOTIFY_URL = "https://open.spotify.com/"
        private const val BUNDLE_REFRESH_COOLDOWN_NANOS = 15L * 60L * 1_000_000_000L
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        private val SHA256_REGEX = Regex("^[a-f0-9]{64}$")
        private val WEB_PLAYER_SCRIPT_REGEX = Regex(
            """https://open\.spotifycdn\.com/cdn/build/web-player/web-player\.[a-f0-9]+\.js"""
        )
        private val PERSISTED_QUERY_REGEX = Regex(
            """"([A-Za-z0-9_]+)","(?:query|mutation)","([a-f0-9]{64})""""
        )

        fun isValidSha256(value: String): Boolean = SHA256_REGEX.matches(value)

        fun extractHashesFromBundle(bundleJs: String): Map<String, String> {
            if (bundleJs.isBlank()) return emptyMap()
            val result = LinkedHashMap<String, String>()
            for (match in PERSISTED_QUERY_REGEX.findAll(bundleJs)) {
                val op = match.groupValues[1]
                val hash = match.groupValues[2].lowercase()
                if (op.isNotBlank() && isValidSha256(hash) && !result.containsKey(op)) {
                    result[op] = hash
                }
            }
            return result
        }
    }
}
