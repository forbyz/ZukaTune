package com.zukatune.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.util.Log
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import com.zukatune.app.data.stream.AdjustableCacheEvictor
import com.zukatune.app.data.auth.AccountStore
import com.zukatune.app.data.auth.SpotifyAccountStore
import com.zukatune.app.data.db.AppDatabase
import com.zukatune.app.data.db.LyricsCacheEntity
import com.zukatune.app.data.db.LyricsDao
import com.zukatune.app.data.db.SongEntity
import com.zukatune.app.data.db.SpotifyTrackMapEntity
import com.zukatune.app.data.stream.SongDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import com.zukatune.app.data.innertube.InnerTubeClient
import com.zukatune.app.data.innertube.PlaybackHistoryReporter
import com.zukatune.app.data.lyrics.LrcLibProvider
import com.zukatune.app.data.lyrics.LyricsCacheRecord
import com.zukatune.app.data.lyrics.LyricsCacheStore
import com.zukatune.app.data.lyrics.LyricsEnhancerRepository
import com.zukatune.app.data.lyrics.LyricsRepository
import com.zukatune.app.data.lyrics.SimpMusicProvider
import com.zukatune.app.data.lyrics.YouTubeMusicLyricsProvider
import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.data.spotify.SpotifyApiClient
import com.zukatune.app.data.spotify.SpotifyAuthClient
import com.zukatune.app.data.spotify.SpotifyHashStore
import com.zukatune.app.data.spotify.SpotifyTrackMatcher
import com.zukatune.app.data.stream.StreamResolver
import com.zukatune.app.model.AdaptiveCachePolicy
import com.zukatune.app.model.AudioQuality
import com.zukatune.app.model.CacheRetentionPolicy
import com.zukatune.app.model.QueueMode
import com.zukatune.app.model.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import com.zukatune.app.playback.CoilBitmapLoader
import com.zukatune.app.playback.OfficialAudioResolver
import com.zukatune.app.playback.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import com.zukatune.app.ui.theme.AccentColorMode
import com.zukatune.app.ui.theme.PlayerLayout
import com.zukatune.app.ui.theme.PlayerStyleConfig
import com.zukatune.app.ui.theme.ThemeConfig
import com.zukatune.app.ui.theme.ThemePreset
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

data class QueueSession(
    val sessionId: Long = 0L,
    val mode: QueueMode = QueueMode.NON_PLAYLIST_RADIO,
    val seedSong: Song? = null,
    val albumPlaylistId: String? = null,
    val sourcePlaylistId: String? = null,
    val sourceArtistName: String? = null,
    val sourceArtistBrowseId: String? = null,
    val hasPendingExternalTracks: Boolean = false,
    val forceRadio: Boolean = false
)

data class QueueRemoval(
    val song: Song,
    val index: Int,
    val removedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class RecentSearchEntry(
    val query: String,
    val count: Int = 1,
    val lastUsedAtMs: Long = System.currentTimeMillis()
)

interface PlaybackQueueBridge {
    fun insertAfterCurrent(songs: List<Song>)
    fun insertPriorityNext(songs: List<Song>)
    fun appendManual(songs: List<Song>)
    fun moveItem(fromIndex: Int, toIndex: Int)
    fun moveItemToNext(fromIndex: Int)
    fun removeItemAt(index: Int): QueueRemoval?
    fun restoreRemovedItem(removal: QueueRemoval): Boolean
    fun clearUpcomingAutoRadio()
}

/**
 * Manual Dependency Injection container — zero reflection, zero codegen DI overhead.
 */
class AppContainer(context: Context) {

    val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("zukatune_prefs", Context.MODE_PRIVATE)
    private val fullPlayPrefs = appContext.getSharedPreferences("zukatune_full_play_counts", Context.MODE_PRIVATE)

    private val _audioQuality = MutableStateFlow(
        AudioQuality.fromName(prefs.getString(KEY_AUDIO_QUALITY, AudioQuality.HIGH.name))
    )
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _notificationLyricsEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_NOTIFICATION_LYRICS, false)
    )
    val notificationLyricsEnabled: StateFlow<Boolean> = _notificationLyricsEnabled.asStateFlow()

    private val _ytHistorySyncEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_YT_HISTORY_SYNC, true)
    )
    val ytHistorySyncEnabled: StateFlow<Boolean> = _ytHistorySyncEnabled.asStateFlow()

    private val _artistIncludeMv = MutableStateFlow(
        prefs.getBoolean(KEY_ARTIST_INCLUDE_MV, false)
    )
    val artistIncludeMv: StateFlow<Boolean> = _artistIncludeMv.asStateFlow()

    private val _artistIncludeLive = MutableStateFlow(
        prefs.getBoolean(KEY_ARTIST_INCLUDE_LIVE, false)
    )
    val artistIncludeLive: StateFlow<Boolean> = _artistIncludeLive.asStateFlow()

    private val _preferOfficialAudio = MutableStateFlow(
        prefs.getBoolean(KEY_PREFER_OFFICIAL_AUDIO, true)
    )
    val preferOfficialAudio: StateFlow<Boolean> = _preferOfficialAudio.asStateFlow()

    private val _avoidMusicVideos = MutableStateFlow(
        prefs.getBoolean(KEY_AVOID_MUSIC_VIDEOS, true)
    )
    val avoidMusicVideos: StateFlow<Boolean> = _avoidMusicVideos.asStateFlow()

    private val _autoplayEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AUTOPLAY_ENABLED, true)
    )
    val autoplayEnabled: StateFlow<Boolean> = _autoplayEnabled.asStateFlow()

    private val _playerStyleConfig = MutableStateFlow(loadPlayerStyleConfig())
    val playerStyleConfig: StateFlow<PlayerStyleConfig> = _playerStyleConfig.asStateFlow()

    private val _themeConfig = MutableStateFlow(loadThemeConfig())
    val themeConfig: StateFlow<ThemeConfig> = _themeConfig.asStateFlow()

    private val _recentSearches = MutableStateFlow(loadRecentSearches())
    val recentSearches: StateFlow<List<RecentSearchEntry>> = _recentSearches.asStateFlow()

    @Volatile
    var playbackQueueBridge: PlaybackQueueBridge? = null

    private val _authSessionExpired = MutableStateFlow(false)
    val authSessionExpired: StateFlow<Boolean> = _authSessionExpired.asStateFlow()

    private val _lyricsOffsets = MutableStateFlow<Map<String, Long>>(emptyMap())
    val lyricsOffsets: StateFlow<Map<String, Long>> = _lyricsOffsets.asStateFlow()

    private val sessionCounter = AtomicLong(0L)
    private val _queueSession = MutableStateFlow(QueueSession())
    val queueSession: StateFlow<QueueSession> = _queueSession.asStateFlow()

    val accountStore: AccountStore by lazy { AccountStore(appContext) }
    val spotifyAccountStore: SpotifyAccountStore by lazy { SpotifyAccountStore(appContext) }

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    private fun readAvailableStorageBytes(): Long = runCatching {
        val dir = appContext.cacheDir.also { if (!it.exists()) it.mkdirs() }
        StatFs(dir.absolutePath).availableBytes
    }.getOrDefault(0L)

    private val _audioCacheLimitMb = MutableStateFlow(
        AdaptiveCachePolicy.snapMb(prefs.getInt(KEY_CACHE_LIMIT_MB, DEFAULT_CACHE_LIMIT_MB))
    )
    val audioCacheLimitMb: StateFlow<Int> = _audioCacheLimitMb.asStateFlow()

    private val _adaptiveCacheEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_ADAPTIVE_CACHE_ENABLED, true)
    )
    val adaptiveCacheEnabled: StateFlow<Boolean> = _adaptiveCacheEnabled.asStateFlow()

    private val _availableStorageBytes = MutableStateFlow(readAvailableStorageBytes())
    val availableStorageBytes: StateFlow<Long> = _availableStorageBytes.asStateFlow()

    private val _effectiveAudioCacheLimitMb = MutableStateFlow(
        AdaptiveCachePolicy.computeEffectiveLimitMb(
            configuredMaxMb = _audioCacheLimitMb.value,
            availableStorageBytes = _availableStorageBytes.value,
            adaptiveEnabled = _adaptiveCacheEnabled.value
        )
    )
    val effectiveAudioCacheLimitMb: StateFlow<Int> = _effectiveAudioCacheLimitMb.asStateFlow()

    private val cacheEvictor = AdjustableCacheEvictor(
        _effectiveAudioCacheLimitMb.value.toLong() * BYTES_PER_MB
    )

    private val _audioCacheUsageBytes = MutableStateFlow(0L)
    val audioCacheUsageBytes: StateFlow<Long> = _audioCacheUsageBytes.asStateFlow()

    fun isCachingDisabled(): Boolean = _effectiveAudioCacheLimitMb.value <= 0

    @OptIn(UnstableApi::class)
    val audioCache: SimpleCache by lazy {
        val cacheDir = File(appContext.cacheDir, "audio_cache")
        SimpleCache(
            cacheDir,
            cacheEvictor,
            StandaloneDatabaseProvider(appContext)
        )
    }

    private fun cacheKey(videoId: String, quality: AudioQuality) = "${videoId}_${quality.name}"

    @OptIn(UnstableApi::class)
    private fun isFullyCached(key: String): Boolean {
        val length = ContentMetadata.getContentLength(audioCache.getContentMetadata(key))
        return length > 0L && audioCache.isCached(key, 0L, length)
    }

    /** Key cache audio yang sudah utuh (kualitas apa pun), atau null jika belum tersimpan penuh. */
    @OptIn(UnstableApi::class)
    fun fullyCachedKeyFor(videoId: String): String? {
        val preferred = _audioQuality.value
        val order = listOf(preferred) + AudioQuality.entries.filter { it != preferred }
        return order.map { cacheKey(videoId, it) }.firstOrNull { isFullyCached(it) }
    }

    fun getFullPlayCount(videoId: String): Int {
        if (videoId.isBlank()) return 0
        return fullPlayPrefs.getInt(videoId, 0)
    }

    fun incrementFullPlayCount(videoId: String): Int {
        if (videoId.isBlank() || videoId.startsWith(Song.LOCAL_VIDEO_ID_PREFIX)) return 0
        val next = fullPlayPrefs.getInt(videoId, 0) + 1
        fullPlayPrefs.edit().putInt(videoId, next).apply()
        return next
    }

    fun isManuallyDownloaded(videoId: String): Boolean {
        if (videoId.isBlank()) return false
        return videoId in (prefs.getStringSet(KEY_MANUAL_DOWNLOAD_IDS, emptySet()) ?: emptySet())
    }

    fun markManuallyDownloaded(videoId: String) {
        if (videoId.isBlank() || videoId.startsWith(Song.LOCAL_VIDEO_ID_PREFIX)) return
        val current = prefs.getStringSet(KEY_MANUAL_DOWNLOAD_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (current.add(videoId)) {
            prefs.edit().putStringSet(KEY_MANUAL_DOWNLOAD_IDS, current).apply()
        }
    }

    fun unmarkManuallyDownloaded(videoId: String) {
        if (videoId.isBlank()) return
        val current = prefs.getStringSet(KEY_MANUAL_DOWNLOAD_IDS, emptySet())?.toMutableSet() ?: return
        if (current.remove(videoId)) {
            prefs.edit().putStringSet(KEY_MANUAL_DOWNLOAD_IDS, current).apply()
        }
    }

    suspend fun isCacheRetentionEligible(videoId: String): Boolean = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.startsWith(Song.LOCAL_VIDEO_ID_PREFIX)) return@withContext false
        val isLiked = runCatching { database.songDao().getById(videoId)?.isLiked == true }.getOrDefault(false)
        CacheRetentionPolicy.shouldRetainInCache(
            fullPlayCount = getFullPlayCount(videoId),
            isLiked = isLiked,
            isManuallyDownloaded = isManuallyDownloaded(videoId)
        )
    }

    private fun extractVideoIdFromCacheKey(key: String): String? {
        for (q in AudioQuality.entries.sortedByDescending { it.name.length }) {
            val suffix = "_${q.name}"
            if (key.endsWith(suffix) && key.length > suffix.length) {
                return key.removeSuffix(suffix)
            }
        }
        return null
    }

    @OptIn(UnstableApi::class)
    suspend fun evictSongCacheIfNotEligible(videoId: String) {
        if (videoId.isBlank() || videoId.startsWith(Song.LOCAL_VIDEO_ID_PREFIX)) return
        if (!isCacheRetentionEligible(videoId)) {
            removeSongFromCache(videoId)
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun evictIneligibleCachedAudio(excludeVideoId: String? = null) = withContext(Dispatchers.IO) {
        val keys = runCatching { audioCache.keys.toList() }.getOrDefault(emptyList())
        for (key in keys) {
            val videoId = extractVideoIdFromCacheKey(key) ?: continue
            if (!excludeVideoId.isNullOrBlank() && videoId == excludeVideoId) continue
            if (!isCacheRetentionEligible(videoId)) {
                runCatching { audioCache.removeResource(key) }
            }
        }
        refreshAudioCacheUsage()
    }

    /** Lagu yang memenuhi syarat retensi (>= 3x putar penuh tanpa skip / favorit / unduhan manual) yang audionya utuh di cache. */
    suspend fun loadCachedSongs(): List<Song> = withContext(Dispatchers.IO) {
        if (isCachingDisabled()) return@withContext emptyList()
        runCatching {
            database.songDao().getAllSongs()
                .filter {
                    !it.videoId.startsWith(Song.LOCAL_VIDEO_ID_PREFIX) &&
                        fullyCachedKeyFor(it.videoId) != null &&
                        isCacheRetentionEligible(it.videoId)
                }
                .sortedByDescending { it.lastPlayedAt }
                .map { it.toSong() }
        }.getOrDefault(emptyList())
    }

    @OptIn(UnstableApi::class)
    private fun recomputeEffectiveCacheLimitAndApply() {
        val avail = readAvailableStorageBytes()
        _availableStorageBytes.value = avail
        val effectiveMb = AdaptiveCachePolicy.computeEffectiveLimitMb(
            configuredMaxMb = _audioCacheLimitMb.value,
            availableStorageBytes = avail,
            adaptiveEnabled = _adaptiveCacheEnabled.value
        )
        _effectiveAudioCacheLimitMb.value = effectiveMb
        runCatching { cacheEvictor.setMaxBytes(audioCache, effectiveMb.toLong() * BYTES_PER_MB) }
    }

    @OptIn(UnstableApi::class)
    suspend fun refreshAudioCacheUsage() = withContext(Dispatchers.IO) {
        recomputeEffectiveCacheLimitAndApply()
        _audioCacheUsageBytes.value = runCatching { audioCache.cacheSpace }.getOrDefault(0L)
    }

    @OptIn(UnstableApi::class)
    suspend fun setAudioCacheLimitMb(limitMb: Int) = withContext(Dispatchers.IO) {
        val snapped = AdaptiveCachePolicy.snapMb(limitMb)
        _audioCacheLimitMb.value = snapped
        prefs.edit().putInt(KEY_CACHE_LIMIT_MB, snapped).apply()
        recomputeEffectiveCacheLimitAndApply()
        if (_effectiveAudioCacheLimitMb.value <= 0) {
            clearAudioCache()
        } else {
            _audioCacheUsageBytes.value = runCatching { audioCache.cacheSpace }.getOrDefault(0L)
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun setAdaptiveCacheEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        _adaptiveCacheEnabled.value = enabled
        prefs.edit().putBoolean(KEY_ADAPTIVE_CACHE_ENABLED, enabled).apply()
        recomputeEffectiveCacheLimitAndApply()
        if (_effectiveAudioCacheLimitMb.value <= 0) {
            clearAudioCache()
        } else {
            _audioCacheUsageBytes.value = runCatching { audioCache.cacheSpace }.getOrDefault(0L)
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun clearAudioCache() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY_MANUAL_DOWNLOAD_IDS).apply()
        runCatching {
            audioCache.keys.toList().forEach { key ->
                runCatching { audioCache.removeResource(key) }
            }
        }
        refreshAudioCacheUsage()
    }

    @OptIn(UnstableApi::class)
    suspend fun removeSongFromCache(videoId: String) = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext
        AudioQuality.entries.forEach { q ->
            runCatching { audioCache.removeResource(cacheKey(videoId, q)) }
        }
        refreshAudioCacheUsage()
    }

    /** Hapus lirik, terjemahan, dan romaji yang tersimpan (DB + memori). */
    suspend fun clearLyricsCache() = withContext(Dispatchers.IO) {
        runCatching { database.lyricsDao().clearAll() }
        runCatching { database.lyricsExtraDao().clearAll() }
        lyricsRepository.clearMemoryCache()
        lyricsEnhancer.clearMemoryCache()
        _lyricsOffsets.value = emptyMap()
    }

    val innerTube: InnerTubeClient by lazy {
        InnerTubeClient(
            httpClient = NetworkClient.okHttpClient,
            sessionProvider = { accountStore.currentSession() },
            onInvalidDataSyncId = { accountStore.clearDataSyncId() },
            onAuthExpired = { markAuthSessionExpired() }
        )
    }

    private val connectivityManager: ConnectivityManager? by lazy {
        appContext.getSystemService(ConnectivityManager::class.java)
    }

    fun isNetworkOnline(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val historyReporterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val playbackHistoryReporter: PlaybackHistoryReporter by lazy {
        PlaybackHistoryReporter(
            gateway = innerTube,
            isLoggedInProvider = { accountStore.isLoggedIn },
            isEnabledProvider = { _ytHistorySyncEnabled.value },
            isOnlineProvider = { isNetworkOnline() },
            scope = historyReporterScope,
            logger = { msg -> Log.i("PlaybackHistory", msg) }
        )
    }

    val coilBitmapLoader: CoilBitmapLoader by lazy { CoilBitmapLoader(appContext) }

    val streamResolver: StreamResolver by lazy {
        StreamResolver(innerTube = innerTube, httpClient = NetworkClient.okHttpClient)
    }

    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(
            lyricsStore = RoomLyricsCacheStore(database.lyricsDao()),
            providers = listOf(
                LrcLibProvider(NetworkClient.okHttpClient),
                SimpMusicProvider(NetworkClient.okHttpClient),
                YouTubeMusicLyricsProvider(innerTube)
            )
        )
    }

    private class RoomLyricsCacheStore(
        private val dao: LyricsDao
    ) : LyricsCacheStore {
        override suspend fun get(videoId: String): LyricsCacheRecord? =
            dao.get(videoId)?.let {
                LyricsCacheRecord(
                    videoId = it.videoId,
                    syncedLrc = it.syncedLrc,
                    plainText = it.plainText,
                    source = it.source,
                    updatedAt = it.updatedAt,
                    offsetMs = it.offsetMs
                )
            }

        override suspend fun upsert(record: LyricsCacheRecord) {
            dao.upsert(
                LyricsCacheEntity(
                    videoId = record.videoId,
                    syncedLrc = record.syncedLrc,
                    plainText = record.plainText,
                    source = record.source,
                    updatedAt = record.updatedAt,
                    offsetMs = record.offsetMs
                )
            )
        }

        override suspend fun getOffset(videoId: String): Long? = dao.getOffset(videoId)

        override suspend fun updateOffset(videoId: String, offsetMs: Long) {
            dao.updateOffset(videoId, offsetMs)
        }

        override suspend fun delete(videoId: String) {
            dao.delete(videoId)
        }

        override suspend fun clearAll() {
            dao.clearAll()
        }
    }

    val lyricsEnhancer: LyricsEnhancerRepository by lazy {
        LyricsEnhancerRepository(appContext, extraDao = database.lyricsExtraDao())
    }

    val officialAudioResolver: OfficialAudioResolver by lazy {
        OfficialAudioResolver(innerTube = innerTube)
    }

    val spotifyAuthClient: SpotifyAuthClient by lazy {
        SpotifyAuthClient(NetworkClient.okHttpClient)
    }

    val spotifyHashStore: SpotifyHashStore by lazy { SpotifyHashStore() }

    val spotifyApiClient: SpotifyApiClient by lazy {
        SpotifyApiClient(
            authClient = spotifyAuthClient,
            hashStore = spotifyHashStore,
            httpClient = NetworkClient.okHttpClient,
            credentialsProvider = { spotifyAccountStore.currentCredentials() }
        )
    }

    val spotifyTrackMatcher: SpotifyTrackMatcher by lazy {
        SpotifyTrackMatcher(
            searchSongs = { query -> innerTube.searchSongs(query) },
            readCachedVideoId = { spotifyId -> database.spotifyTrackMapDao().get(spotifyId)?.videoId },
            writeCachedVideoId = { spotifyId, videoId, score ->
                database.spotifyTrackMapDao().upsert(
                    SpotifyTrackMapEntity(
                        spotifyTrackId = spotifyId,
                        videoId = videoId,
                        matchScore = score,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            },
            avoidMusicVideosProvider = { _avoidMusicVideos.value },
            searchVideos = { query -> innerTube.searchVideos(query) },
            deleteCachedVideoId = { spotifyId -> database.spotifyTrackMapDao().delete(spotifyId) },
            isVideoPlayable = { videoId ->
                fullyCachedKeyFor(videoId) != null ||
                    streamResolver.resolve(videoId, _audioQuality.value) != null
            },
            isVideoKnownUnplayable = { videoId ->
                fullyCachedKeyFor(videoId) == null && streamResolver.isKnownUnplayable(videoId)
            }
        )
    }

    val playerController: PlayerController by lazy { PlayerController(appContext, this) }

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val songDownloader: SongDownloader by lazy {
        SongDownloader(
            cache = audioCache,
            streamResolver = streamResolver,
            qualityProvider = { _audioQuality.value },
            isCached = { videoId -> fullyCachedKeyFor(videoId) != null },
            onSongDownloaded = { song ->
                if (isCachingDisabled()) {
                    removeSongFromCache(song.videoId)
                    return@SongDownloader
                }
                markManuallyDownloaded(song.videoId)
                // Simpan metadata lagu (tanpa menimpa like/riwayat) + lirik & terjemahan untuk offline.
                runCatching {
                    if (database.songDao().getById(song.videoId) == null) {
                        database.songDao().upsert(SongEntity.fromSong(song))
                    }
                }
                runCatching {
                    lyricsRepository.getLyrics(song)?.let { lyricsEnhancer.enhanceLyrics(song, it) }
                }
                refreshAudioCacheUsage()
            },
            scope = downloadScope
        )
    }

    // Tiny cache mapping videoId -> YT Music MPLYt_* lyrics browseId discovered during /next
    private val lyricsBrowseIdCache = LruCache<String, String>(64)

    fun rememberLyricsBrowseId(videoId: String, browseId: String) {
        if (videoId.isNotBlank() && browseId.isNotBlank()) {
            synchronized(lyricsBrowseIdCache) {
                lyricsBrowseIdCache.put(videoId, browseId)
            }
        }
    }

    fun getRememberedLyricsBrowseId(videoId: String): String? =
        synchronized(lyricsBrowseIdCache) { lyricsBrowseIdCache.get(videoId) }

    fun startQueueSession(
        mode: QueueMode,
        seedSong: Song?,
        albumPlaylistId: String? = null,
        sourcePlaylistId: String? = null,
        sourceArtistName: String? = null,
        sourceArtistBrowseId: String? = null,
        hasPendingExternalTracks: Boolean = false,
        forceRadio: Boolean = false
    ): QueueSession {
        val next = QueueSession(
            sessionId = sessionCounter.incrementAndGet(),
            mode = mode,
            seedSong = seedSong,
            albumPlaylistId = albumPlaylistId?.takeIf { it.isNotBlank() },
            sourcePlaylistId = sourcePlaylistId?.removePrefix("VL")?.takeIf { it.isNotBlank() },
            sourceArtistName = sourceArtistName?.takeIf { it.isNotBlank() },
            sourceArtistBrowseId = sourceArtistBrowseId?.takeIf { it.isNotBlank() },
            hasPendingExternalTracks = hasPendingExternalTracks,
            forceRadio = forceRadio
        )
        _queueSession.value = next
        return next
    }

    fun clearForceRadio(sessionId: Long) {
        _queueSession.update { cur ->
            if (cur.sessionId == sessionId && cur.forceRadio) cur.copy(forceRadio = false) else cur
        }
    }

    fun setQueueSessionPendingExternalTracks(sessionId: Long, hasPending: Boolean) {
        _queueSession.update { cur ->
            if (cur.sessionId == sessionId) cur.copy(hasPendingExternalTracks = hasPending) else cur
        }
    }

    fun getLyricsOffsetMs(videoId: String): Long =
        _lyricsOffsets.value[videoId] ?: 0L

    suspend fun loadLyricsOffsetMs(videoId: String): Long {
        if (videoId.isBlank()) return 0L
        _lyricsOffsets.value[videoId]?.let { return it }
        val dbOffset = withContext(Dispatchers.IO) {
            runCatching { database.lyricsDao().getOffset(videoId) }.getOrNull() ?: 0L
        }
        val clamped = dbOffset.coerceIn(-MAX_LYRICS_OFFSET_MS, MAX_LYRICS_OFFSET_MS)
        _lyricsOffsets.update { it + (videoId to clamped) }
        return clamped
    }

    suspend fun setLyricsOffsetMs(videoId: String, offsetMs: Long) {
        if (videoId.isBlank()) return
        val clamped = offsetMs.coerceIn(-MAX_LYRICS_OFFSET_MS, MAX_LYRICS_OFFSET_MS)
        _lyricsOffsets.update { it + (videoId to clamped) }
        withContext(Dispatchers.IO) {
            runCatching { database.lyricsDao().updateOffset(videoId, clamped) }
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        _audioQuality.value = quality
        prefs.edit().putString(KEY_AUDIO_QUALITY, quality.name).apply()
    }

    fun setNotificationLyricsEnabled(enabled: Boolean) {
        _notificationLyricsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_NOTIFICATION_LYRICS, enabled).apply()
    }

    fun setYtHistorySyncEnabled(enabled: Boolean) {
        _ytHistorySyncEnabled.value = enabled
        prefs.edit().putBoolean(KEY_YT_HISTORY_SYNC, enabled).apply()
    }

    fun setArtistIncludeMv(enabled: Boolean) {
        _artistIncludeMv.value = enabled
        prefs.edit().putBoolean(KEY_ARTIST_INCLUDE_MV, enabled).apply()
    }

    fun setArtistIncludeLive(enabled: Boolean) {
        _artistIncludeLive.value = enabled
        prefs.edit().putBoolean(KEY_ARTIST_INCLUDE_LIVE, enabled).apply()
    }

    fun setPreferOfficialAudio(enabled: Boolean) {
        _preferOfficialAudio.value = enabled
        prefs.edit().putBoolean(KEY_PREFER_OFFICIAL_AUDIO, enabled).apply()
    }

    fun setAvoidMusicVideos(enabled: Boolean) {
        _avoidMusicVideos.value = enabled
        prefs.edit().putBoolean(KEY_AVOID_MUSIC_VIDEOS, enabled).apply()
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        _autoplayEnabled.value = enabled
        prefs.edit().putBoolean(KEY_AUTOPLAY_ENABLED, enabled).apply()
    }

    private fun loadPlayerStyleConfig(): PlayerStyleConfig {
        val defaults = PlayerStyleConfig()
        return PlayerStyleConfig(
            layout = PlayerLayout.fromName(prefs.getString(KEY_PLAYER_LAYOUT, defaults.layout.name)),
            dynamicBackdrop = prefs.getBoolean(KEY_PLAYER_DYNAMIC_BACKDROP, defaults.dynamicBackdrop),
            coverScaleAnimation = prefs.getBoolean(KEY_PLAYER_COVER_SCALE_ANIM, defaults.coverScaleAnimation),
            showVolumeSlider = prefs.getBoolean(KEY_PLAYER_SHOW_VOLUME_SLIDER, defaults.showVolumeSlider),
            showRemainingTime = prefs.getBoolean(KEY_PLAYER_SHOW_REMAINING_TIME, defaults.showRemainingTime),
            showQualityBadge = prefs.getBoolean(KEY_PLAYER_SHOW_QUALITY_BADGE, defaults.showQualityBadge),
            swipeToDismiss = prefs.getBoolean(KEY_PLAYER_SWIPE_TO_DISMISS, defaults.swipeToDismiss),
            showInlineLyrics = prefs.getBoolean(KEY_PLAYER_SHOW_INLINE_LYRICS, defaults.showInlineLyrics)
        )
    }

    fun updatePlayerStyleConfig(transform: (PlayerStyleConfig) -> PlayerStyleConfig) {
        val updated = _playerStyleConfig.updateAndGet(transform)
        prefs.edit()
            .putString(KEY_PLAYER_LAYOUT, updated.layout.name)
            .putBoolean(KEY_PLAYER_DYNAMIC_BACKDROP, updated.dynamicBackdrop)
            .putBoolean(KEY_PLAYER_COVER_SCALE_ANIM, updated.coverScaleAnimation)
            .putBoolean(KEY_PLAYER_SHOW_VOLUME_SLIDER, updated.showVolumeSlider)
            .putBoolean(KEY_PLAYER_SHOW_REMAINING_TIME, updated.showRemainingTime)
            .putBoolean(KEY_PLAYER_SHOW_QUALITY_BADGE, updated.showQualityBadge)
            .putBoolean(KEY_PLAYER_SWIPE_TO_DISMISS, updated.swipeToDismiss)
            .putBoolean(KEY_PLAYER_SHOW_INLINE_LYRICS, updated.showInlineLyrics)
            .apply()
    }

    private fun loadThemeConfig(): ThemeConfig {
        val preset = ThemePreset.fromName(prefs.getString(KEY_THEME_PRESET, ThemePreset.FULL_ANIMATION_BLUR.name))
        val accentMode = AccentColorMode.fromName(prefs.getString(KEY_THEME_ACCENT_MODE, AccentColorMode.CORAL.name))
        val defaults = preset.defaultConfig(accentMode)
        return ThemeConfig(
            preset = preset,
            accentMode = accentMode,
            trueOledBlack = prefs.getBoolean(KEY_THEME_TRUE_OLED, defaults.trueOledBlack),
            enableBlur = prefs.getBoolean(KEY_THEME_ENABLE_BLUR, defaults.enableBlur),
            enableAnimations = prefs.getBoolean(KEY_THEME_ENABLE_ANIMATIONS, defaults.enableAnimations),
            compactLists = prefs.getBoolean(KEY_THEME_COMPACT_LISTS, defaults.compactLists)
        )
    }

    private fun persistThemeConfig(config: ThemeConfig) {
        prefs.edit()
            .putString(KEY_THEME_PRESET, config.preset.name)
            .putString(KEY_THEME_ACCENT_MODE, config.accentMode.name)
            .putBoolean(KEY_THEME_TRUE_OLED, config.trueOledBlack)
            .putBoolean(KEY_THEME_ENABLE_BLUR, config.enableBlur)
            .putBoolean(KEY_THEME_ENABLE_ANIMATIONS, config.enableAnimations)
            .putBoolean(KEY_THEME_COMPACT_LISTS, config.compactLists)
            .apply()
    }

    fun selectThemePreset(preset: ThemePreset) {
        val updated = preset.defaultConfig(accentMode = _themeConfig.value.accentMode)
        _themeConfig.value = updated
        persistThemeConfig(updated)
    }

    fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        val updated = _themeConfig.updateAndGet(transform)
        persistThemeConfig(updated)
    }

    fun getSyncedYtmPlaylistId(localPlaylistId: Long): String? =
        prefs.getString("sync_ytm_pl_$localPlaylistId", null)?.takeIf { it.isNotBlank() }

    fun setSyncedYtmPlaylistId(localPlaylistId: Long, remoteId: String) {
        prefs.edit().putString("sync_ytm_pl_$localPlaylistId", remoteId.trim()).apply()
    }

    fun getSyncedSpotifyPlaylistId(localPlaylistId: Long): String? =
        prefs.getString("sync_sp_pl_$localPlaylistId", null)?.takeIf { it.isNotBlank() }

    fun setSyncedSpotifyPlaylistId(localPlaylistId: Long, remoteId: String) {
        prefs.edit().putString("sync_sp_pl_$localPlaylistId", remoteId.trim()).apply()
    }

    fun clearSyncedPlaylistLinks(localPlaylistId: Long) {
        prefs.edit()
            .remove("sync_ytm_pl_$localPlaylistId")
            .remove("sync_sp_pl_$localPlaylistId")
            .apply()
    }

    fun markAuthSessionExpired() {
        if (accountStore.isLoggedIn) {
            _authSessionExpired.value = true
        }
    }

    fun clearAuthSessionExpired() {
        _authSessionExpired.value = false
    }

    private fun loadRecentSearches(): List<RecentSearchEntry> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return runCatching {
            NetworkClient.json.decodeFromString<List<RecentSearchEntry>>(raw)
                .filter { it.query.isNotBlank() }
                .take(MAX_RECENT_SEARCHES)
        }.getOrDefault(emptyList())
    }

    private fun saveRecentSearches(entries: List<RecentSearchEntry>) {
        val encoded = runCatching { NetworkClient.json.encodeToString(entries) }.getOrNull() ?: return
        prefs.edit().putString(KEY_RECENT_SEARCHES, encoded).apply()
    }

    fun recordRecentSearch(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.length < 2) return
        val now = System.currentTimeMillis()
        val current = _recentSearches.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.query.equals(clean, ignoreCase = true) }
        val updatedEntry = if (existingIdx >= 0) {
            val existing = current.removeAt(existingIdx)
            existing.copy(query = clean, count = existing.count + 1, lastUsedAtMs = now)
        } else {
            RecentSearchEntry(query = clean, count = 1, lastUsedAtMs = now)
        }
        current.add(0, updatedEntry)
        val trimmed = current
            .sortedByDescending { it.lastUsedAtMs }
            .take(MAX_RECENT_SEARCHES)
        _recentSearches.value = trimmed
        saveRecentSearches(trimmed)
    }

    fun removeRecentSearch(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        val updated = _recentSearches.value.filterNot { it.query.equals(clean, ignoreCase = true) }
        if (updated.size != _recentSearches.value.size) {
            _recentSearches.value = updated
            saveRecentSearches(updated)
        }
    }

    companion object {
        private const val KEY_AUDIO_QUALITY = "audio_quality"
        private const val KEY_NOTIFICATION_LYRICS = "notification_lyrics_enabled"
        private const val KEY_YT_HISTORY_SYNC = "yt_history_sync_enabled"
        private const val KEY_ARTIST_INCLUDE_MV = "artist_include_mv"
        private const val KEY_ARTIST_INCLUDE_LIVE = "artist_include_live"
        private const val KEY_PREFER_OFFICIAL_AUDIO = "prefer_official_audio"
        private const val KEY_AVOID_MUSIC_VIDEOS = "avoid_music_videos"
        private const val KEY_AUTOPLAY_ENABLED = "autoplay_enabled"
        private const val KEY_PLAYER_LAYOUT = "player_layout"
        private const val KEY_PLAYER_DYNAMIC_BACKDROP = "player_dynamic_backdrop"
        private const val KEY_PLAYER_COVER_SCALE_ANIM = "player_cover_scale_anim"
        private const val KEY_PLAYER_SHOW_VOLUME_SLIDER = "player_show_volume_slider"
        private const val KEY_PLAYER_SHOW_REMAINING_TIME = "player_show_remaining_time"
        private const val KEY_PLAYER_SHOW_QUALITY_BADGE = "player_show_quality_badge"
        private const val KEY_PLAYER_SWIPE_TO_DISMISS = "player_swipe_to_dismiss"
        private const val KEY_PLAYER_SHOW_INLINE_LYRICS = "player_show_inline_lyrics"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_THEME_ACCENT_MODE = "theme_accent_mode"
        private const val KEY_THEME_TRUE_OLED = "theme_true_oled"
        private const val KEY_THEME_ENABLE_BLUR = "theme_enable_blur"
        private const val KEY_THEME_ENABLE_ANIMATIONS = "theme_enable_animations"
        private const val KEY_THEME_COMPACT_LISTS = "theme_compact_lists"
        private const val KEY_CACHE_LIMIT_MB = "audio_cache_limit_mb"
        private const val KEY_ADAPTIVE_CACHE_ENABLED = "adaptive_cache_enabled"
        private const val KEY_MANUAL_DOWNLOAD_IDS = "manual_download_ids"
        private const val KEY_RECENT_SEARCHES = "recent_search_queries_v1"
        private const val MAX_RECENT_SEARCHES = 30
        const val DEFAULT_CACHE_LIMIT_MB = 500
        val CACHE_LIMIT_OPTIONS_MB = listOf(0, 250, 500, 1000, 2000)
        private const val BYTES_PER_MB = 1024L * 1024L
        const val MAX_LYRICS_OFFSET_MS = 10_000L
    }
}
