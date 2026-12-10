package com.zukatune.app.data.spotify

import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.network.awaitResponse
import com.zukatune.app.model.SpotifyToken
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

class SpotifyAuthException(
    val statusCode: Int,
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

class SpotifyAuthClient(
    private val httpClient: OkHttpClient = NetworkClient.okHttpClient
) {
    @Serializable
    private data class NuanceConfig(
        val s: String = "",
        val v: Int = 0
    )

    @Serializable
    private data class ServerTimePayload(
        val serverTime: Long = 0L
    )

    @Serializable
    private data class WebTokenPayload(
        val accessToken: String = "",
        val accessTokenExpirationTimestampMs: Long = 0L,
        val isAnonymous: Boolean = false
    )

    private data class CachedNuance(
        val config: NuanceConfig,
        val fetchedAtNanos: Long
    )

    private val nuanceMutex = Mutex()
    private val tokenMutex = Mutex()
    private val spTMutex = Mutex()
    private var cachedNuance: CachedNuance? = null
    private var cachedSpDc: String? = null
    private var cachedToken: SpotifyToken? = null
    @Volatile
    private var cachedSpT: String? = null

    fun invalidateToken() {
        cachedToken = null
        cachedSpDc = null
        cachedSpT = null
    }

    suspend fun getOrFetchSpT(spDc: String, spKey: String = ""): String {
        cachedSpT?.takeIf { it.isNotBlank() }?.let { return it }
        return spTMutex.withLock {
            cachedSpT?.takeIf { it.isNotBlank() }?.let { return@withLock it }
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    val cookieHeader = buildCookieHeader(spDc = spDc, spKey = spKey)
                    val req = Request.Builder()
                        .url(OPEN_SPOTIFY_URL)
                        .get()
                        .header("User-Agent", DESKTOP_UA)
                        .header("Accept", "text/html,application/xhtml+xml")
                        .apply {
                            if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader)
                        }
                        .build()
                    httpClient.newCall(req).awaitResponse().use { resp ->
                        extractCookieValue(resp.headers("Set-Cookie"), "sp_t")
                    }
                }.getOrNull().orEmpty()
            }
            if (fetched.isNotBlank()) {
                cachedSpT = fetched
            }
            fetched
        }
    }

    suspend fun getValidAccessToken(
        spDc: String,
        spKey: String = "",
        forceRefresh: Boolean = false
    ): SpotifyToken = tokenMutex.withLock {
        val current = cachedToken
        if (!forceRefresh && current != null && cachedSpDc == spDc && !current.isExpired()) {
            return@withLock current
        }

        val fresh = exchangeCookieForToken(spDc = spDc, spKey = spKey)
        cachedSpDc = spDc
        cachedToken = fresh
        fresh
    }

    suspend fun exchangeCookieForToken(
        spDc: String,
        spKey: String = ""
    ): SpotifyToken {
        val cleanDc = spDc.trim()
        if (cleanDc.isBlank()) {
            throw SpotifyAuthException(401, "Cookie sp_dc kosong")
        }

        return withContext(Dispatchers.IO) {
            val nuance = fetchNuanceConfig()
            val serverTimeSec = fetchServerTimeSec()
            val totp = computeTotp(nuance.s, serverTimeSec)

            val url = buildString {
                append(TOKEN_ENDPOINT)
                append("?reason=transport")
                append("&productType=web-player")
                append("&totp=").append(totp)
                append("&totpServer=").append(totp)
                append("&totpVer=").append(nuance.v)
            }

            val cookieHeader = buildString {
                append("sp_dc=").append(cleanDc)
                if (spKey.isNotBlank()) {
                    append("; sp_key=").append(spKey.trim())
                }
            }

            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "en")
                .header("Cookie", cookieHeader)
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .build()

            val (code, body, setCookies) = executeTextRequestWithCookies(req)
            extractCookieValue(setCookies, "sp_t")?.takeIf { it.isNotBlank() }?.let {
                cachedSpT = it
            }
            if (code == 401 || code == 403) {
                throw SpotifyAuthException(code, "Sesi Spotify tidak valid atau kedaluwarsa ($code)")
            }
            if (code !in 200..299) {
                throw SpotifyAuthException(code, "Gagal meminta token Spotify ($code)")
            }

            val parsed = NetworkClient.json.decodeFromString<WebTokenPayload>(body)
            if (parsed.isAnonymous || parsed.accessToken.isBlank()) {
                throw SpotifyAuthException(401, "Token Spotify anonim — cookie sp_dc kedaluwarsa")
            }
            val fallbackExpiry = System.currentTimeMillis() + 50 * 60_000L
            SpotifyToken(
                accessToken = parsed.accessToken,
                expiresAtMs = parsed.accessTokenExpirationTimestampMs.takeIf { it > 0L } ?: fallbackExpiry
            )
        }
    }

    private suspend fun fetchNuanceConfig(): NuanceConfig = nuanceMutex.withLock {
        val nowNanos = System.nanoTime()
        val cached = cachedNuance
        if (cached != null && (nowNanos - cached.fetchedAtNanos) < NUANCE_TTL_NANOS) {
            return@withLock cached.config
        }
        try {
            val req = Request.Builder()
                .url(NUANCE_GIST_URL)
                .get()
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .build()
            val (code, body) = executeTextRequest(req)
            if (code !in 200..299) {
                throw SpotifyAuthException(code, "Gagal memuat konfigurasi TOTP Spotify ($code)")
            }
            val list = NetworkClient.json.decodeFromString<List<NuanceConfig>>(body)
            val best = list
                .asSequence()
                .filter { it.v > 0 && isValidBase32(it.s) }
                .maxByOrNull { it.v }
                ?: throw SpotifyAuthException(503, "Konfigurasi TOTP Spotify kosong")
            cachedNuance = CachedNuance(best, nowNanos)
            best
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            cached?.config ?: throw (t as? SpotifyAuthException ?: SpotifyAuthException(503, "Gagal memuat secret TOTP", t))
        }
    }

    private suspend fun fetchServerTimeSec(): Long {
        val req = Request.Builder()
            .url(SERVER_TIME_ENDPOINT)
            .get()
            .header("User-Agent", DESKTOP_UA)
            .header("Accept", "application/json")
            .build()
        val (code, body) = executeTextRequest(req)
        if (code !in 200..299) {
            throw SpotifyAuthException(code, "Server waktu Spotify tidak merespons ($code)")
        }
        val payload = NetworkClient.json.decodeFromString<ServerTimePayload>(body)
        return payload.serverTime.takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
    }

    private suspend fun executeTextRequest(request: Request): Pair<Int, String> {
        val resp = httpClient.newCall(request).awaitResponse()
        return resp.use { r ->
            r.code to r.body?.string().orEmpty()
        }
    }

    private suspend fun executeTextRequestWithCookies(request: Request): Triple<Int, String, List<String>> {
        val resp = httpClient.newCall(request).awaitResponse()
        return resp.use { r ->
            Triple(r.code, r.body?.string().orEmpty(), r.headers("Set-Cookie"))
        }
    }

    private fun buildCookieHeader(spDc: String, spKey: String): String = buildString {
        val cleanDc = spDc.trim()
        if (cleanDc.isNotEmpty()) append("sp_dc=").append(cleanDc)
        val cleanKey = spKey.trim()
        if (cleanKey.isNotEmpty()) {
            if (isNotEmpty()) append("; ")
            append("sp_key=").append(cleanKey)
        }
    }

    companion object {
        const val LOGIN_URL = "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
        private const val OPEN_SPOTIFY_URL = "https://open.spotify.com/"
        private const val TOKEN_ENDPOINT = "https://open.spotify.com/api/token"
        private const val SERVER_TIME_ENDPOINT = "https://open.spotify.com/api/server-time"
        private const val NUANCE_GIST_URL =
            "https://gist.githubusercontent.com/sonic-liberation/22ed9c6ba463899e933427f7de1f0eef/raw/nuances.json"
        private const val NUANCE_TTL_NANOS = 5 * 60 * 1_000_000_000L
        private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

        fun extractCookieValue(setCookieHeaders: List<String>, cookieName: String): String? {
            val prefix = "$cookieName="
            for (header in setCookieHeaders) {
                val firstPair = header.substringBefore(';').trim()
                if (firstPair.startsWith(prefix, ignoreCase = false)) {
                    val value = firstPair.substring(prefix.length).trim()
                    if (value.isNotEmpty()) return value
                }
            }
            return null
        }

        fun isValidBase32(secret: String): Boolean =
            secret.isNotBlank() && secret.all { ch -> ch == '=' || ch.uppercaseChar() in BASE32_ALPHABET }

        fun computeTotp(secret: String, serverTimeSec: Long): String {
            val key = decodeBase32(secret)
            val timeStep = floor(serverTimeSec.toDouble() / 30.0).toLong()
            val timeBytes = ByteArray(8)
            var v = timeStep
            for (i in 7 downTo 0) {
                timeBytes[i] = (v and 0xFF).toByte()
                v = v ushr 8
            }
            val mac = Mac.getInstance("HmacSHA1")
            mac.init(SecretKeySpec(key, "HmacSHA1"))
            val digest = mac.doFinal(timeBytes)
            val offset = digest[digest.lastIndex].toInt() and 0x0F
            val binary = ((digest[offset].toInt() and 0x7F) shl 24) or
                ((digest[offset + 1].toInt() and 0xFF) shl 16) or
                ((digest[offset + 2].toInt() and 0xFF) shl 8) or
                (digest[offset + 3].toInt() and 0xFF)
            val otp = binary % 1_000_000
            return otp.toString().padStart(6, '0')
        }

        private fun decodeBase32(input: String): ByteArray {
            val clean = input.uppercase().replace("=", "")
            val out = ArrayList<Byte>(clean.length)
            var buffer = 0
            var bitsLeft = 0
            for (c in clean) {
                val idx = BASE32_ALPHABET.indexOf(c)
                if (idx < 0) continue
                buffer = (buffer shl 5) or idx
                bitsLeft += 5
                if (bitsLeft >= 8) {
                    bitsLeft -= 8
                    out.add(((buffer ushr bitsLeft) and 0xFF).toByte())
                }
            }
            return out.toByteArray()
        }
    }
}
