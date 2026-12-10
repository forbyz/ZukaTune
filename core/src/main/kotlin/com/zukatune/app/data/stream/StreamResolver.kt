package com.zukatune.app.data.stream

import com.zukatune.app.data.innertube.InnerTubeClient
import com.zukatune.app.data.innertube.PlayerClientProfile
import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.model.AudioQuality
import com.zukatune.app.model.ResolvedStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level
import java.util.logging.Logger

class UnplayableStreamException(
    val videoId: String,
    message: String
) : IOException(message)

/**
 * High-speed, zero-WebView YouTube audio stream resolver.
 *
 * Resolution chain:
 *   1. In-memory LruCache (64 entries, validates `expire` with 60s safety margin)
 *   2. Direct InnerTube `VISIONOS`
 *   3. Direct InnerTube `ANDROID_VR`
 *   4. Direct InnerTube `IOS`
 *   5. Lazy NewPipeExtractor fallback (ONLY initialized if direct clients fail or require JS decipher)
 */
class StreamResolver(
    private val innerTube: InnerTubeClient,
    private val httpClient: OkHttpClient = NetworkClient.okHttpClient
) {
    private sealed interface DirectClientOutcome {
        data class Success(val stream: ResolvedStream) : DirectClientOutcome
        data class DefinitiveUnplayable(val reason: String) : DirectClientOutcome
        data object RetryableFailure : DirectClientOutcome
    }

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, ResolvedStream>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ResolvedStream>?): Boolean =
            size > 64
    }
    private val unplayableVideos = ConcurrentHashMap<String, Long>()
    private val inFlight = ConcurrentHashMap<String, Deferred<ResolvedStream?>>()
    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var newPipeInitialized = false
    private val newPipeLock = Any()

    fun isKnownUnplayable(videoId: String): Boolean {
        if (videoId.isBlank()) return false
        val markedAt = unplayableVideos[videoId] ?: return false
        if (System.currentTimeMillis() - markedAt > UNPLAYABLE_TTL_MS) {
            unplayableVideos.remove(videoId, markedAt)
            return false
        }
        return true
    }

    fun markUnplayable(videoId: String) {
        if (videoId.isBlank()) return
        val now = System.currentTimeMillis()
        if (unplayableVideos.size >= MAX_UNPLAYABLE_ENTRIES) {
            unplayableVideos.entries.removeIf { (_, ts) -> now - ts > UNPLAYABLE_TTL_MS }
            while (unplayableVideos.size >= MAX_UNPLAYABLE_ENTRIES) {
                val oldestKey = unplayableVideos.minByOrNull { it.value }?.key ?: break
                unplayableVideos.remove(oldestKey)
            }
        }
        unplayableVideos[videoId] = now
    }

    fun getCached(videoId: String, quality: AudioQuality): ResolvedStream? {
        val key = cacheKey(videoId, quality)
        val cached = synchronized(cacheLock) { cache[key] } ?: return null
        if (cached.isExpired()) {
            synchronized(cacheLock) { cache.remove(key) }
            return null
        }
        return cached
    }

    fun invalidate(videoId: String) {
        unplayableVideos.remove(videoId)
        synchronized(cacheLock) {
            AudioQuality.entries.forEach { q ->
                cache.remove(cacheKey(videoId, q))
            }
        }
    }

    fun preloadNext(videoId: String, quality: AudioQuality) {
        if (videoId.isBlank()) return
        if (getCached(videoId, quality) != null) return
        preloadScope.launch {
            runCatching { resolve(videoId, quality) }
        }
    }

    suspend fun resolve(
        videoId: String,
        quality: AudioQuality = AudioQuality.HIGH,
        excludeClients: Set<String> = emptySet()
    ): ResolvedStream? {
        if (excludeClients.isEmpty()) {
            getCached(videoId, quality)?.let { return it }
            if (isKnownUnplayable(videoId)) return null
        }

        val key = if (excludeClients.isEmpty()) {
            cacheKey(videoId, quality)
        } else {
            "${cacheKey(videoId, quality)}:ex=${excludeClients.sorted().joinToString(",")}"
        }
        inFlight[key]?.let { existing ->
            return existing.await()
        }

        val deferred = CompletableDeferred<ResolvedStream?>()
        val prev = inFlight.putIfAbsent(key, deferred)
        if (prev != null) {
            return prev.await()
        }

        return try {
            val startMs = System.currentTimeMillis()
            val resolved = withContext(Dispatchers.IO) {
                resolveInternal(videoId, quality, excludeClients)
            }
            if (resolved != null) {
                synchronized(cacheLock) { cache[cacheKey(videoId, quality)] = resolved }
                logger.info(
                    "Resolved $videoId via ${resolved.sourceClient} (${resolved.mimeType}, ${resolved.bitrate / 1000}kbps) in ${System.currentTimeMillis() - startMs}ms"
                )
            } else {
                logger.warning("Failed to resolve stream for $videoId after ${System.currentTimeMillis() - startMs}ms")
            }
            deferred.complete(resolved)
            resolved
        } catch (t: Throwable) {
            deferred.complete(null)
            logger.log(Level.SEVERE, "Stream resolution error for $videoId", t)
            null
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    private suspend fun resolveInternal(
        videoId: String,
        quality: AudioQuality,
        excludeClients: Set<String>
    ): ResolvedStream? {
        val directClients = listOf(
            InnerTubeClient.CLIENT_VISIONOS,
            InnerTubeClient.CLIENT_ANDROID_VR,
            InnerTubeClient.CLIENT_IOS
        ).filterNot { it.id in excludeClients }

        var definitiveUnplayableCount = 0
        for (profile in directClients) {
            when (val outcome = tryDirectClient(videoId, profile, quality)) {
                is DirectClientOutcome.Success -> return outcome.stream
                is DirectClientOutcome.DefinitiveUnplayable -> definitiveUnplayableCount++
                DirectClientOutcome.RetryableFailure -> Unit
            }
        }

        if (definitiveUnplayableCount >= 2) {
            markUnplayable(videoId)
            return null
        }

        // Lazy fallback to NewPipeExtractor only when all direct clients fail or return ciphered streams
        if ("NEWPIPE_LAZY" in excludeClients) return null
        return tryLazyNewPipeFallback(videoId, quality)
    }

    private suspend fun tryDirectClient(
        videoId: String,
        profile: PlayerClientProfile,
        quality: AudioQuality
    ): DirectClientOutcome {
        val response = innerTube.fetchPlayerResponse(videoId, profile) ?: return DirectClientOutcome.RetryableFailure
        val playabilityObj = response["playabilityStatus"] as? JsonObject
        val status = playabilityObj
            ?.get("status")
            ?.let { (it as? JsonPrimitive)?.contentOrNull }
        val reason = playabilityObj
            ?.get("reason")
            ?.let { (it as? JsonPrimitive)?.contentOrNull }

        if (status != "OK") {
            return if (isDefinitiveUnplayable(status, reason)) {
                DirectClientOutcome.DefinitiveUnplayable(reason.orEmpty())
            } else {
                DirectClientOutcome.RetryableFailure
            }
        }

        val streamingData = response["streamingData"] as? JsonObject ?: return DirectClientOutcome.RetryableFailure
        val adaptiveFormats = streamingData["adaptiveFormats"] as? JsonArray ?: return DirectClientOutcome.RetryableFailure

        val candidates = mutableListOf<AudioCandidate>()
        for (el in adaptiveFormats) {
            val fmt = el as? JsonObject ?: continue
            val mimeType = (fmt["mimeType"] as? JsonPrimitive)?.contentOrNull ?: continue
            if (!mimeType.startsWith("audio/")) continue
            val url = (fmt["url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: continue
            val itag = (fmt["itag"] as? JsonPrimitive)?.intOrNull ?: 0
            val bitrate = (fmt["bitrate"] as? JsonPrimitive)?.intOrNull ?: 0
            val contentLength = (fmt["contentLength"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
                ?: (fmt["contentLength"] as? JsonPrimitive)?.longOrNull
                ?: -1L

            candidates.add(
                AudioCandidate(
                    itag = itag,
                    url = url,
                    mimeType = mimeType.substringBefore(";").trim(),
                    fullMimeType = mimeType,
                    bitrate = bitrate,
                    contentLength = contentLength
                )
            )
        }

        val chosen = pickBestAudioFormat(candidates, quality) ?: return DirectClientOutcome.RetryableFailure
        return DirectClientOutcome.Success(
            ResolvedStream(
                videoId = videoId,
                url = chosen.url,
                mimeType = chosen.mimeType,
                bitrate = chosen.bitrate,
                contentLength = chosen.contentLength,
                expiresAtEpochSec = extractExpireParam(chosen.url),
                userAgent = profile.userAgent,
                sourceClient = profile.id
            )
        )
    }

    private fun tryLazyNewPipeFallback(videoId: String, quality: AudioQuality): ResolvedStream? {
        return try {
            ensureNewPipeInitialized()
            val extractor = ServiceList.YouTube.getStreamExtractor(
                "https://www.youtube.com/watch?v=$videoId"
            )
            extractor.fetchPage()
            val candidates = extractor.audioStreams
                .mapNotNull { stream ->
                    val url = stream.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val mime = stream.format?.mimeType ?: "audio/mp4"
                    AudioCandidate(
                        itag = stream.itag,
                        url = url,
                        mimeType = mime,
                        fullMimeType = mime,
                        bitrate = if (stream.averageBitrate > 0) stream.averageBitrate * 1000 else stream.bitrate,
                        contentLength = -1L
                    )
                }

            val chosen = pickBestAudioFormat(candidates, quality) ?: return null
            ResolvedStream(
                videoId = videoId,
                url = chosen.url,
                mimeType = chosen.mimeType,
                bitrate = chosen.bitrate,
                contentLength = chosen.contentLength,
                expiresAtEpochSec = extractExpireParam(chosen.url),
                userAgent = NEWPIPE_USER_AGENT,
                sourceClient = "NEWPIPE_LAZY"
            )
        } catch (t: Throwable) {
            if (isDefinitiveUnplayable("UNPLAYABLE", t.message)) {
                markUnplayable(videoId)
            }
            logger.warning("Lazy NewPipe fallback failed for $videoId: ${t.message}")
            null
        }
    }

    private fun ensureNewPipeInitialized() {
        if (newPipeInitialized) return
        synchronized(newPipeLock) {
            if (!newPipeInitialized) {
                NewPipe.init(SharedOkHttpDownloader(httpClient))
                newPipeInitialized = true
            }
        }
    }

    data class AudioCandidate(
        val itag: Int,
        val url: String,
        val mimeType: String,
        val fullMimeType: String,
        val bitrate: Int,
        val contentLength: Long
    ) {
        val isOpus: Boolean get() = fullMimeType.contains("opus", ignoreCase = true) || mimeType.contains("webm")
    }

    private fun cacheKey(videoId: String, quality: AudioQuality): String = "$videoId:${quality.name}"

    private class SharedOkHttpDownloader(
        private val client: OkHttpClient
    ) : Downloader() {
        @Throws(IOException::class, ReCaptchaException::class)
        override fun execute(request: NpRequest): NpResponse {
            val dataToSend = request.dataToSend()
            val method = request.httpMethod()
            val headersMap = mutableMapOf<String, String>()
            request.headers().forEach { (k, values) ->
                if (!values.isNullOrEmpty()) {
                    headersMap[k] = values.joinToString(", ")
                }
            }
            if (!headersMap.containsKey("User-Agent")) {
                headersMap["User-Agent"] = NEWPIPE_USER_AGENT
            }

            val reqBody = when {
                dataToSend != null -> {
                    val ct = headersMap["Content-Type"]?.toMediaTypeOrNull()
                    dataToSend.toRequestBody(ct)
                }
                method == "POST" || method == "PUT" -> ByteArray(0).toRequestBody(null)
                else -> null
            }

            val okReq = okhttp3.Request.Builder()
                .url(request.url())
                .headers(headersMap.toHeaders())
                .method(method, reqBody)
                .build()

            client.newCall(okReq).execute().use { resp ->
                if (resp.code == 429) {
                    throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                }
                val bodyString = resp.body?.string()
                return NpResponse(
                    resp.code,
                    resp.message,
                    resp.headers.toMultimap(),
                    bodyString,
                    resp.request.url.toString()
                )
            }
        }
    }

    companion object {
        private const val TAG = "StreamResolver"
        private val logger: Logger = Logger.getLogger(TAG)
        private const val UNPLAYABLE_TTL_MS = 10 * 60 * 1000L
        private const val MAX_UNPLAYABLE_ENTRIES = 256
        private const val NEWPIPE_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
        private val EXPIRE_REGEX = Regex("[?&]expire=(\\d+)")

        private val NON_TERMINAL_UNPLAYABLE_PHRASES = listOf(
            "sign in", "bot", "confirm", "login", "age", "no longer supported", "rate", "too many"
        )
        private val DEFINITIVE_UNPLAYABLE_PHRASES = listOf(
            "not available", "unavailable", "tidak tersedia",
            "private", "pribadi",
            "removed", "dihapus",
            "blocked", "diblokir",
            "copyright", "hak cipta",
            "terminated", "deleted"
        )

        fun isDefinitiveUnplayable(status: String?, reason: String?): Boolean {
            val st = status?.trim()?.uppercase()
            if (st != "UNPLAYABLE" && st != "ERROR") return false
            val msg = reason?.trim()?.lowercase().orEmpty()
            if (msg.isEmpty()) return false
            if (NON_TERMINAL_UNPLAYABLE_PHRASES.any { it in msg }) return false
            return DEFINITIVE_UNPLAYABLE_PHRASES.any { it in msg }
        }

        fun pickBestAudioFormat(
            candidates: List<AudioCandidate>,
            quality: AudioQuality
        ): AudioCandidate? {
            if (candidates.isEmpty()) return null
            return when (quality) {
                AudioQuality.LOW -> {
                    candidates.minWithOrNull(
                        compareBy<AudioCandidate> {
                            // Prefer ~48-75kbps (e.g. opus 249 / m4a 139)
                            kotlin.math.abs(it.bitrate - 56_000)
                        }.thenBy { if (it.isOpus) 0 else 1 }
                    )
                }
                AudioQuality.MEDIUM -> {
                    candidates.minWithOrNull(
                        compareBy<AudioCandidate> {
                            kotlin.math.abs(it.bitrate - 128_000)
                        }.thenBy { if (it.isOpus) 1 else 0 } // m4a 140 / opus 250
                    )
                }
                AudioQuality.HIGH -> {
                    candidates.maxWithOrNull(
                        compareBy<AudioCandidate> { it.bitrate }
                            .thenBy { if (it.isOpus) 1 else 0 }
                    )
                }
            }
        }

        fun extractExpireParam(url: String): Long {
            val match = EXPIRE_REGEX.find(url)
            val parsed = match?.groupValues?.getOrNull(1)?.toLongOrNull()
            return parsed ?: (System.currentTimeMillis() / 1000L + 5L * 3600L)
        }
    }
}
