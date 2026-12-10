package com.zukatune.app.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.zukatune.app.AppContainer
import com.zukatune.app.PlaybackQueueBridge
import com.zukatune.app.QueueRemoval
import com.zukatune.app.ZukaTuneApp
import com.zukatune.app.MainActivity
import com.zukatune.app.data.db.PlayEventEntity
import com.zukatune.app.data.innertube.VideoContentClassifier
import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.stream.ChunkedAudioDataSource
import com.zukatune.app.data.stream.UnplayableStreamException
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.CacheRetentionPolicy
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.NextResult
import com.zukatune.app.model.QueueMode
import com.zukatune.app.model.RelatedContext
import com.zukatune.app.model.RelatedPlaylistRef
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Low-RAM Media3 Foreground Playback Service (v2.1).
 *
 * - Balanced DefaultLoadControl: 30s minBuffer / 60s maxBuffer / 1s playback / 2.5s rebuffer / 15s backBuffer
 * - KeyInjecting ResolvingDataSource -> SimpleCache (100 MB LRU, FLAG_IGNORE_CACHE_ON_ERROR)
 *   -> StreamResolver ResolvingDataSource -> ChunkedAudioDataSource (Keep-Alive + 512KB->2MB + Retry)
 * - Cross-client fallback (403/410/429), transient IO/5xx recovery, NetworkCallback auto-resume,
 *   shuffle-aware preload, session-scoped genre-coherent Auto-Radio, and offset-aware Notification Lyrics.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var notificationLyricsManager: NotificationLyricsManager? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Session-scoped Auto-Radio state (reset whenever QueueSession.sessionId changes)
    private var radioJob: Job? = null
    private var activeSessionId: Long = -1L
    private var sessionRadioSeedVideoId: String? = null
    private var sessionContinuationToken: String? = null
    private var sessionAutomixPlaylistId: String? = null
    private var sessionRelatedContext: RelatedContext? = null
    private var sessionRelatedFetched: Boolean = false
    private var sessionInitialSeedFetched: Boolean = false
    private val sessionFetchedKeys = HashSet<String>()
    private val sessionCandidateBuffer = mutableListOf<RadioCandidate>()
    private val sessionFetchedArtistIds = HashSet<String>()
    private val sessionFetchedPlaylistIds = HashSet<String>()
    private val sessionReanchoredVideoIds = HashSet<String>()
    private val sessionVerifiedAnchorSongs = ArrayDeque<Song>()

    // Track last resolved source client + clients excluded due to CDN 403/410/429 errors per track
    private val lastSourceClientByVideo = ConcurrentHashMap<String, String>()
    private val failedClientsByVideo = ConcurrentHashMap<String, MutableSet<String>>()
    private val transientRetriesByVideo = ConcurrentHashMap<String, Int>()
    private val failedFallbackVideoIdsByEntry = ConcurrentHashMap<String, MutableSet<String>>()
    private var recoveryJob: Job? = null
    private var pendingNetworkRecovery: Boolean = false
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var transitionTimestampMs: Long = 0L

    // Thread-safe playback tracking anchor so Dispatchers.IO never accesses ExoPlayer off main thread
    @Volatile private var trackedVideoId: String? = null
    @Volatile private var trackedAnchorPosMs: Long = 0L
    @Volatile private var trackedAnchorWallMs: Long = 0L
    @Volatile private var trackedIsPlaying: Boolean = false
    @Volatile private var trackedDurationMs: Long = 0L

    // Real active play-time tracker for Recap play_events (>= 10s threshold)
    private var recapSong: Song? = null
    private var recapAccumulatedMs: Long = 0L
    private var recapSegmentStartWallMs: Long = 0L

    private fun pauseRecapSegment() {
        if (recapSegmentStartWallMs > 0L) {
            recapAccumulatedMs += (SystemClock.elapsedRealtime() - recapSegmentStartWallMs).coerceAtLeast(0L)
            recapSegmentStartWallMs = 0L
        }
    }

    private fun flushRecapEventIfEligible(container: AppContainer, detachedOnDestroy: Boolean = false) {
        pauseRecapSegment()
        val finishedSong = recapSong
        val totalPlayedMs = recapAccumulatedMs
        recapSong = null
        recapAccumulatedMs = 0L
        recapSegmentStartWallMs = 0L

        if (finishedSong != null && finishedSong.videoId.isNotBlank() && totalPlayedMs >= MIN_RECAP_PLAY_MS) {
            val event = PlayEventEntity(
                videoId = finishedSong.videoId,
                title = finishedSong.title,
                artist = finishedSong.artist,
                album = finishedSong.album,
                thumbnailUrl = finishedSong.thumbnailUrl,
                timestampMs = System.currentTimeMillis(),
                playTimeMs = totalPlayedMs
            )
            if (detachedOnDestroy) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching { container.database.recapDao().insertEvent(event) }
                }
            } else {
                serviceScope.launch(Dispatchers.IO) {
                    runCatching { container.database.recapDao().insertEvent(event) }
                }
            }
        }
    }

    // Strict cache-retention tracker: requires full unskipped duration (>= 3x) unless liked or manually downloaded
    private var cacheTrackId: String? = null
    private var cacheTrackIsLocal: Boolean = false
    private var cacheTrackStartedNearZero: Boolean = false
    private var cacheTrackWasSeeked: Boolean = false
    private var cacheTrackAccumulatedMs: Long = 0L
    private var cacheTrackSegmentStartWallMs: Long = 0L
    private var cacheTrackDurationMs: Long = 0L

    private fun pauseCacheTrackSegment() {
        if (cacheTrackSegmentStartWallMs > 0L) {
            cacheTrackAccumulatedMs += (SystemClock.elapsedRealtime() - cacheTrackSegmentStartWallMs).coerceAtLeast(0L)
            cacheTrackSegmentStartWallMs = 0L
        }
    }

    private fun startCacheTrackerFor(song: Song, startPosMs: Long, durationMs: Long, isPlaying: Boolean) {
        cacheTrackId = song.videoId
        cacheTrackIsLocal = song.isLocalFile
        cacheTrackStartedNearZero = startPosMs <= CacheRetentionPolicy.START_TOLERANCE_MS
        cacheTrackWasSeeked = false
        cacheTrackAccumulatedMs = 0L
        cacheTrackSegmentStartWallMs = if (isPlaying) SystemClock.elapsedRealtime() else 0L
        cacheTrackDurationMs = durationMs
    }

    private fun clearCacheTracker() {
        cacheTrackId = null
        cacheTrackIsLocal = false
        cacheTrackStartedNearZero = false
        cacheTrackWasSeeked = false
        cacheTrackAccumulatedMs = 0L
        cacheTrackSegmentStartWallMs = 0L
        cacheTrackDurationMs = 0L
    }

    private fun finalizeCacheTrack(
        container: AppContainer,
        reachedNaturalEnd: Boolean,
        nextActiveVideoId: String? = null,
        detached: Boolean = false
    ) {
        pauseCacheTrackSegment()
        val finishedId = cacheTrackId
        val wasLocal = cacheTrackIsLocal
        val startedNearZero = cacheTrackStartedNearZero
        val wasSeeked = cacheTrackWasSeeked
        val playedMs = cacheTrackAccumulatedMs
        val durMs = cacheTrackDurationMs
        clearCacheTracker()

        if (finishedId.isNullOrBlank() || wasLocal) return
        if (container.isCachingDisabled()) return

        val qualified = CacheRetentionPolicy.qualifiesAsFullUnskippedPlay(
            startedNearZero = startedNearZero,
            wasSeekedOrSkipped = wasSeeked,
            reachedNaturalEnd = reachedNaturalEnd,
            accumulatedPlayMs = playedMs,
            durationMs = durMs
        )
        if (qualified) {
            container.incrementFullPlayCount(finishedId)
        }

        if (finishedId == nextActiveVideoId) return

        if (detached) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                delay(150L)
                runCatching { container.evictSongCacheIfNotEligible(finishedId) }
            }
        } else {
            serviceScope.launch(Dispatchers.IO) {
                delay(150L)
                runCatching { container.evictSongCacheIfNotEligible(finishedId) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val container = (application as ZukaTuneApp).container
        val lyricsNotifier = NotificationLyricsManager(this, container, serviceScope)
        notificationLyricsManager = lyricsNotifier

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 1_000,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500
            )
            .setBackBuffer(
                /* backBufferDurationMs = */ 15_000,
                /* retainBackBufferFromKeyframe = */ false
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val chunkedFactory = ChunkedAudioDataSource.Factory(
            callFactory = NetworkClient.streamingOkHttpClient
        )

        val resolvingUpstreamFactory = ResolvingDataSource.Factory(chunkedFactory) { dataSpec: DataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme != MediaItemMapper.STREAM_SCHEME) {
                return@Factory dataSpec
            }
            val videoId = uri.lastPathSegment?.takeIf { it.isNotBlank() }
                ?: throw IOException("Video ID kosong")

            val quality = container.audioQuality.value
            val excluded = failedClientsByVideo[videoId]?.toSet().orEmpty()
            val resolved = runBlocking {
                container.streamResolver.resolve(videoId, quality, excludeClients = excluded)
            } ?: run {
                if (container.streamResolver.isKnownUnplayable(videoId)) {
                    throw UnplayableStreamException(videoId, "Audio tidak tersedia untuk $videoId")
                } else {
                    throw IOException("Gagal memuat stream audio untuk $videoId")
                }
            }

            lastSourceClientByVideo[videoId] = resolved.sourceClient
            val headers = buildMap {
                put("User-Agent", resolved.userAgent)
                if (resolved.contentLength > 0L) {
                    put(ChunkedAudioDataSource.HEADER_CONTENT_LENGTH_HINT, resolved.contentLength.toString())
                }
            }
            dataSpec.buildUpon()
                .setUri(Uri.parse(resolved.url))
                .setHttpRequestHeaders(headers)
                .build()
        }

        val cacheFactory = CacheDataSource.Factory()
            .setCache(container.audioCache)
            .setUpstreamDataSourceFactory(resolvingUpstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val keyInjectingFactory = ResolvingDataSource.Factory(cacheFactory) { dataSpec: DataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme != MediaItemMapper.STREAM_SCHEME) {
                return@Factory dataSpec
            }
            val videoId = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: return@Factory dataSpec
            val quality = container.audioQuality.value
            // Utamakan versi yang sudah tersimpan utuh di cache supaya bisa diputar offline.
            val key = container.fullyCachedKeyFor(videoId) ?: "${videoId}_${quality.name}"
            dataSpec.buildUpon()
                .setKey(key)
                .build()
        }

        val cachingAwareFactory = DataSource.Factory {
            if (container.isCachingDisabled()) {
                resolvingUpstreamFactory.createDataSource()
            } else {
                keyInjectingFactory.createDataSource()
            }
        }

        val dataSourceFactory = DefaultDataSource.Factory(this, cachingAwareFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val loadErrorHandlingPolicy = object : DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                if (hasCause<UnplayableStreamException>(loadErrorInfo.exception)) {
                    return C.TIME_UNSET
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }
        }

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            )
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        fun refreshNotificationLyrics() {
            val item = player.currentMediaItem
            val song = item?.let(MediaItemMapper::toSong)
            val isActiveTrack = player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED
            lyricsNotifier.update(
                enabled = container.notificationLyricsEnabled.value,
                song = song,
                isPlaying = player.isPlaying,
                isActiveTrack = isActiveTrack,
                positionProvider = { player.currentPosition },
                durationSecProvider = {
                    val durMs = player.duration
                    if (durMs > 0L) (durMs / 1000L).toInt() else (song?.durationSeconds ?: 0)
                }
            )
        }

        // Observe QueueSession changes to immediately cancel stale Auto-Radio fetches on rapid track switches
        serviceScope.launch {
            container.queueSession.collectLatest { session ->
                syncRadioSession(session.sessionId)
                if (!session.hasPendingExternalTracks && (container.autoplayEnabled.value || session.forceRadio)) {
                    val cur = player.currentMediaItem?.let(MediaItemMapper::toSong)
                    if (cur != null) {
                        maybeAppendAutoRadio(player, cur)
                    }
                }
            }
        }

        // React immediately whenever the user toggles "Lirik di Notifikasi" ON or OFF
        serviceScope.launch {
            container.notificationLyricsEnabled.collectLatest {
                refreshNotificationLyrics()
            }
        }

        // React immediately whenever user adjusts Sync Offset in LyricsScreen
        serviceScope.launch {
            container.lyricsOffsets.collectLatest {
                val song = player.currentMediaItem?.let(MediaItemMapper::toSong)
                lyricsNotifier.onOffsetChanged(
                    enabled = container.notificationLyricsEnabled.value,
                    song = song,
                    isPlaying = player.isPlaying,
                    positionProvider = { player.currentPosition }
                )
            }
        }

        // React when Putar Otomatis (Autoplay) is toggled ON/OFF
        serviceScope.launch {
            container.autoplayEnabled.collectLatest { enabled ->
                if (!enabled) {
                    container.clearForceRadio(container.queueSession.value.sessionId)
                    container.playbackQueueBridge?.clearUpcomingAutoRadio()
                } else {
                    val cur = player.currentMediaItem?.let(MediaItemMapper::toSong)
                    if (cur != null) {
                        maybeAppendAutoRadio(player, cur, forceGenerate = true)
                    }
                }
            }
        }

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                transitionTimestampMs = System.currentTimeMillis()
                recoveryJob?.cancel()
                pendingNetworkRecovery = false
                flushRecapEventIfEligible(container)
                finalizeCacheTrack(
                    container = container,
                    reachedNaturalEnd = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                    nextActiveVideoId = mediaItem?.mediaId
                )
                val item = mediaItem ?: run {
                    container.playbackHistoryReporter.onTrackEnded(
                        player.currentPosition.coerceAtLeast(0L)
                    )
                    trackedVideoId = null
                    lyricsNotifier.clear()
                    return
                }
                val song = MediaItemMapper.toSong(item)
                if (song.videoId.isBlank()) return

                val trackDurationMs = resolveTrackDurationMs(player, song)
                val startPosMs = player.currentPosition.coerceAtLeast(0L)
                startCacheTrackerFor(
                    song = song,
                    startPosMs = startPosMs,
                    durationMs = trackDurationMs,
                    isPlaying = player.isPlaying
                )

                recapSong = song
                recapAccumulatedMs = 0L
                recapSegmentStartWallMs = if (player.isPlaying) SystemClock.elapsedRealtime() else 0L

                failedClientsByVideo.remove(song.videoId)
                transientRetriesByVideo.remove(song.videoId)
                container.coilBitmapLoader.registerSongArtwork(song)

                trackedVideoId = song.videoId
                trackedAnchorPosMs = startPosMs
                trackedAnchorWallMs = SystemClock.elapsedRealtime()
                trackedIsPlaying = player.isPlaying
                trackedDurationMs = trackDurationMs

                container.playbackHistoryReporter.onTrackStarted(
                    videoId = song.videoId,
                    durationMs = trackDurationMs,
                    isPlaying = player.isPlaying,
                    positionProvider = { currentTrackedPositionMs(song.videoId) },
                    durationProvider = {
                        currentTrackedDurationMs(song.videoId, song.durationSeconds * 1000L)
                    }
                )

                // Record play history
                serviceScope.launch(Dispatchers.IO) {
                    runCatching { container.database.songDao().recordPlay(song) }
                }

                // Preload next item in queue immediately (shuffle-aware)
                preloadUpcoming(player)

                // Trigger Genre-Coherent Auto-Radio if in NON_PLAYLIST_RADIO mode near end of queue
                maybeAppendAutoRadio(player, song)

                refreshNotificationLyrics()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                preloadUpcoming(player)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                if (repeatMode == Player.REPEAT_MODE_OFF) {
                    val cur = player.currentMediaItem?.let(MediaItemMapper::toSong) ?: return
                    maybeAppendAutoRadio(player, cur)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val posMs = player.currentPosition.coerceAtLeast(0L)
                trackedAnchorPosMs = posMs
                trackedAnchorWallMs = SystemClock.elapsedRealtime()
                trackedIsPlaying = isPlaying
                if (isPlaying) {
                    if (recapSong != null && recapSegmentStartWallMs == 0L) {
                        recapSegmentStartWallMs = SystemClock.elapsedRealtime()
                    }
                    if (cacheTrackId != null && cacheTrackSegmentStartWallMs == 0L) {
                        cacheTrackSegmentStartWallMs = SystemClock.elapsedRealtime()
                    }
                } else {
                    pauseRecapSegment()
                    pauseCacheTrackSegment()
                }
                if (player.duration > 0L) {
                    trackedDurationMs = player.duration
                    cacheTrackDurationMs = player.duration
                }
                container.playbackHistoryReporter.onIsPlayingChanged(isPlaying, posMs)
                refreshNotificationLyrics()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                val oldVideoId = oldPosition.mediaItem?.mediaId
                val newVideoId = newPosition.mediaItem?.mediaId
                if (!oldVideoId.isNullOrBlank() && oldVideoId != newVideoId) {
                    container.playbackHistoryReporter.onTrackEnded(
                        oldPosition.positionMs.coerceAtLeast(0L)
                    )
                } else if (
                    reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    !oldVideoId.isNullOrBlank() &&
                    oldVideoId == newVideoId
                ) {
                    flushRecapEventIfEligible(container)
                    finalizeCacheTrack(
                        container = container,
                        reachedNaturalEnd = true,
                        nextActiveVideoId = newVideoId
                    )
                    player.currentMediaItem?.let(MediaItemMapper::toSong)?.takeIf { it.videoId.isNotBlank() }?.let { song ->
                        recapSong = song
                        recapAccumulatedMs = 0L
                        recapSegmentStartWallMs = if (player.isPlaying) SystemClock.elapsedRealtime() else 0L
                        startCacheTrackerFor(
                            song = song,
                            startPosMs = 0L,
                            durationMs = resolveTrackDurationMs(player, song),
                            isPlaying = player.isPlaying
                        )
                    }
                } else if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    val oldPos = oldPosition.positionMs.coerceAtLeast(0L)
                    val newPos = newPosition.positionMs.coerceAtLeast(0L)
                    if (!oldVideoId.isNullOrBlank() && oldVideoId == newVideoId && newVideoId == cacheTrackId) {
                        cacheTrackWasSeeked = true
                    }
                    trackedAnchorPosMs = newPos
                    trackedAnchorWallMs = SystemClock.elapsedRealtime()
                    container.playbackHistoryReporter.onSeeked(oldPos, newPos)
                    val song = player.currentMediaItem?.let(MediaItemMapper::toSong)
                    lyricsNotifier.onSeeked(
                        enabled = container.notificationLyricsEnabled.value,
                        song = song,
                        isPlaying = player.isPlaying,
                        positionProvider = { player.currentPosition }
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    pendingNetworkRecovery = false
                    player.currentMediaItem?.let { item ->
                        transientRetriesByVideo.remove(item.mediaId)
                        failedFallbackVideoIdsByEntry.remove(entryKeyFor(MediaItemMapper.toSong(item)))
                    }
                    if (player.currentMediaItem?.mediaId == trackedVideoId) {
                        trackedAnchorPosMs = player.currentPosition.coerceAtLeast(0L)
                        trackedAnchorWallMs = SystemClock.elapsedRealtime()
                        if (player.duration > 0L) {
                            trackedDurationMs = player.duration
                            cacheTrackDurationMs = player.duration
                        }
                    }
                    if (transitionTimestampMs > 0L) {
                        val elapsed = System.currentTimeMillis() - transitionTimestampMs
                        val currentId = player.currentMediaItem?.mediaId.orEmpty()
                        Log.i(TAG, "Audio READY for $currentId in ${elapsed}ms")
                        transitionTimestampMs = 0L
                    }
                    preloadUpcoming(player)
                }
                if (playbackState == Player.STATE_ENDED) {
                    flushRecapEventIfEligible(container)
                    finalizeCacheTrack(
                        container = container,
                        reachedNaturalEnd = true,
                        nextActiveVideoId = null
                    )
                    container.playbackHistoryReporter.onTrackEnded(
                        player.currentPosition.coerceAtLeast(0L)
                    )
                    lyricsNotifier.clear()
                } else if (playbackState == Player.STATE_IDLE) {
                    flushRecapEventIfEligible(container)
                    if (player.mediaItemCount == 0) {
                        finalizeCacheTrack(
                            container = container,
                            reachedNaturalEnd = false,
                            nextActiveVideoId = null
                        )
                    }
                    container.playbackHistoryReporter.onTrackEnded(
                        player.currentPosition.coerceAtLeast(0L)
                    )
                    lyricsNotifier.clear()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val curItem = player.currentMediaItem ?: return
                val song = MediaItemMapper.toSong(curItem)
                if (song.isLocalFile) {
                    Log.e(TAG, "Local playback error for ${curItem.mediaId}: ${error.errorCodeName}", error)
                    lyricsNotifier.clear()
                    return
                }
                val videoId = curItem.mediaId
                val currentIndex = player.currentMediaItemIndex
                if (currentIndex == C.INDEX_UNSET) return
                val resumePos = player.currentPosition.coerceAtLeast(0L)

                if (hasCause<UnplayableStreamException>(error)) {
                    Log.w(TAG, "Unplayable stream for $videoId (${song.title}); attempting fallback recovery")
                    if (tryRecoverUnplayableTrack(player, container, song, currentIndex)) {
                        return
                    }
                    Log.e(TAG, "Unplayable stream recovery limit reached for $videoId: ${error.errorCodeName}", error)
                    lyricsNotifier.clear()
                    return
                }

                val httpErr = findHttpStatusException(error)
                val statusCode = httpErr?.responseCode
                val isForbiddenOrGone = statusCode == 403 || statusCode == 410
                val isRateLimited = statusCode == 429
                val isTransient = isRateLimited ||
                    (statusCode != null && statusCode in 500..599) ||
                    (statusCode == null && hasCause<IOException>(error))

                val failedSet = failedClientsByVideo.computeIfAbsent(videoId) {
                    ConcurrentHashMap.newKeySet()
                }
                val lastClient = lastSourceClientByVideo[videoId]

                if ((isForbiddenOrGone || isRateLimited) && failedSet.size < 4) {
                    if (lastClient != null) failedSet.add(lastClient)
                    Log.w(
                        TAG,
                        "CDN HTTP $statusCode for $videoId via $lastClient; excluding $failedSet and retrying"
                    )
                    container.streamResolver.invalidate(videoId)
                    if (isRateLimited) {
                        scheduleDelayedRecovery(player, videoId, currentIndex, resumePos, delayMs = 1_000L)
                    } else {
                        resumePlaybackAt(player, currentIndex, resumePos)
                    }
                    return
                }

                if (isTransient) {
                    if (!isNetworkConnected() && player.playWhenReady) {
                        pendingNetworkRecovery = true
                        Log.w(TAG, "Playback stalled offline for $videoId; awaiting network recovery")
                        return
                    }
                    val attempt = transientRetriesByVideo[videoId] ?: 0
                    if (attempt < TRANSIENT_RECOVERY_DELAYS_MS.size) {
                        transientRetriesByVideo[videoId] = attempt + 1
                        val delayMs = TRANSIENT_RECOVERY_DELAYS_MS[attempt]
                        Log.w(
                            TAG,
                            "Transient playback error ($statusCode) for $videoId; retry #${attempt + 1} in ${delayMs}ms"
                        )
                        scheduleDelayedRecovery(player, videoId, currentIndex, resumePos, delayMs)
                        return
                    }
                }

                if (isNetworkConnected() && tryRecoverUnplayableTrack(player, container, song, currentIndex)) {
                    Log.w(TAG, "Retries exhausted for $videoId; attempting last-resort fallback recovery")
                    return
                }

                Log.e(TAG, "Playback error for $videoId: ${error.errorCodeName}", error)
                lyricsNotifier.clear()
            }
        })

        registerNetworkCallback(player)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        exoPlayer = player
        container.playbackQueueBridge = createQueueBridge(player, container)
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setBitmapLoader(CacheBitmapLoader(container.coilBitmapLoader))
            .build()
    }

    private enum class ShuffleInsertAnchor {
        AFTER_CURRENT,
        END_OF_PRIORITY_NEXT,
        BEFORE_AUTO_RADIO,
        KEEP_TIMELINE_INDEX
    }

    private fun createQueueBridge(
        player: ExoPlayer,
        container: AppContainer
    ): PlaybackQueueBridge = object : PlaybackQueueBridge {
        override fun insertAfterCurrent(songs: List<Song>) {
            insertSongsIntoPlayer(
                player = player,
                songs = songs,
                isPriorityNext = true,
                anchor = ShuffleInsertAnchor.AFTER_CURRENT
            )
        }

        override fun insertPriorityNext(songs: List<Song>) {
            insertSongsIntoPlayer(
                player = player,
                songs = songs,
                isPriorityNext = true,
                anchor = ShuffleInsertAnchor.END_OF_PRIORITY_NEXT
            )
        }

        override fun appendManual(songs: List<Song>) {
            insertSongsIntoPlayer(
                player = player,
                songs = songs,
                isPriorityNext = false,
                anchor = ShuffleInsertAnchor.BEFORE_AUTO_RADIO
            )
        }

        override fun moveItem(fromIndex: Int, toIndex: Int) {
            val count = player.mediaItemCount
            val currentIdx = player.currentMediaItemIndex
            if (fromIndex !in 0 until count || toIndex !in 0 until count) return
            if (fromIndex == toIndex || fromIndex == currentIdx || toIndex == currentIdx) return

            if (player.shuffleModeEnabled) {
                val order = readShuffleTraversalOrder(player).toMutableList()
                val fromPos = order.indexOf(fromIndex)
                val toPos = order.indexOf(toIndex)
                if (fromPos >= 0 && toPos >= 0 && fromPos != toPos) {
                    order.removeAt(fromPos)
                    order.add(toPos, fromIndex)
                    player.setShuffleOrder(
                        ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), System.currentTimeMillis())
                    )
                    preloadUpcoming(player)
                }
                return
            }

            player.moveMediaItem(fromIndex, toIndex)
            preloadUpcoming(player)
        }

        override fun moveItemToNext(fromIndex: Int) {
            val count = player.mediaItemCount
            val currentIdx = player.currentMediaItemIndex
            if (count < 2 || currentIdx == C.INDEX_UNSET) return
            if (fromIndex !in 0 until count || fromIndex == currentIdx) return

            if (player.shuffleModeEnabled) {
                val order = readShuffleTraversalOrder(player).toMutableList()
                val fromPos = order.indexOf(fromIndex)
                val curPos = order.indexOf(currentIdx)
                if (fromPos == -1 || curPos == -1) return
                order.removeAt(fromPos)
                val adjustedCurPos = order.indexOf(currentIdx)
                val destPos = (adjustedCurPos + 1).coerceIn(0, order.size)
                order.add(destPos, fromIndex)
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), System.currentTimeMillis())
                )
                preloadUpcoming(player)
                return
            }

            val destIndex = if (fromIndex < currentIdx) {
                currentIdx.coerceIn(0, count - 1)
            } else {
                (currentIdx + 1).coerceAtMost(count - 1)
            }
            if (fromIndex != destIndex) {
                player.moveMediaItem(fromIndex, destIndex)
                preloadUpcoming(player)
            }
        }

        override fun removeItemAt(index: Int): QueueRemoval? {
            val count = player.mediaItemCount
            val currentIdx = player.currentMediaItemIndex
            if (index !in 0 until count || index == currentIdx) return null
            val song = MediaItemMapper.toSong(player.getMediaItemAt(index))
            val shuffleEnabled = player.shuffleModeEnabled
            val oldOrder = if (shuffleEnabled) readShuffleTraversalOrder(player) else emptyList()
            player.removeMediaItem(index)
            if (shuffleEnabled && oldOrder.isNotEmpty()) {
                val remapped = oldOrder.filter { it != index }.map { if (it > index) it - 1 else it }
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(remapped.toIntArray(), System.currentTimeMillis())
                )
            }
            preloadUpcoming(player)
            return QueueRemoval(song = song, index = index)
        }

        override fun restoreRemovedItem(removal: QueueRemoval): Boolean {
            if (removal.song.videoId.isBlank()) return false
            val targetIdx = removal.index.coerceIn(0, player.mediaItemCount)
            insertSongsIntoPlayer(
                player = player,
                songs = listOf(removal.song),
                isPriorityNext = removal.song.isPriorityNext,
                anchor = ShuffleInsertAnchor.KEEP_TIMELINE_INDEX,
                explicitInsertIndex = targetIdx,
                preserveAutoRadio = removal.song.isAutoRadio
            )
            return true
        }

        override fun clearUpcomingAutoRadio() {
            radioJob?.cancel()
            radioJob = null
            sessionRadioSeedVideoId = null
            sessionContinuationToken = null
            sessionAutomixPlaylistId = null
            sessionRelatedContext = null
            sessionRelatedFetched = false
            sessionInitialSeedFetched = false
            sessionFetchedKeys.clear()
            sessionCandidateBuffer.clear()
            sessionFetchedArtistIds.clear()
            sessionFetchedPlaylistIds.clear()
            sessionReanchoredVideoIds.clear()
            sessionVerifiedAnchorSongs.clear()
            val curIdx = player.currentMediaItemIndex
            val queue = readPlayerQueue(player)
            if (queue.isEmpty()) return

            val shuffleEnabled = player.shuffleModeEnabled
            val oldOrder = if (shuffleEnabled) readShuffleTraversalOrder(player) else emptyList()
            val indicesToRemove = if (shuffleEnabled && oldOrder.isNotEmpty()) {
                val curPos = oldOrder.indexOf(curIdx)
                val upcoming = if (curPos >= 0) oldOrder.drop(curPos + 1) else oldOrder
                upcoming
                    .filter { it in queue.indices && it != curIdx && queue[it].isAutoRadio }
                    .sortedDescending()
            } else {
                (queue.lastIndex downTo (curIdx + 1).coerceAtLeast(0))
                    .filter { it != curIdx && queue[it].isAutoRadio }
            }
            if (indicesToRemove.isEmpty()) return

            val removedSet = indicesToRemove.toHashSet()
            for (idx in indicesToRemove) {
                player.removeMediaItem(idx)
            }
            if (shuffleEnabled && oldOrder.isNotEmpty()) {
                val survivingOld = oldOrder.filter { it !in removedSet }
                val remapped = survivingOld.map { oldIdx ->
                    oldIdx - indicesToRemove.count { removed -> removed < oldIdx }
                }
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(remapped.toIntArray(), System.currentTimeMillis())
                )
            }
            preloadUpcoming(player)
        }
    }

    private fun insertSongsIntoPlayer(
        player: ExoPlayer,
        songs: List<Song>,
        isPriorityNext: Boolean,
        anchor: ShuffleInsertAnchor,
        explicitInsertIndex: Int? = null,
        preserveAutoRadio: Boolean = false
    ) {
        if (songs.isEmpty()) return
        val currentQueue = readPlayerQueue(player)
        val currentIdx = player.currentMediaItemIndex
        val insertIdx = explicitInsertIndex?.coerceIn(0, player.mediaItemCount)
            ?: when (anchor) {
                ShuffleInsertAnchor.AFTER_CURRENT ->
                    RadioQueueEngine.findAfterCurrentInsertIndex(currentQueue, currentIdx)
                ShuffleInsertAnchor.END_OF_PRIORITY_NEXT ->
                    RadioQueueEngine.findPriorityNextInsertIndex(currentQueue, currentIdx)
                ShuffleInsertAnchor.BEFORE_AUTO_RADIO, ShuffleInsertAnchor.KEEP_TIMELINE_INDEX ->
                    RadioQueueEngine.findManualInsertIndex(currentQueue, currentIdx)
            }.coerceIn(0, player.mediaItemCount)

        val prepared = songs.map { raw ->
            MediaItemMapper.toMediaItem(
                raw.copy(
                    isAutoRadio = if (preserveAutoRadio) raw.isAutoRadio else false,
                    isPriorityNext = isPriorityNext,
                    queueEntryId = java.util.UUID.randomUUID().toString()
                )
            )
        }

        val shuffleEnabled = player.shuffleModeEnabled && player.mediaItemCount > 0
        val oldOrder = if (shuffleEnabled) readShuffleTraversalOrder(player) else emptyList()
        player.addMediaItems(insertIdx, prepared)
        if (shuffleEnabled && oldOrder.isNotEmpty()) {
            val shifted = oldOrder.map { oldIdx -> if (oldIdx >= insertIdx) oldIdx + prepared.size else oldIdx }.toMutableList()
            val curShufflePos = shifted.indexOf(currentIdx).let { if (it >= 0) it else 0 }
            val newIndices = (insertIdx until (insertIdx + prepared.size)).toList()

            val shuffleInsertPos = when (anchor) {
                ShuffleInsertAnchor.AFTER_CURRENT -> (curShufflePos + 1).coerceIn(0, shifted.size)
                ShuffleInsertAnchor.END_OF_PRIORITY_NEXT -> {
                    val queueAfter = readPlayerQueue(player)
                    var pos = curShufflePos + 1
                    while (pos < shifted.size && queueAfter.getOrNull(shifted[pos])?.isPriorityNext == true) {
                        pos++
                    }
                    pos.coerceIn(0, shifted.size)
                }
                ShuffleInsertAnchor.BEFORE_AUTO_RADIO -> {
                    val queueAfter = readPlayerQueue(player)
                    val firstRadioPos = ((curShufflePos + 1) until shifted.size).firstOrNull { pos ->
                        queueAfter.getOrNull(shifted[pos])?.isAutoRadio == true
                    }
                    (firstRadioPos ?: shifted.size).coerceIn(0, shifted.size)
                }
                ShuffleInsertAnchor.KEEP_TIMELINE_INDEX -> insertIdx.coerceIn(0, shifted.size)
            }
            shifted.addAll(shuffleInsertPos, newIndices)
            player.setShuffleOrder(
                ShuffleOrder.DefaultShuffleOrder(shifted.toIntArray(), System.currentTimeMillis())
            )
        }
        preloadUpcoming(player)
    }

    private fun readShuffleTraversalOrder(player: ExoPlayer): List<Int> {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return emptyList()
        val result = ArrayList<Int>(timeline.windowCount)
        var idx = timeline.getFirstWindowIndex(true)
        while (idx != C.INDEX_UNSET && result.size < timeline.windowCount) {
            result.add(idx)
            idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, true)
        }
        if (result.size != timeline.windowCount) {
            val present = result.toHashSet()
            for (i in 0 until timeline.windowCount) {
                if (i !in present) result.add(i)
            }
        }
        return result
    }

    private fun resolveTrackDurationMs(player: ExoPlayer, song: Song): Long {
        val playerDur = player.duration
        if (playerDur > 0L) return playerDur
        return (song.durationSeconds * 1000L).coerceAtLeast(0L)
    }

    private fun currentTrackedPositionMs(expectedVideoId: String): Long {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val player = exoPlayer
            if (player != null && player.currentMediaItem?.mediaId == expectedVideoId) {
                return player.currentPosition.coerceAtLeast(0L)
            }
        }
        if (trackedVideoId != expectedVideoId) return trackedAnchorPosMs
        val delta = if (trackedIsPlaying) {
            (SystemClock.elapsedRealtime() - trackedAnchorWallMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val pos = trackedAnchorPosMs + delta
        val dur = trackedDurationMs
        return if (dur > 0L) pos.coerceAtMost(dur) else pos
    }

    private fun currentTrackedDurationMs(expectedVideoId: String, fallbackMs: Long): Long {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val player = exoPlayer
            if (player != null && player.currentMediaItem?.mediaId == expectedVideoId && player.duration > 0L) {
                return player.duration
            }
        }
        return trackedDurationMs.takeIf { it > 0L } ?: fallbackMs.coerceAtLeast(0L)
    }

    private fun resumePlaybackAt(player: ExoPlayer, index: Int, positionMs: Long) {
        if (index < 0 || index >= player.mediaItemCount) return
        player.seekTo(index, positionMs.coerceAtLeast(0L))
        player.prepare()
        player.play()
    }

    private fun entryKeyFor(song: Song): String =
        song.sourceTrackId?.takeIf { it.isNotBlank() } ?: song.queueEntryId.ifBlank { song.videoId }

    private fun tryRecoverUnplayableTrack(
        player: ExoPlayer,
        container: AppContainer,
        song: Song,
        expectedIndex: Int
    ): Boolean {
        val entryKey = entryKeyFor(song)
        val attempted = failedFallbackVideoIdsByEntry.computeIfAbsent(entryKey) {
            ConcurrentHashMap.newKeySet()
        }
        attempted.add(song.videoId)
        if (attempted.size > 3) {
            return false
        }
        val excludeSnapshot = attempted.toSet()

        recoveryJob?.cancel()
        recoveryJob = serviceScope.launch {
            val replacement = withContext(Dispatchers.IO) {
                val sourceTrackId = song.sourceTrackId?.takeIf { it.isNotBlank() }
                if (sourceTrackId != null) {
                    container.spotifyTrackMatcher.invalidate(sourceTrackId)
                    runCatching { container.database.spotifyTrackMapDao().deleteByVideoId(song.videoId) }
                    val artistList = song.resolvedArtists().map { it.name }.ifEmpty {
                        listOf(song.artist).filter { it.isNotBlank() }
                    }
                    val spTrack = SpotifyTrack(
                        id = sourceTrackId,
                        title = song.title,
                        artist = song.artist,
                        artists = artistList,
                        album = song.album,
                        durationMs = (song.durationSeconds * 1000).coerceAtLeast(0),
                        thumbnailUrl = song.thumbnailUrl
                    )
                    runCatching {
                        container.spotifyTrackMatcher.resolve(
                            track = spTrack,
                            verifyPlayable = true,
                            excludeVideoIds = excludeSnapshot
                        )
                    }.getOrNull()
                } else {
                    val counterpart = song.counterpartVideoId?.takeIf {
                        it.isNotBlank() && it !in excludeSnapshot
                    }
                    val counterpartPlayable = if (counterpart != null) {
                        runCatching {
                            container.streamResolver.resolve(counterpart, container.audioQuality.value) != null
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                    if (counterpartPlayable && counterpart != null) {
                        song.copy(videoId = counterpart)
                    } else {
                        runCatching {
                            container.spotifyTrackMatcher.findPlayableAlternative(
                                title = song.title,
                                artist = song.artist,
                                durationSeconds = song.durationSeconds,
                                excludeVideoIds = excludeSnapshot
                            )
                        }.getOrNull()
                    }
                }
            }

            if (player.currentMediaItemIndex != expectedIndex ||
                player.currentMediaItem?.mediaId != song.videoId
            ) {
                return@launch
            }

            if (replacement != null &&
                replacement.videoId.isNotBlank() &&
                replacement.videoId !in attempted
            ) {
                val swapped = song.copy(
                    videoId = replacement.videoId,
                    durationSeconds = if (song.durationSeconds > 0) song.durationSeconds else replacement.durationSeconds,
                    musicVideoType = replacement.musicVideoType,
                    contentCategory = replacement.contentCategory
                )
                failedClientsByVideo.remove(song.videoId)
                transientRetriesByVideo.remove(song.videoId)
                Log.i(TAG, "Recovered unplayable ${song.videoId} -> ${swapped.videoId} (${swapped.title})")
                player.replaceMediaItem(expectedIndex, MediaItemMapper.toMediaItem(swapped))
                player.seekTo(expectedIndex, 0L)
                player.prepare()
                player.play()
            } else {
                Log.w(TAG, "No playable replacement found for ${song.videoId} (${song.title})")
                notificationLyricsManager?.clear()
            }
        }
        return true
    }

    private fun scheduleDelayedRecovery(
        player: ExoPlayer,
        expectedVideoId: String,
        expectedIndex: Int,
        resumePos: Long,
        delayMs: Long
    ) {
        recoveryJob?.cancel()
        recoveryJob = serviceScope.launch {
            delay(delayMs)
            val currentItem = player.currentMediaItem
            if (currentItem?.mediaId == expectedVideoId && player.currentMediaItemIndex == expectedIndex) {
                resumePlaybackAt(player, expectedIndex, resumePos)
            }
        }
    }

    private fun registerNetworkCallback(player: ExoPlayer) {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        connectivityManager = cm
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                serviceScope.launch {
                    if (pendingNetworkRecovery && player.playWhenReady && player.mediaItemCount > 0) {
                        pendingNetworkRecovery = false
                        val idx = player.currentMediaItemIndex
                        if (idx in 0 until player.mediaItemCount) {
                            val pos = player.currentPosition.coerceAtLeast(0L)
                            Log.i(TAG, "Network restored; auto-resuming playback at idx=$idx pos=${pos}ms")
                            resumePlaybackAt(player, idx, pos)
                        }
                    }
                }
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISABLE_NOTIFICATION_LYRICS) {
            (application as ZukaTuneApp).container.setNotificationLyricsEnabled(false)
            notificationLyricsManager?.clear()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun findHttpStatusException(error: Throwable): HttpDataSource.InvalidResponseCodeException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()

    private inline fun <reified T : Throwable> hasCause(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any { it is T }

    private fun preloadUpcoming(player: ExoPlayer) {
        val container = (application as ZukaTuneApp).container
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex != C.INDEX_UNSET && nextIndex in 0 until player.mediaItemCount) {
            val nextItem = player.getMediaItemAt(nextIndex)
            val nextSong = MediaItemMapper.toSong(nextItem)
            if (nextSong.videoId.isNotBlank()) {
                if (!nextSong.isLocalFile) {
                    container.streamResolver.preloadNext(nextSong.videoId, container.audioQuality.value)
                }
                container.coilBitmapLoader.preloadArtwork(nextSong)
            }
        }
    }

    private fun syncRadioSession(sessionId: Long) {
        if (sessionId == activeSessionId) return
        activeSessionId = sessionId
        radioJob?.cancel()
        radioJob = null
        sessionRadioSeedVideoId = null
        sessionContinuationToken = null
        sessionAutomixPlaylistId = null
        sessionRelatedContext = null
        sessionRelatedFetched = false
        sessionInitialSeedFetched = false
        sessionFetchedKeys.clear()
        sessionCandidateBuffer.clear()
        sessionFetchedArtistIds.clear()
        sessionFetchedPlaylistIds.clear()
        sessionReanchoredVideoIds.clear()
        sessionVerifiedAnchorSongs.clear()
    }

    private fun readPlayerQueue(player: ExoPlayer): List<Song> =
        buildList(player.mediaItemCount) {
            for (i in 0 until player.mediaItemCount) {
                add(MediaItemMapper.toSong(player.getMediaItemAt(i)))
            }
        }

    private fun mergeRadioCandidates(
        existingBuffer: List<RadioCandidate>,
        incoming: List<RadioCandidate>,
        excludedVideoIds: Set<String>
    ): List<RadioCandidate> {
        val byId = LinkedHashMap<String, RadioCandidate>(existingBuffer.size + incoming.size)
        for (cand in existingBuffer) {
            val vid = cand.song.videoId
            if (vid.isNotBlank() && vid !in excludedVideoIds) {
                byId[vid] = cand
            }
        }
        for (cand in incoming) {
            val vid = cand.song.videoId
            if (vid.isBlank() || vid in excludedVideoIds) continue
            val prev = byId[vid]
            // Prefer stronger initial/seed-anchored sources over raw continuation
            if (prev == null || cand.source.ordinal < prev.source.ordinal) {
                byId[vid] = cand
            }
        }
        return byId.values.toList()
    }

    private suspend fun expandSeedAnchoredCandidates(
        container: com.zukatune.app.AppContainer,
        seedSong: Song,
        seedProfile: GenreProfile,
        relatedCtx: RelatedContext?,
        artistsToFetch: List<ArtistSummary>,
        playlistToFetch: RelatedPlaylistRef?,
        reanchorSong: Song?
    ): List<RadioCandidate> = withContext(Dispatchers.IO) {
        val expanded = mutableListOf<RadioCandidate>()

        for (artist in artistsToFetch) {
            val page = runCatching {
                container.innerTube.getArtistPage(artist.browseId, artist.name)
            }.getOrNull() ?: continue
            page.topSongs.take(8).forEachIndexed { idx, song ->
                expanded.add(
                    RadioCandidate(
                        song = song,
                        source = CandidateSource.SIMILAR_ARTIST_TOP,
                        sourceRank = idx
                    )
                )
            }
        }

        if (expanded.size < 8 && playlistToFetch != null) {
            val plSongs = runCatching {
                container.innerTube.getPlaylistSongs(playlistToFetch.browseId)
            }.getOrNull().orEmpty()
            plSongs.take(20).forEachIndexed { idx, song ->
                expanded.add(
                    RadioCandidate(
                        song = song,
                        source = CandidateSource.RELATED_PLAYLIST,
                        sourceRank = idx
                    )
                )
            }
        }

        if (expanded.size < 6 && reanchorSong != null && reanchorSong.videoId.isNotBlank()) {
            val reanchoredNext = runCatching {
                container.innerTube.getNextQueueAndLyricsId(
                    videoId = reanchorSong.videoId,
                    includeRadio = true
                )
            }.getOrNull()
            reanchoredNext?.songs?.forEachIndexed { idx, song ->
                expanded.add(
                    RadioCandidate(
                        song = song,
                        source = CandidateSource.REANCHORED_RADIO,
                        sourceRank = idx
                    )
                )
            }
        }

        // Preserve relatedContext reference usage cleanly for callers inspecting log/profile
        if (expanded.isEmpty() && relatedCtx != null && relatedCtx.songs.isNotEmpty() && seedProfile.buckets.isNotEmpty()) {
            relatedCtx.songs.forEachIndexed { idx, song ->
                expanded.add(
                    RadioCandidate(
                        song = song,
                        source = CandidateSource.RELATED_TAB_SONG,
                        sourceRank = idx
                    )
                )
            }
        }

        expanded
    }

    private fun countRemainingUpcoming(player: ExoPlayer): Int {
        val count = player.mediaItemCount
        val curIdx = player.currentMediaItemIndex
        if (count == 0 || curIdx == C.INDEX_UNSET) return 0
        if (player.shuffleModeEnabled) {
            val order = readShuffleTraversalOrder(player)
            val curPos = order.indexOf(curIdx)
            if (curPos >= 0) return (order.lastIndex - curPos).coerceAtLeast(0)
        }
        return (count - 1 - curIdx).coerceAtLeast(0)
    }

    private fun countRemainingNonRadio(player: ExoPlayer): Int {
        val count = player.mediaItemCount
        val curIdx = player.currentMediaItemIndex
        if (count == 0 || curIdx == C.INDEX_UNSET) return 0
        val upcomingIndices = if (player.shuffleModeEnabled) {
            val order = readShuffleTraversalOrder(player)
            val curPos = order.indexOf(curIdx)
            if (curPos >= 0) order.drop(curPos + 1) else emptyList()
        } else {
            ((curIdx + 1) until count).toList()
        }
        return upcomingIndices.count { idx ->
            idx in 0 until count && !MediaItemMapper.toSong(player.getMediaItemAt(idx)).isAutoRadio
        }
    }

    private fun countUpcomingAutoRadio(player: ExoPlayer): Int {
        val count = player.mediaItemCount
        val curIdx = player.currentMediaItemIndex
        if (count == 0 || curIdx == C.INDEX_UNSET) return 0
        val upcomingIndices = if (player.shuffleModeEnabled) {
            val order = readShuffleTraversalOrder(player)
            val curPos = order.indexOf(curIdx)
            if (curPos >= 0) order.drop(curPos + 1) else emptyList()
        } else {
            ((curIdx + 1) until count).toList()
        }
        return upcomingIndices.count { idx ->
            idx in 0 until count && MediaItemMapper.toSong(player.getMediaItemAt(idx)).isAutoRadio
        }
    }

    private data class SeedFetchResult(
        val nextResult: NextResult?,
        val originNextResult: NextResult?,
        val relatedContext: RelatedContext?,
        val albumArtistSongs: List<Song>
    )

    private data class AutoRadioAppendResult(
        val appendedCount: Int,
        val appendedIds: Set<String>,
        val rejectedIds: Set<String>
    )

    private fun selectRadioBatch(
        seedSong: Song,
        lastTrack: Song,
        candidates: List<RadioCandidate>,
        relatedContext: RelatedContext?,
        existingQueue: List<Song>,
        recentHistoryIds: Set<String>,
        preferredArtistName: String?,
        avoidMusicVideos: Boolean,
        allowGameClips: Boolean
    ): List<Song> {
        val rankedPool = RadioQueueEngine.selectNextBatchFromCandidates(
            seedSong = seedSong,
            lastTrack = lastTrack,
            candidates = candidates,
            relatedContext = relatedContext,
            existingQueue = existingQueue,
            recentHistoryIds = recentHistoryIds,
            maxCount = (candidates.size.coerceAtMost(RADIO_BATCH_SIZE * 4)).coerceAtLeast(RADIO_BATCH_SIZE),
            preferredArtistName = preferredArtistName
        )
        if (rankedPool.isEmpty()) return emptyList()

        val clipFiltered = if (allowGameClips) {
            rankedPool
        } else {
            rankedPool.filterNot { VideoContentClassifier.isGameOrAnimeClip(it) }
        }
        val pool = if (clipFiltered.size >= MIN_HEALTHY_BATCH) clipFiltered else rankedPool

        return if (!avoidMusicVideos) {
            pool.take(RADIO_BATCH_SIZE * 2)
        } else {
            val audioFirst = pool.filterNot { VideoContentClassifier.isMusicVideoOrYoutubeVideo(it) }
            val videoSupplement = if (audioFirst.size < RADIO_BATCH_SIZE * 2) {
                pool.filter { VideoContentClassifier.isMusicVideoOrYoutubeVideo(it) }
            } else {
                emptyList()
            }
            (audioFirst + videoSupplement).take(RADIO_BATCH_SIZE * 2)
        }
    }

    private fun maybeAppendAutoRadio(
        player: ExoPlayer,
        currentSong: Song,
        forceGenerate: Boolean = false
    ) {
        val container = (application as ZukaTuneApp).container
        val session = container.queueSession.value
        if (!container.autoplayEnabled.value && !session.forceRadio) return
        if (player.repeatMode != Player.REPEAT_MODE_OFF) return
        if (session.hasPendingExternalTracks) return

        val remainingUpcoming = countRemainingUpcoming(player)
        val remainingNonRadio = countRemainingNonRadio(player)
        val remainingAutoRadio = countUpcomingAutoRadio(player)
        if (session.mode == QueueMode.NON_PLAYLIST_RADIO && !session.forceRadio) {
            if (!forceGenerate && remainingUpcoming > REFILL_THRESHOLD) return
            if (forceGenerate && remainingAutoRadio >= MIN_HEALTHY_BATCH) return
        } else if (session.forceRadio) {
            if (remainingUpcoming > REFILL_THRESHOLD) return
        } else {
            // For playlists, albums, and artist queues, never inject in front of user tracks,
            // and regenerate trailing Auto-Radio immediately when re-enabled or nearing the end.
            val needsTrailingRadio = remainingAutoRadio == 0 && (forceGenerate || remainingNonRadio <= 15)
            val needsRefillAfterCollection = remainingNonRadio == 0 && remainingUpcoming <= REFILL_THRESHOLD
            if (!needsTrailingRadio && !needsRefillAfterCollection) return
        }

        val preQueue = readPlayerQueue(player)
        val lastNonRadioTrack = preQueue.lastOrNull { !it.isAutoRadio && !it.isLocalFile }
        val seedSong = if (session.mode == QueueMode.PLAYLIST) {
            lastNonRadioTrack ?: session.seedSong?.takeIf { !it.isLocalFile } ?: currentSong
        } else {
            session.seedSong?.takeIf { !it.isLocalFile } ?: currentSong
        }
        if (seedSong.isLocalFile) return

        val playlistOriginSeed = if (session.mode == QueueMode.PLAYLIST) {
            session.seedSong?.takeIf { !it.isLocalFile && it.videoId != seedSong.videoId }
                ?: preQueue.firstOrNull { !it.isAutoRadio && !it.isLocalFile && it.videoId != seedSong.videoId }
        } else {
            null
        }
        val allowGameClips = VideoContentClassifier.isGameOrAnimeClip(seedSong) ||
            (playlistOriginSeed?.let { VideoContentClassifier.isGameOrAnimeClip(it) } == true)

        syncRadioSession(session.sessionId)
        val capturedSessionId = session.sessionId
        if (radioJob?.isActive == true) return

        radioJob = serviceScope.launch {
            val recentHistoryIds = withContext(Dispatchers.IO) {
                runCatching {
                    container.database.songDao().getRecentHistory(30).mapTo(HashSet()) { it.videoId }
                }.getOrDefault(emptySet())
            }

            if (capturedSessionId != activeSessionId || container.queueSession.value.sessionId != capturedSessionId) {
                return@launch
            }

            val initialQueue = readPlayerQueue(player)
            val initialExcludedIds = initialQueue.mapTo(HashSet()) { it.videoId }.apply {
                add(seedSong.videoId)
                playlistOriginSeed?.videoId?.let(::add)
            }
            val initialLastTrack = initialQueue.lastOrNull() ?: currentSong

            // Fast path: consume clean buffered YT Music RDAMVM / related candidates before calling continuation
            if (sessionCandidateBuffer.isNotEmpty()) {
                sessionCandidateBuffer.removeAll { it.song.videoId in initialExcludedIds }
                val bufferedBatch = selectRadioBatch(
                    seedSong = seedSong,
                    lastTrack = initialLastTrack,
                    candidates = sessionCandidateBuffer,
                    relatedContext = sessionRelatedContext,
                    existingQueue = initialQueue,
                    recentHistoryIds = recentHistoryIds,
                    preferredArtistName = session.sourceArtistName,
                    avoidMusicVideos = container.avoidMusicVideos.value,
                    allowGameClips = allowGameClips
                )
                if (bufferedBatch.size >= MIN_HEALTHY_BATCH) {
                    val outcome = appendRadioSongs(
                        player = player,
                        container = container,
                        songs = bufferedBatch,
                        sessionId = capturedSessionId,
                        seedSong = seedSong,
                        poolSummary = "buffer-only(${sessionCandidateBuffer.size} left)",
                        allowGameClips = allowGameClips
                    )
                    sessionCandidateBuffer.removeAll {
                        it.song.videoId in outcome.appendedIds || it.song.videoId in outcome.rejectedIds
                    }
                    if (outcome.appendedCount >= MIN_HEALTHY_BATCH) {
                        return@launch
                    }
                }
            }

            val incomingCandidates = mutableListOf<RadioCandidate>()

            if (!sessionInitialSeedFetched) {
                val preferAtvSeed = container.preferOfficialAudio.value || container.avoidMusicVideos.value
                val radioSeedVideoId = withContext(Dispatchers.IO) {
                    val existing = sessionRadioSeedVideoId
                    if (!existing.isNullOrBlank()) {
                        existing
                    } else if (preferAtvSeed &&
                        seedSong.musicVideoType != MusicVideoType.ATV &&
                        (seedSong.musicVideoType == MusicVideoType.OMV ||
                            seedSong.musicVideoType == MusicVideoType.UGC ||
                            !seedSong.counterpartVideoId.isNullOrBlank())
                    ) {
                        runCatching { container.officialAudioResolver.resolveOfficialAudio(seedSong).videoId }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?: seedSong.videoId
                    } else {
                        seedSong.videoId
                    }
                }
                sessionRadioSeedVideoId = radioSeedVideoId

                val fetched = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val useAlbumRadioParams = session.mode == QueueMode.ALBUM && !session.albumPlaylistId.isNullOrBlank()
                        val remotePlaylistId = session.sourcePlaylistId
                            ?.takeIf { session.mode == QueueMode.PLAYLIST && it.isNotBlank() && it != "LM" && !it.startsWith("FE") }
                        val nextDeferred = async {
                            val primary = runCatching {
                                when {
                                    useAlbumRadioParams -> container.innerTube.getNextQueueAndLyricsId(
                                        videoId = radioSeedVideoId,
                                        includeRadio = true,
                                        playlistIdOverride = session.albumPlaylistId,
                                        paramsOverride = ALBUM_RADIO_PARAMS
                                    )
                                    remotePlaylistId != null -> {
                                        val automixId = if (remotePlaylistId.startsWith("RD")) {
                                            remotePlaylistId
                                        } else {
                                            "RDAMPL$remotePlaylistId"
                                        }
                                        container.innerTube.getNextQueueAndLyricsId(
                                            videoId = radioSeedVideoId,
                                            includeRadio = true,
                                            playlistIdOverride = automixId
                                        )
                                    }
                                    else -> container.innerTube.getNextQueueAndLyricsId(
                                        videoId = radioSeedVideoId,
                                        includeRadio = true
                                    )
                                }
                            }.getOrNull()
                            // Fallback to pure RDAMVM song radio if album/playlist automix returned too few tracks
                            if (primary != null && primary.songs.size >= MIN_HEALTHY_BATCH) {
                                primary
                            } else if (useAlbumRadioParams || remotePlaylistId != null) {
                                runCatching {
                                    container.innerTube.getNextQueueAndLyricsId(
                                        videoId = radioSeedVideoId,
                                        includeRadio = true
                                    )
                                }.getOrNull() ?: primary
                            } else {
                                primary
                            }
                        }
                        val originDeferred = if (remotePlaylistId == null && playlistOriginSeed != null) {
                            async {
                                runCatching {
                                    container.innerTube.getNextQueueAndLyricsId(
                                        videoId = playlistOriginSeed.videoId,
                                        includeRadio = true
                                    )
                                }.getOrNull()
                            }
                        } else {
                            null
                        }
                        val artistDeferred = session.sourceArtistName
                            ?.takeIf { session.mode == QueueMode.ALBUM && it.isNotBlank() }
                            ?.let { artistName ->
                                async {
                                    runCatching {
                                        container.innerTube.getArtistPage(
                                            browseId = session.sourceArtistBrowseId,
                                            artistName = artistName
                                        ).topSongs
                                    }.getOrDefault(emptyList())
                                }
                            }

                        val next = nextDeferred.await()
                        val originNext = originDeferred?.await()
                        val browseId = next?.relatedBrowseId?.takeIf { it.isNotBlank() }
                            ?: originNext?.relatedBrowseId?.takeIf { it.isNotBlank() }
                        val related = if (!sessionRelatedFetched && !browseId.isNullOrBlank()) {
                            runCatching {
                                container.innerTube.getRelatedContext(browseId)
                            }.getOrNull()
                        } else {
                            null
                        }
                        val artistSongs = artistDeferred?.await().orEmpty()
                        SeedFetchResult(
                            nextResult = next,
                            originNextResult = originNext,
                            relatedContext = related,
                            albumArtistSongs = artistSongs
                        )
                    }
                }

                if (capturedSessionId != activeSessionId || container.queueSession.value.sessionId != capturedSessionId) {
                    return@launch
                }

                val nextResult = fetched.nextResult
                val originNextResult = fetched.originNextResult
                val relatedCtx = fetched.relatedContext
                val albumArtistSongs = fetched.albumArtistSongs

                if (nextResult != null || originNextResult != null) {
                    sessionInitialSeedFetched = true
                    sessionReanchoredVideoIds.add(seedSong.videoId)
                    sessionReanchoredVideoIds.add(radioSeedVideoId)
                    playlistOriginSeed?.videoId?.let(sessionReanchoredVideoIds::add)
                    if (currentSong.videoId == seedSong.videoId) {
                        nextResult?.lyricsBrowseId?.let { browseId ->
                            container.rememberLyricsBrowseId(currentSong.videoId, browseId)
                        }
                    }
                    sessionContinuationToken = nextResult?.continuationToken?.takeIf { it.isNotBlank() }
                        ?: originNextResult?.continuationToken?.takeIf { it.isNotBlank() }
                    (nextResult?.automixPlaylistId ?: originNextResult?.automixPlaylistId)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { sessionAutomixPlaylistId = it }
                    if (relatedCtx != null) {
                        sessionRelatedContext = relatedCtx
                        sessionRelatedFetched = true
                    }
                    // Preserve YouTube Music's exact RDAMVM / RDAMPL Up Next rank order as the primary stream
                    val primarySongs = nextResult?.songs.orEmpty()
                    primarySongs.forEachIndexed { idx, s ->
                        incomingCandidates.add(
                            RadioCandidate(
                                song = s,
                                source = CandidateSource.SEED_RADIO_INITIAL,
                                sourceRank = idx
                            )
                        )
                    }
                    if (originNextResult != null && primarySongs.size < RADIO_BATCH_SIZE) {
                        originNextResult.songs.forEachIndexed { idx, s ->
                            incomingCandidates.add(
                                RadioCandidate(
                                    song = s,
                                    source = CandidateSource.REANCHORED_RADIO,
                                    sourceRank = idx
                                )
                            )
                        }
                    }
                    albumArtistSongs.forEachIndexed { idx, s ->
                        incomingCandidates.add(
                            RadioCandidate(
                                song = s,
                                source = CandidateSource.SIMILAR_ARTIST_TOP,
                                sourceRank = idx
                            )
                        )
                    }
                    if (primarySongs.size < RADIO_BATCH_SIZE) {
                        relatedCtx?.songs?.forEachIndexed { idx, s ->
                            incomingCandidates.add(
                                RadioCandidate(
                                    song = s,
                                    source = CandidateSource.RELATED_TAB_SONG,
                                    sourceRank = idx
                                )
                            )
                        }
                    }
                }
            } else {
                val radioSeedId = sessionRadioSeedVideoId?.takeIf { it.isNotBlank() } ?: seedSong.videoId
                val contToken = sessionContinuationToken?.takeIf { it.isNotBlank() }
                val automixId = sessionAutomixPlaylistId?.takeIf { it.isNotBlank() }
                val nextResult = when {
                    contToken != null && sessionFetchedKeys.add("cont:$contToken") -> {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                container.innerTube.getNextQueueAndLyricsId(
                                    videoId = radioSeedId,
                                    includeRadio = true,
                                    continuationToken = contToken
                                )
                            }.getOrNull()
                        }
                    }
                    automixId != null && sessionFetchedKeys.add("automix:$automixId") -> {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                container.innerTube.getNextQueueAndLyricsId(
                                    videoId = radioSeedId,
                                    includeRadio = true,
                                    playlistIdOverride = automixId
                                )
                            }.getOrNull()
                        }
                    }
                    else -> null
                }

                if (capturedSessionId != activeSessionId || container.queueSession.value.sessionId != capturedSessionId) {
                    return@launch
                }

                if (nextResult != null) {
                    sessionContinuationToken = nextResult.continuationToken?.takeIf { it.isNotBlank() }
                    nextResult.automixPlaylistId?.takeIf { it.isNotBlank() }?.let { sessionAutomixPlaylistId = it }
                    nextResult.songs.forEachIndexed { idx, s ->
                        incomingCandidates.add(
                            RadioCandidate(
                                song = s,
                                source = CandidateSource.RADIO_CONTINUATION,
                                sourceRank = idx
                            )
                        )
                    }
                } else if (contToken != null) {
                    sessionContinuationToken = null
                }
            }

            val currentQueue = readPlayerQueue(player)
            val currentExcludedIds = currentQueue.mapTo(HashSet()) { it.videoId }.apply {
                add(seedSong.videoId)
                playlistOriginSeed?.videoId?.let(::add)
            }
            val currentLastTrack = currentQueue.lastOrNull() ?: currentSong
            val seedProfile = RadioQueueEngine.extractProfile(seedSong, sessionRelatedContext)

            var combinedPool = mergeRadioCandidates(
                existingBuffer = sessionCandidateBuffer,
                incoming = incomingCandidates,
                excludedVideoIds = currentExcludedIds
            )

            var chosenSongs = selectRadioBatch(
                seedSong = seedSong,
                lastTrack = currentLastTrack,
                candidates = combinedPool,
                relatedContext = sessionRelatedContext,
                existingQueue = currentQueue,
                recentHistoryIds = recentHistoryIds,
                preferredArtistName = session.sourceArtistName,
                avoidMusicVideos = container.avoidMusicVideos.value,
                allowGameClips = allowGameClips
            )

            // Seed-Anchored Expansion if continuation drifted or initial pool had too few genre-clean tracks
            if (chosenSongs.size < MIN_HEALTHY_BATCH) {
                val relCtx = sessionRelatedContext
                val artistsToFetch = relCtx?.similarArtists
                    .orEmpty()
                    .sortedByDescending { !it.browseId.isNullOrBlank() }
                    .filter { artist ->
                        val key = artist.browseId?.takeIf { it.isNotBlank() } ?: artist.name.lowercase()
                        key !in sessionFetchedArtistIds
                    }
                    .take(2)
                    .onEach { artist ->
                        val key = artist.browseId?.takeIf { it.isNotBlank() } ?: artist.name.lowercase()
                        sessionFetchedArtistIds.add(key)
                    }

                val playlistToFetch = relCtx?.playlists
                    .orEmpty()
                    .firstOrNull { pl ->
                        pl.browseId.isNotBlank() &&
                            pl.browseId !in sessionFetchedPlaylistIds &&
                            RadioQueueEngine.isSeedPlaylistCompatible(seedProfile, pl.title, seedSong.artist)
                    }
                    ?.also { sessionFetchedPlaylistIds.add(it.browseId) }

                val reanchorSong = sessionVerifiedAnchorSongs
                    .firstOrNull { it.videoId.isNotBlank() && it.videoId !in sessionReanchoredVideoIds }
                    ?.also { sessionReanchoredVideoIds.add(it.videoId) }

                if (artistsToFetch.isNotEmpty() || playlistToFetch != null || reanchorSong != null) {
                    val expanded = expandSeedAnchoredCandidates(
                        container = container,
                        seedSong = seedSong,
                        seedProfile = seedProfile,
                        relatedCtx = relCtx,
                        artistsToFetch = artistsToFetch,
                        playlistToFetch = playlistToFetch,
                        reanchorSong = reanchorSong
                    )

                    if (capturedSessionId != activeSessionId || container.queueSession.value.sessionId != capturedSessionId) {
                        return@launch
                    }

                    if (expanded.isNotEmpty()) {
                        incomingCandidates.addAll(expanded)
                        val refreshedQueue = readPlayerQueue(player)
                        val refreshedExcluded = refreshedQueue.mapTo(HashSet()) { it.videoId }.apply {
                            add(seedSong.videoId)
                            playlistOriginSeed?.videoId?.let(::add)
                        }
                        combinedPool = mergeRadioCandidates(
                            existingBuffer = sessionCandidateBuffer,
                            incoming = incomingCandidates,
                            excludedVideoIds = refreshedExcluded
                        )
                        chosenSongs = selectRadioBatch(
                            seedSong = seedSong,
                            lastTrack = refreshedQueue.lastOrNull() ?: currentSong,
                            candidates = combinedPool,
                            relatedContext = sessionRelatedContext,
                            existingQueue = refreshedQueue,
                            recentHistoryIds = recentHistoryIds,
                            preferredArtistName = session.sourceArtistName,
                            avoidMusicVideos = container.avoidMusicVideos.value,
                            allowGameClips = allowGameClips
                        )
                    }
                }
            }

            if (capturedSessionId != activeSessionId || container.queueSession.value.sessionId != capturedSessionId) {
                return@launch
            }

            val sourceSummary = combinedPool.groupingBy { it.source }.eachCount()
            val appendOutcome = if (chosenSongs.isNotEmpty()) {
                appendRadioSongs(
                    player = player,
                    container = container,
                    songs = chosenSongs,
                    sessionId = capturedSessionId,
                    seedSong = seedSong,
                    poolSummary = "sources=$sourceSummary buckets=${seedProfile.buckets} scene=${seedProfile.scene}",
                    allowGameClips = allowGameClips
                )
            } else {
                Log.i(
                    TAG,
                    "Auto-Radio session=$capturedSessionId found 0 clean tracks (sources=$sourceSummary buckets=${seedProfile.buckets})"
                )
                AutoRadioAppendResult(0, emptySet(), emptySet())
            }

            // Retain clean unused candidates in buffer for next turn before hitting continuation again
            val latestExcluded = readPlayerQueue(player).mapTo(HashSet()) { it.videoId }.apply {
                add(seedSong.videoId)
                playlistOriginSeed?.videoId?.let(::add)
                addAll(appendOutcome.appendedIds)
                addAll(appendOutcome.rejectedIds)
            }
            sessionCandidateBuffer.clear()
            for (cand in combinedPool) {
                if (cand.song.videoId in latestExcluded) continue
                val candProfile = RadioQueueEngine.extractProfile(cand.song, null)
                if (!RadioQueueEngine.isHardContrast(seedProfile, candProfile)) {
                    sessionCandidateBuffer.add(cand)
                    if (sessionCandidateBuffer.size >= MAX_CANDIDATE_BUFFER) break
                }
            }
        }
    }

    private suspend fun appendRadioSongs(
        player: ExoPlayer,
        container: AppContainer,
        songs: List<Song>,
        sessionId: Long,
        seedSong: Song,
        poolSummary: String,
        targetCount: Int = RADIO_BATCH_SIZE,
        allowGameClips: Boolean = VideoContentClassifier.isGameOrAnimeClip(seedSong)
    ): AutoRadioAppendResult {
        val preferOfficial = container.preferOfficialAudio.value || container.avoidMusicVideos.value
        val avoidMv = container.avoidMusicVideos.value
        val existingIds = readPlayerQueue(player).mapTo(HashSet()) { it.videoId }
        val rejectedIds = HashSet<String>()
        val resolvedSongs = withContext(Dispatchers.IO) {
            val candidatesToProcess = songs.take(targetCount + 6)
            val semaphore = Semaphore(4)
            val resolvedList = coroutineScope {
                candidatesToProcess.mapIndexed { idx, candidate ->
                    async {
                        val resolved = if (preferOfficial) {
                            semaphore.withPermit {
                                container.officialAudioResolver.resolveOfficialAudio(candidate)
                            }
                        } else {
                            candidate
                        }
                        idx to (candidate to resolved)
                    }
                }.awaitAll().sortedBy { it.first }
            }

            val strictSongs = ArrayList<Song>(targetCount)
            val fallbackSongs = ArrayList<Song>(targetCount)
            for ((_, pair) in resolvedList) {
                if (strictSongs.size >= targetCount) break
                val (candidate, resolved) = pair
                if (resolved.videoId.isBlank() || !existingIds.add(resolved.videoId)) {
                    if (candidate.videoId.isNotBlank()) rejectedIds.add(candidate.videoId)
                    continue
                }
                val isClip = VideoContentClassifier.isGameOrAnimeClip(resolved)
                val isVideo = VideoContentClassifier.isMusicVideoOrYoutubeVideo(resolved)
                if ((allowGameClips || !isClip) && (!avoidMv || !isVideo)) {
                    strictSongs.add(resolved)
                } else if (fallbackSongs.size < targetCount && resolved.musicVideoType != MusicVideoType.OMV) {
                    fallbackSongs.add(resolved)
                } else {
                    if (candidate.videoId.isNotBlank()) rejectedIds.add(candidate.videoId)
                    rejectedIds.add(resolved.videoId)
                }
            }
            if (strictSongs.size >= MIN_HEALTHY_BATCH) {
                strictSongs
            } else {
                (strictSongs + fallbackSongs).take(targetCount)
            }
        }
        val activeSession = container.queueSession.value
        if (sessionId != activeSessionId || activeSession.sessionId != sessionId) {
            return AutoRadioAppendResult(0, emptySet(), rejectedIds)
        }
        if ((!container.autoplayEnabled.value && !activeSession.forceRadio) || activeSession.hasPendingExternalTracks) {
            return AutoRadioAppendResult(0, emptySet(), rejectedIds)
        }
        if (resolvedSongs.isEmpty()) {
            return AutoRadioAppendResult(0, emptySet(), rejectedIds)
        }

        // Keep YouTube Music's curated radio flow order (including "Mulai Radio")
        val orderedSongs = resolvedSongs

        val toAdd = orderedSongs.map { song ->
            MediaItemMapper.toMediaItem(
                song.copy(
                    isAutoRadio = true,
                    isPriorityNext = false,
                    queueEntryId = java.util.UUID.randomUUID().toString()
                )
            )
        }
        val shuffleEnabled = player.shuffleModeEnabled
        val oldOrder = if (shuffleEnabled) readShuffleTraversalOrder(player) else emptyList()
        val startIdx = player.mediaItemCount
        player.addMediaItems(toAdd)
        if (shuffleEnabled && oldOrder.isNotEmpty()) {
            val appended = oldOrder + (startIdx until (startIdx + toAdd.size))
            player.setShuffleOrder(
                ShuffleOrder.DefaultShuffleOrder(appended.toIntArray(), System.currentTimeMillis())
            )
        }
        for (song in orderedSongs) {
            if (song.videoId.isNotBlank() && sessionVerifiedAnchorSongs.none { it.videoId == song.videoId }) {
                sessionVerifiedAnchorSongs.addLast(song)
                while (sessionVerifiedAnchorSongs.size > MAX_VERIFIED_ANCHORS) {
                    sessionVerifiedAnchorSongs.removeFirst()
                }
            }
        }
        preloadUpcoming(player)
        Log.i(
            TAG,
            "Auto-Radio session=$sessionId appended ${toAdd.size} tracks for seed=${seedSong.videoId} mode=${container.queueSession.value.mode} ($poolSummary buffer=${sessionCandidateBuffer.size})"
        )
        val appendedIds = orderedSongs.mapTo(HashSet()) { it.videoId }
        return AutoRadioAppendResult(toAdd.size, appendedIds, rejectedIds)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            notificationLyricsManager?.clear()
            stopSelf()
        }
    }

    override fun onDestroy() {
        val appContainer = (application as ZukaTuneApp).container
        appContainer.playbackQueueBridge = null
        radioJob?.cancel()
        recoveryJob?.cancel()
        failedFallbackVideoIdsByEntry.clear()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        connectivityManager = null
        notificationLyricsManager?.clear()
        notificationLyricsManager = null
        exoPlayer?.let { player ->
            val container = (application as ZukaTuneApp).container
            flushRecapEventIfEligible(container, detachedOnDestroy = true)
            finalizeCacheTrack(
                container = container,
                reachedNaturalEnd = false,
                nextActiveVideoId = null,
                detached = true
            )
            container.playbackHistoryReporter.onTrackEnded(player.currentPosition.coerceAtLeast(0L))
        }
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PlaybackService"
        const val ACTION_DISABLE_NOTIFICATION_LYRICS = "com.zukatune.app.action.DISABLE_NOTIFICATION_LYRICS"
        private const val ALBUM_RADIO_PARAMS = "wAEB"
        private val TRANSIENT_RECOVERY_DELAYS_MS = longArrayOf(1_000L, 2_500L)
        private const val RADIO_BATCH_SIZE = 15
        private const val REFILL_THRESHOLD = 5
        private const val MIN_HEALTHY_BATCH = 4
        private const val MAX_CANDIDATE_BUFFER = 80
        private const val MAX_VERIFIED_ANCHORS = 15
        private const val MIN_RECAP_PLAY_MS = 10_000L
    }
}
