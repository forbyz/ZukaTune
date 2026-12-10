package com.zukatune.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zukatune.app.AppContainer
import com.zukatune.app.QueueRemoval
import com.zukatune.app.data.auth.AuthSession
import com.zukatune.app.data.auth.SpotifyAuthSession
import com.zukatune.app.data.db.FavoriteAlbumEntity
import com.zukatune.app.data.db.FavoriteRemotePlaylistEntity
import com.zukatune.app.data.db.LocalArtistRow
import com.zukatune.app.data.db.PlaylistEntity
import com.zukatune.app.data.db.PlaylistSongCrossRef
import com.zukatune.app.data.db.PlaylistWithSongs
import com.zukatune.app.data.db.SongEntity
import com.zukatune.app.data.db.SpotifyTrackMapEntity
import com.zukatune.app.data.innertube.VideoContentClassifier
import com.zukatune.app.data.lyrics.LyricsQueryCleaner
import com.zukatune.app.data.local.DeviceAudioScanner
import com.zukatune.app.data.spotify.LocalPlaylistSyncMatcher
import com.zukatune.app.data.spotify.SpotifyAuthException
import com.zukatune.app.model.AccountSource
import com.zukatune.app.model.AccountSourceHierarchy
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistPage
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.AudioQuality
import com.zukatune.app.model.DeviceAudioFolder
import com.zukatune.app.model.HomeFeedData
import com.zukatune.app.model.HomeFeedTab
import com.zukatune.app.model.LyricsDisplayPrefs
import com.zukatune.app.model.LyricsEnhancement
import com.zukatune.app.model.LyricsResult
import com.zukatune.app.model.QueueMode
import com.zukatune.app.model.RecapPeriod
import com.zukatune.app.model.RecapRankItem
import com.zukatune.app.model.RecapSnapshot
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.SearchFilter
import com.zukatune.app.model.SearchQuerySuggestion
import com.zukatune.app.model.SearchSuggestionEntity
import com.zukatune.app.model.SearchSuggestionsResult
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyAlbum
import com.zukatune.app.model.SpotifyArtistItem
import com.zukatune.app.model.SpotifyHomeFeed
import com.zukatune.app.model.SpotifyPlaylist
import com.zukatune.app.model.SpotifyTimeRange
import com.zukatune.app.model.SpotifyTrack
import com.zukatune.app.model.UnifiedSearchResult
import com.zukatune.app.playback.PlaybackUiState
import com.zukatune.app.ui.theme.PlayerStyleConfig
import com.zukatune.app.ui.theme.ThemeConfig
import com.zukatune.app.ui.theme.ThemePreset
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data class Loading(val videoId: String) : LyricsUiState
    data class Loaded(val result: LyricsResult) : LyricsUiState
    data class NotFound(val videoId: String, val message: String) : LyricsUiState
}

data class HomeUiState(
    val searchQuery: String = "",
    val showSearchSuggestions: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val searchSuggestions: SearchSuggestionsResult = SearchSuggestionsResult(),
    val isSearching: Boolean = false,
    val searchResults: List<Song> = emptyList(),
    val unifiedSearch: UnifiedSearchResult = UnifiedSearchResult(),
    val selectedSearchFilter: SearchFilter = SearchFilter.ALL,
    val searchError: String? = null,
    val isLoadingHome: Boolean = false,
    val isLoadingMoreHome: Boolean = false,
    val quickPicks: List<Song> = emptyList(),
    val homeFeed: HomeFeedData = HomeFeedData(),
    val selectedHomeTab: HomeFeedTab = HomeFeedTab.OVERVIEW,
    val homeError: String? = null
)

data class AccountUiState(
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val ytLikedSongs: List<Song> = emptyList(),
    val ytLikedAlbums: List<ArtistAlbum> = emptyList(),
    val ytPlaylists: List<RemotePlaylist> = emptyList(),
    val ytHistorySongs: List<Song> = emptyList(),
    val ytHistorySyncedAtMs: Long = 0L,
    val activeRemotePlaylist: RemotePlaylist? = null,
    val activeRemotePlaylistSongs: List<Song> = emptyList(),
    val originalRemotePlaylistSongs: List<Song> = emptyList(),
    val isLoadingRemotePlaylist: Boolean = false
) {
    val isRemotePlaylistReordered: Boolean
        get() = originalRemotePlaylistSongs.isNotEmpty() &&
            activeRemotePlaylistSongs.map { it.videoId } != originalRemotePlaylistSongs.map { it.videoId }
}

data class ArtistSearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<ArtistSummary> = emptyList(),
    val error: String? = null
)

sealed interface ArtistPageUiState {
    data object Loading : ArtistPageUiState
    data class Loaded(val page: ArtistPage) : ArtistPageUiState
    data class Error(val message: String) : ArtistPageUiState
}

data class ArtistAlbumUiState(
    val album: ArtistAlbum? = null,
    val songs: List<Song> = emptyList(),
    val originalSongs: List<Song> = emptyList(),
    val isLoading: Boolean = false
) {
    val isReordered: Boolean
        get() = originalSongs.isNotEmpty() &&
            songs.map { it.videoId } != originalSongs.map { it.videoId }
}

data class SpotifyUiState(
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val homeFeed: SpotifyHomeFeed = SpotifyHomeFeed(),
    val newReleases: List<SpotifyAlbum> = emptyList(),
    val followedArtists: List<SpotifyArtistItem> = emptyList(),
    val likedTracks: List<SpotifyTrack> = emptyList(),
    val savedAlbums: List<SpotifyAlbum> = emptyList(),
    val playlists: List<SpotifyPlaylist> = emptyList(),
    val recentlyPlayed: List<SpotifyTrack> = emptyList(),
    val topTracks: List<SpotifyTrack> = emptyList(),
    val topArtists: List<SpotifyArtistItem> = emptyList(),
    val isLoadingHome: Boolean = false,
    val homeError: String? = null,
    val activeSpotifyPlaylist: SpotifyPlaylist? = null,
    val activeSpotifyPlaylistTracks: List<SpotifyTrack> = emptyList(),
    val isLoadingSpotifyPlaylist: Boolean = false,
    val activeSpotifyAlbum: SpotifyAlbum? = null,
    val activeSpotifyAlbumTracks: List<SpotifyTrack> = emptyList(),
    val isLoadingSpotifyAlbum: Boolean = false,
    val resolvingTrackId: String? = null
)

enum class PlaylistSyncTarget(val label: String) {
    YOUTUBE_MUSIC("YouTube Music"),
    SPOTIFY("Spotify")
}

data class PlaylistSyncUiState(
    val isSyncing: Boolean = false,
    val target: PlaylistSyncTarget? = null,
    val progressText: String = "",
    val resultMessage: String? = null,
    val isError: Boolean = false
)

data class DeviceAudioUiState(
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val folders: List<DeviceAudioFolder> = emptyList(),
    val activeFolderId: String? = null,
    val activeFolderSongs: List<Song> = emptyList(),
    val originalFolderSongs: List<Song> = emptyList()
) {
    val activeFolder: DeviceAudioFolder?
        get() = folders.firstOrNull { it.id == activeFolderId }

    val totalSongs: Int
        get() = folders.sumOf { it.songs.size }

    val isReordered: Boolean
        get() = originalFolderSongs.isNotEmpty() &&
            activeFolderSongs.map { it.videoId } != originalFolderSongs.map { it.videoId }
}

data class RecapUiState(
    val selectedPeriod: RecapPeriod = RecapPeriod.THIS_YEAR,
    val isLoading: Boolean = false,
    val snapshot: RecapSnapshot? = null,
    val error: String? = null
)

@OptIn(FlowPreview::class)
class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    val playbackState: StateFlow<PlaybackUiState> = container.playerController.state
    val lastRemovedQueueItem: StateFlow<QueueRemoval?> = container.playerController.lastRemovedQueueItem
    val removableQueueVideoIds: StateFlow<Set<String>> = playbackState
        .map { state ->
            state.queue.mapIndexedNotNull { idx, s ->
                if (idx != state.currentIndex && s.videoId.isNotBlank()) s.videoId else null
            }.toHashSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val audioQuality: StateFlow<AudioQuality> = container.audioQuality
    val notificationLyricsEnabled: StateFlow<Boolean> = container.notificationLyricsEnabled
    val ytHistorySyncEnabled: StateFlow<Boolean> = container.ytHistorySyncEnabled
    val artistIncludeMv: StateFlow<Boolean> = container.artistIncludeMv
    val artistIncludeLive: StateFlow<Boolean> = container.artistIncludeLive
    val preferOfficialAudio: StateFlow<Boolean> = container.preferOfficialAudio
    val avoidMusicVideos: StateFlow<Boolean> = container.avoidMusicVideos
    val autoplayEnabled: StateFlow<Boolean> = container.autoplayEnabled
    val playerStyleConfig: StateFlow<PlayerStyleConfig> = container.playerStyleConfig
    val themeConfig: StateFlow<ThemeConfig> = container.themeConfig
    val authSessionExpired: StateFlow<Boolean> = container.authSessionExpired
    val authSession: StateFlow<AuthSession?> = container.accountStore.session
    val spotifySession: StateFlow<SpotifyAuthSession?> = container.spotifyAccountStore.session
    val spotifyLoggedIn: StateFlow<Boolean> = spotifySession
        .map { it?.isLoggedIn == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), container.spotifyAccountStore.isLoggedIn)

    private val _homeSourcePref = MutableStateFlow<AccountSource?>(null)
    private val _playlistSourcePref = MutableStateFlow<AccountSource?>(null)
    private val _meAccountSourcePref = MutableStateFlow<AccountSource?>(null)

    val homeSource: StateFlow<AccountSource> = combine(
        _homeSourcePref,
        authSession,
        spotifyLoggedIn
    ) { pref, session, spLoggedIn ->
        AccountSourceHierarchy.coerceSelection(
            current = pref,
            ytLoggedIn = session?.isLoggedIn == true,
            spotifyLoggedIn = spLoggedIn,
            includeLocal = false,
            allowGuestYtMusic = true
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AccountSourceHierarchy.coerceSelection(
            current = null,
            ytLoggedIn = container.accountStore.isLoggedIn,
            spotifyLoggedIn = container.spotifyAccountStore.isLoggedIn,
            includeLocal = false,
            allowGuestYtMusic = true
        )
    )

    val playlistSource: StateFlow<AccountSource> = combine(
        _playlistSourcePref,
        authSession,
        spotifyLoggedIn
    ) { pref, session, spLoggedIn ->
        AccountSourceHierarchy.coerceSelection(
            current = pref,
            ytLoggedIn = session?.isLoggedIn == true,
            spotifyLoggedIn = spLoggedIn,
            includeLocal = false,
            allowGuestYtMusic = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AccountSourceHierarchy.coerceSelection(
            current = null,
            ytLoggedIn = container.accountStore.isLoggedIn,
            spotifyLoggedIn = container.spotifyAccountStore.isLoggedIn,
            includeLocal = false,
            allowGuestYtMusic = false
        )
    )

    val meAccountSource: StateFlow<AccountSource> = combine(
        _meAccountSourcePref,
        authSession,
        spotifyLoggedIn
    ) { pref, session, spLoggedIn ->
        AccountSourceHierarchy.coerceSelection(
            current = pref,
            ytLoggedIn = session?.isLoggedIn == true,
            spotifyLoggedIn = spLoggedIn,
            includeLocal = true
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AccountSourceHierarchy.coerceSelection(
            current = null,
            ytLoggedIn = container.accountStore.isLoggedIn,
            spotifyLoggedIn = container.spotifyAccountStore.isLoggedIn,
            includeLocal = true
        )
    )

    fun setHomeSource(source: AccountSource) {
        _homeSourcePref.value = source
        if (source == AccountSource.SPOTIFY) {
            loadSpotifyHome(forceRefresh = false)
        }
    }

    fun setPlaylistSource(source: AccountSource) {
        _playlistSourcePref.value = source
    }

    fun setMeAccountSource(source: AccountSource) {
        _meAccountSourcePref.value = source
        if (source == AccountSource.LOCAL) {
            refreshDeviceAudioFolders()
        }
    }
    val lyricsOffsets: StateFlow<Map<String, Long>> = container.lyricsOffsets
    val lyricsDisplayPrefs: StateFlow<LyricsDisplayPrefs> = container.lyricsEnhancer.prefs

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _accountState = MutableStateFlow(AccountUiState())
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()

    private val _spotifyState = MutableStateFlow(SpotifyUiState())
    val spotifyState: StateFlow<SpotifyUiState> = _spotifyState.asStateFlow()

    private val _playlistSyncState = MutableStateFlow(PlaylistSyncUiState())
    val playlistSyncState: StateFlow<PlaylistSyncUiState> = _playlistSyncState.asStateFlow()

    private val _deviceAudioState = MutableStateFlow(
        DeviceAudioUiState(hasPermission = DeviceAudioScanner.hasAudioPermission(container.appContext))
    )
    val deviceAudioState: StateFlow<DeviceAudioUiState> = _deviceAudioState.asStateFlow()

    private var spotifyHomeLoaded: Boolean = false
    private var spotifyLibrarySyncJob: Job? = null
    private var spotifyHomeLoadJob: Job? = null

    private val _recapState = MutableStateFlow(RecapUiState())
    val recapState: StateFlow<RecapUiState> = _recapState.asStateFlow()

    private var spotifyResolveJob: Job? = null
    private val pendingSpotifyTracks = ArrayDeque<SpotifyTrack>()
    private var pendingSpotifySessionId: Long = -1L
    private var spotifyBatchJob: Job? = null

    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _lyricsEnhancement = MutableStateFlow<LyricsEnhancement?>(null)
    val lyricsEnhancement: StateFlow<LyricsEnhancement?> = _lyricsEnhancement.asStateFlow()

    private val _artistSearchState = MutableStateFlow(ArtistSearchUiState())
    val artistSearchState: StateFlow<ArtistSearchUiState> = _artistSearchState.asStateFlow()

    private val _artistPages = MutableStateFlow<Map<String, ArtistPageUiState>>(emptyMap())
    val artistPages: StateFlow<Map<String, ArtistPageUiState>> = _artistPages.asStateFlow()

    private val _activeArtistAlbumState = MutableStateFlow(ArtistAlbumUiState())
    val activeArtistAlbumState: StateFlow<ArtistAlbumUiState> = _activeArtistAlbumState.asStateFlow()

    private val suggestionQueryFlow = MutableStateFlow("")
    private val artistSearchQueryFlow = MutableStateFlow("")
    private var searchJob: Job? = null
    private var searchEnrichJob: Job? = null
    private var suggestionJob: Job? = null
    private val suggestionCache = object : LinkedHashMap<String, SearchSuggestionsResult>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, SearchSuggestionsResult>?
        ): Boolean = size > 60
    }
    private val searchResultCache = object : LinkedHashMap<String, UnifiedSearchResult>(36, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, UnifiedSearchResult>?
        ): Boolean = size > 30
    }
    private var inFlightSearchQuery: String? = null
    private var lastCompletedSearchQuery: String = ""
    private var artistSearchJob: Job? = null
    private var albumLoadJob: Job? = null
    private var lyricsJob: Job? = null
    private var lyricsEnhanceJob: Job? = null
    private val artistJobs = HashMap<String, Job>()

    val historySongs: StateFlow<List<Song>> = combine(
        container.database.songDao().observeHistory(30),
        _accountState,
        authSession
    ) { localEntities, accountUi, session ->
        if (session?.isLoggedIn != true || accountUi.ytHistorySongs.isEmpty()) {
            localEntities.map(SongEntity::toSong)
        } else {
            val syncedAt = accountUi.ytHistorySyncedAtMs
            val recentLocalAfterSync = localEntities
                .filter { it.lastPlayedAt > syncedAt }
                .map(SongEntity::toSong)
            val olderLocal = localEntities
                .filter { it.lastPlayedAt <= syncedAt }
                .map(SongEntity::toSong)

            val seen = HashSet<String>()
            buildList {
                for (s in recentLocalAfterSync) if (seen.add(s.videoId)) add(s)
                for (s in accountUi.ytHistorySongs) if (seen.add(s.videoId)) add(s)
                for (s in olderLocal) if (seen.add(s.videoId)) add(s)
            }.take(30)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedSongs: StateFlow<List<Song>> = container.database.songDao()
        .observeLikedSongs()
        .map { list -> list.map(SongEntity::toSong) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedVideoIds: StateFlow<Set<String>> = likedSongs
        .map { list -> list.mapTo(HashSet()) { it.videoId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val frequentArtists: StateFlow<List<LocalArtistRow>> = container.database.songDao()
        .observeFrequentArtists(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedArtists: StateFlow<List<LocalArtistRow>> = container.database.songDao()
        .observeLikedArtists(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithSongs>> = combine(
        container.database.playlistDao().observePlaylistsWithSongs(),
        container.database.playlistDao().observeAllCrossRefs()
    ) { list, refs ->
        val posByPlaylist = refs.groupBy { it.playlistId }
        list.map { pl ->
            val orderMap = posByPlaylist[pl.playlist.id]
                .orEmpty()
                .associate { it.videoId to (it.position to it.addedAt) }
            if (orderMap.isEmpty()) {
                pl
            } else {
                val sorted = pl.songs.sortedWith(
                    compareBy<SongEntity>(
                        { orderMap[it.videoId]?.first ?: Int.MAX_VALUE },
                        { orderMap[it.videoId]?.second ?: Long.MAX_VALUE }
                    )
                )
                pl.copy(songs = sorted)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteLocalPlaylists: StateFlow<List<PlaylistWithSongs>> = playlists
        .map { list -> list.filter { it.playlist.isFavorite } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteAlbums: StateFlow<List<ArtistAlbum>> = container.database.favoriteCollectionDao()
        .observeFavoriteAlbums()
        .map { rows -> rows.map(FavoriteAlbumEntity::toArtistAlbum) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteAlbumIds: StateFlow<Set<String>> = favoriteAlbums
        .map { rows -> rows.mapTo(HashSet()) { it.browseId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteRemotePlaylists: StateFlow<List<RemotePlaylist>> = container.database.favoriteCollectionDao()
        .observeFavoriteRemotePlaylists()
        .map { rows -> rows.map(FavoriteRemotePlaylistEntity::toRemotePlaylist) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteRemotePlaylistIds: StateFlow<Set<String>> = favoriteRemotePlaylists
        .map { rows -> rows.mapTo(HashSet()) { it.browseId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val audioCacheLimitMb: StateFlow<Int> = container.audioCacheLimitMb
    val adaptiveCacheEnabled: StateFlow<Boolean> = container.adaptiveCacheEnabled
    val effectiveAudioCacheLimitMb: StateFlow<Int> = container.effectiveAudioCacheLimitMb
    val availableStorageBytes: StateFlow<Long> = container.availableStorageBytes
    val audioCacheUsageBytes: StateFlow<Long> = container.audioCacheUsageBytes
    val cacheLimitOptionsMb: List<Int> = AppContainer.CACHE_LIMIT_OPTIONS_MB

    private val _cachedSongs = MutableStateFlow<List<Song>>(emptyList())
    val cachedSongs: StateFlow<List<Song>> = _cachedSongs.asStateFlow()

    private val _cacheMessage = MutableStateFlow<String?>(null)
    val cacheMessage: StateFlow<String?> = _cacheMessage.asStateFlow()

    val downloadProgress: StateFlow<com.zukatune.app.data.stream.DownloadProgress?> =
        container.songDownloader.progress

    val cachedVideoIds: StateFlow<Set<String>> = _cachedSongs
        .map { list -> list.mapTo(HashSet()) { it.videoId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val downloadingVideoIds: StateFlow<Set<String>> = downloadProgress
        .map { it?.activeVideoIds.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun downloadSongs(songs: List<Song>) {
        if (container.isCachingDisabled()) {
            _cacheMessage.value = "Cache sedang nonaktif (0 MB). Naikkan batas cache di Pengaturan untuk mengunduh lagu."
            return
        }
        val downloadable = songs.filter { !it.isLocalFile && it.videoId.isNotBlank() }
        if (downloadable.isEmpty()) return
        container.songDownloader.enqueue(downloadable)
    }

    fun downloadSong(song: Song) {
        if (container.isCachingDisabled()) {
            _cacheMessage.value = "Cache sedang nonaktif (0 MB). Naikkan batas cache di Pengaturan untuk mengunduh lagu."
            return
        }
        if (song.isLocalFile || song.videoId.isBlank()) return
        container.songDownloader.enqueue(listOf(song))
    }

    fun removeDownloadedSong(videoId: String) {
        if (videoId.isBlank()) return
        viewModelScope.launch {
            container.unmarkManuallyDownloaded(videoId)
            container.removeSongFromCache(videoId)
            container.refreshAudioCacheUsage()
            _cachedSongs.value = container.loadCachedSongs()
        }
    }

    fun getFullPlayCount(videoId: String): Int = container.getFullPlayCount(videoId)

    fun cancelDownloads() {
        container.songDownloader.cancelAll()
        refreshCacheInfo()
    }

    fun dismissDownloadStatus() {
        container.songDownloader.dismissStatus()
        refreshCacheInfo()
    }

    fun refreshCacheInfo() {
        viewModelScope.launch {
            container.refreshAudioCacheUsage()
            _cachedSongs.value = container.loadCachedSongs()
        }
    }

    fun setAudioCacheLimitMb(limitMb: Int) {
        viewModelScope.launch {
            container.setAudioCacheLimitMb(limitMb)
            _cachedSongs.value = container.loadCachedSongs()
            if (container.isCachingDisabled()) {
                _cacheMessage.value = "Cache dinonaktifkan (0 MB)"
            } else {
                _cacheMessage.value = null
            }
        }
    }

    fun setAdaptiveCacheEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.setAdaptiveCacheEnabled(enabled)
            _cachedSongs.value = container.loadCachedSongs()
            _cacheMessage.value = null
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            container.clearAudioCache()
            _cachedSongs.value = emptyList()
            _cacheMessage.value = "Cache lagu dihapus"
        }
    }

    fun clearLyricsCache() {
        viewModelScope.launch {
            container.clearLyricsCache()
            _cacheMessage.value = "Cache lirik & terjemahan dihapus"
        }
    }

    fun consumeCacheMessage() {
        _cacheMessage.value = null
    }

    init {
        loadHomeQuickPicks()
        refreshCacheInfo()
        refreshDeviceAudioFolders()
        viewModelScope.launch {
            container.evictIneligibleCachedAudio(excludeVideoId = playbackState.value.currentSong?.videoId)
            _cachedSongs.value = container.loadCachedSongs()
        }
        observeDebouncedSuggestions()
        observeDebouncedArtistSearch()
        observeDownloadCompletions()
        observeSpotifyQueueFeeder()
        if (container.accountStore.isLoggedIn) {
            syncYouTubeLibrary(silent = true)
        }
        if (container.spotifyAccountStore.isLoggedIn) {
            syncSpotifyLibrary(silent = true, refreshHomeAfter = true)
        }
    }

    private fun observeDownloadCompletions() {
        viewModelScope.launch {
            downloadProgress
                .map { dp -> dp?.let { it.done to it.finished } }
                .distinctUntilChanged()
                .collectLatest { state ->
                    if (state != null) {
                        refreshCacheInfo()
                    }
                }
        }
    }

    private fun observeDebouncedSuggestions() {
        viewModelScope.launch {
            suggestionQueryFlow
                .map { it.trim() }
                .debounce(130L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    if (query.isNotEmpty() && _homeState.value.showSearchSuggestions) {
                        fetchSearchSuggestions(query)
                    }
                }
        }
    }

    private fun observeDebouncedArtistSearch() {
        viewModelScope.launch {
            artistSearchQueryFlow
                .map { it.trim() }
                .debounce(300L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    executeArtistSearch(query)
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            searchEnrichJob?.cancel()
            suggestionJob?.cancel()
            inFlightSearchQuery = null
            lastCompletedSearchQuery = ""
            suggestionQueryFlow.value = ""
            _homeState.update {
                it.copy(
                    searchQuery = query,
                    showSearchSuggestions = false,
                    isLoadingSuggestions = false,
                    searchSuggestions = SearchSuggestionsResult(),
                    isSearching = false,
                    searchResults = emptyList(),
                    unifiedSearch = UnifiedSearchResult(),
                    selectedSearchFilter = SearchFilter.ALL,
                    searchError = null
                )
            }
            return
        }

        // User is actively typing/editing: cancel any stale full search and show live suggestions
        searchJob?.cancel()
        searchEnrichJob?.cancel()
        inFlightSearchQuery = null

        val cached = suggestionCache[trimmed.lowercase()]
        if (cached != null) {
            suggestionJob?.cancel()
            suggestionQueryFlow.value = trimmed
            _homeState.update {
                it.copy(
                    searchQuery = query,
                    showSearchSuggestions = true,
                    isLoadingSuggestions = false,
                    searchSuggestions = mergeSuggestionsWithLocalHistory(cached, trimmed),
                    isSearching = false,
                    searchError = null
                )
            }
            return
        }

        val seedSuggestions = buildImmediatePlaceholderSuggestions(trimmed, _homeState.value.searchSuggestions)
        _homeState.update {
            it.copy(
                searchQuery = query,
                showSearchSuggestions = true,
                isLoadingSuggestions = true,
                searchSuggestions = seedSuggestions,
                isSearching = false,
                searchError = null
            )
        }
        suggestionQueryFlow.value = trimmed
    }

    fun onSearchFieldFocused() {
        val trimmed = _homeState.value.searchQuery.trim()
        if (trimmed.isEmpty()) return
        if (_homeState.value.showSearchSuggestions) return

        val cached = suggestionCache[trimmed.lowercase()]
        if (cached != null) {
            _homeState.update {
                it.copy(
                    showSearchSuggestions = true,
                    isLoadingSuggestions = false,
                    searchSuggestions = mergeSuggestionsWithLocalHistory(cached, trimmed)
                )
            }
        } else {
            val seed = buildImmediatePlaceholderSuggestions(trimmed, _homeState.value.searchSuggestions)
            _homeState.update {
                it.copy(
                    showSearchSuggestions = true,
                    isLoadingSuggestions = true,
                    searchSuggestions = seed
                )
            }
            fetchSearchSuggestions(trimmed)
        }
    }

    fun dismissSearchSuggestions() {
        suggestionJob?.cancel()
        _homeState.update {
            it.copy(
                showSearchSuggestions = false,
                isLoadingSuggestions = false
            )
        }
    }

    fun fillSearchSuggestion(suggestionText: String) {
        val clean = suggestionText.trim()
        if (clean.isEmpty()) return
        searchJob?.cancel()
        inFlightSearchQuery = null
        suggestionQueryFlow.value = clean

        val cached = suggestionCache[clean.lowercase()]
        if (cached != null) {
            suggestionJob?.cancel()
            _homeState.update {
                it.copy(
                    searchQuery = clean,
                    showSearchSuggestions = true,
                    isLoadingSuggestions = false,
                    searchSuggestions = mergeSuggestionsWithLocalHistory(cached, clean),
                    isSearching = false,
                    searchError = null
                )
            }
        } else {
            val seed = buildImmediatePlaceholderSuggestions(clean, _homeState.value.searchSuggestions)
            _homeState.update {
                it.copy(
                    searchQuery = clean,
                    showSearchSuggestions = true,
                    isLoadingSuggestions = true,
                    searchSuggestions = seed,
                    isSearching = false,
                    searchError = null
                )
            }
            fetchSearchSuggestions(clean)
        }
    }

    fun submitSearchQuery(rawQuery: String = _homeState.value.searchQuery) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            onSearchQueryChanged("")
            return
        }
        suggestionJob?.cancel()
        container.recordRecentSearch(trimmed)
        _homeState.update {
            it.copy(
                searchQuery = trimmed,
                showSearchSuggestions = false,
                isLoadingSuggestions = false,
                searchError = null
            )
        }
        executeSearch(trimmed, force = true)
    }

    fun recordSearchInteraction(label: String) {
        container.recordRecentSearch(label)
    }

    fun removeRecentSearch(query: String) {
        container.removeRecentSearch(query)
        val activeQuery = _homeState.value.searchQuery.trim()
        if (activeQuery.isNotEmpty() && _homeState.value.showSearchSuggestions) {
            val cached = suggestionCache[activeQuery.lowercase()]
            val refreshed = if (cached != null) {
                mergeSuggestionsWithLocalHistory(cached, activeQuery)
            } else {
                buildLocalInstantSuggestions(activeQuery)
            }
            _homeState.update { it.copy(searchSuggestions = refreshed) }
        }
    }

    private fun fetchSearchSuggestions(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        val cached = suggestionCache[query.lowercase()]
        if (cached != null) {
            if (_homeState.value.searchQuery.trim() == query && _homeState.value.showSearchSuggestions) {
                _homeState.update {
                    it.copy(
                        isLoadingSuggestions = false,
                        searchSuggestions = mergeSuggestionsWithLocalHistory(cached, query)
                    )
                }
            }
            return
        }

        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            _homeState.update { it.copy(isLoadingSuggestions = true) }
            val remote = runCatching { container.innerTube.getSearchSuggestions(query) }.getOrNull()
            if (_homeState.value.searchQuery.trim() != query || !_homeState.value.showSearchSuggestions) {
                return@launch
            }
            val cleanedRemote = remote?.let(::filterSuggestedEntities)
            if (cleanedRemote != null && !cleanedRemote.isEmpty) {
                suggestionCache[query.lowercase()] = cleanedRemote
                _homeState.update {
                    it.copy(
                        isLoadingSuggestions = false,
                        searchSuggestions = mergeSuggestionsWithLocalHistory(cleanedRemote, query)
                    )
                }
            } else {
                val localFallback = buildLocalInstantSuggestions(query)
                _homeState.update {
                    it.copy(
                        isLoadingSuggestions = false,
                        searchSuggestions = localFallback
                    )
                }
            }
        }
    }

    private fun filterSuggestedEntities(raw: SearchSuggestionsResult): SearchSuggestionsResult {
        if (!container.avoidMusicVideos.value || raw.entities.isEmpty()) return raw
        val tracks = raw.entities.filterIsInstance<SearchSuggestionEntity.Track>()
        if (tracks.isEmpty()) return raw
        val hasOfficialTrack = tracks.any { !VideoContentClassifier.isMusicVideoOrYoutubeVideo(it.song) }
        if (!hasOfficialTrack) return raw
        val filtered = raw.entities.filterNot { entity ->
            entity is SearchSuggestionEntity.Track && VideoContentClassifier.isMusicVideoOrYoutubeVideo(entity.song)
        }
        return raw.copy(entities = filtered)
    }

    private fun mergeSuggestionsWithLocalHistory(
        remote: SearchSuggestionsResult,
        typedInput: String
    ): SearchSuggestionsResult {
        val needle = typedInput.trim().lowercase()
        val matchingLocal = container.recentSearches.value
            .filter { entry ->
                val lower = entry.query.lowercase()
                lower.startsWith(needle) || lower.contains(needle)
            }
            .sortedWith(
                compareByDescending<com.zukatune.app.RecentSearchEntry> {
                    it.query.lowercase().startsWith(needle)
                }.thenByDescending { it.count }
                    .thenByDescending { it.lastUsedAtMs }
            )
        val localKeys = matchingLocal.mapTo(HashSet()) { it.query.lowercase() }

        // Preserve YT Music's live popularity / most-searched order at the top
        val mergedQueries = mutableListOf<SearchQuerySuggestion>()
        val seenKeys = HashSet<String>()
        for (item in remote.queries) {
            val key = item.query.lowercase()
            if (seenKeys.add(key)) {
                val isLocal = key in localKeys
                mergedQueries.add(
                    item.copy(
                        isHistory = item.isHistory || isLocal,
                        isLocalHistory = isLocal
                    )
                )
            }
        }
        // Append up to 2 frequent local searches matching the prefix if not already present
        var extraLocalAdded = 0
        for (entry in matchingLocal) {
            if (extraLocalAdded >= 2 || mergedQueries.size >= 8) break
            val key = entry.query.lowercase()
            if (seenKeys.add(key)) {
                mergedQueries.add(
                    SearchQuerySuggestion(
                        query = entry.query,
                        isHistory = true,
                        isLocalHistory = true
                    )
                )
                extraLocalAdded++
            }
        }
        return remote.copy(query = typedInput.trim(), queries = mergedQueries)
    }

    private fun buildImmediatePlaceholderSuggestions(
        typedInput: String,
        previous: SearchSuggestionsResult
    ): SearchSuggestionsResult {
        val needle = typedInput.trim().lowercase()
        val local = buildLocalInstantSuggestions(typedInput)
        val prevQuery = previous.query.trim().lowercase()
        if (prevQuery.isEmpty() || !needle.startsWith(prevQuery)) {
            return local
        }
        // Keep matching suggestions from the previous prefix to prevent visual flicker while typing fast
        val carriedQueries = previous.queries.filter { it.query.lowercase().contains(needle) }
        val carriedEntities = previous.entities.filter { entity ->
            when (entity) {
                is SearchSuggestionEntity.Artist -> entity.artist.name.lowercase().contains(needle)
                is SearchSuggestionEntity.Track ->
                    entity.song.title.lowercase().contains(needle) || entity.song.artist.lowercase().contains(needle)
                is SearchSuggestionEntity.Album ->
                    entity.album.title.lowercase().contains(needle) || entity.album.artistName.lowercase().contains(needle)
            }
        }
        val seenQueries = HashSet<String>()
        val combinedQueries = buildList {
            for (q in carriedQueries) if (seenQueries.add(q.query.lowercase())) add(q)
            for (q in local.queries) if (seenQueries.add(q.query.lowercase())) add(q)
        }.take(8)
        val combinedEntities = carriedEntities.ifEmpty { local.entities }.take(5)
        return SearchSuggestionsResult(
            query = typedInput.trim(),
            queries = combinedQueries,
            entities = combinedEntities
        )
    }

    private fun buildLocalInstantSuggestions(typedInput: String): SearchSuggestionsResult {
        val needle = typedInput.trim().lowercase()
        if (needle.isEmpty()) return SearchSuggestionsResult()

        val localQueries = container.recentSearches.value
            .filter { entry ->
                val lower = entry.query.lowercase()
                lower.startsWith(needle) || lower.contains(needle)
            }
            .sortedWith(
                compareByDescending<com.zukatune.app.RecentSearchEntry> {
                    it.query.lowercase().startsWith(needle)
                }.thenByDescending { it.count }
                    .thenByDescending { it.lastUsedAtMs }
            )
            .take(5)
            .map { SearchQuerySuggestion(query = it.query, isHistory = true, isLocalHistory = true) }

        val candidateSongs = buildList {
            addAll(_homeState.value.quickPicks)
            addAll(historySongs.value)
            addAll(likedSongs.value)
        }
        val seenSongIds = HashSet<String>()
        val matchingSongs = candidateSongs
            .filter { s ->
                s.videoId.isNotBlank() &&
                    seenSongIds.add(s.videoId) &&
                    (s.title.lowercase().contains(needle) || s.artist.lowercase().contains(needle))
            }
            .sortedByDescending { s ->
                when {
                    s.title.lowercase().startsWith(needle) -> 3
                    s.artist.lowercase().startsWith(needle) -> 2
                    else -> 1
                }
            }
            .take(4)
            .map { SearchSuggestionEntity.Track(song = it) }

        return SearchSuggestionsResult(
            query = typedInput.trim(),
            queries = localQueries,
            entities = matchingSongs
        )
    }

    fun onSearchFilterSelected(filter: SearchFilter) {
        _homeState.update { it.copy(selectedSearchFilter = filter) }
    }

    fun triggerImmediateSearch() {
        submitSearchQuery(_homeState.value.searchQuery)
    }

    private fun executeSearch(rawQuery: String, force: Boolean = false) {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            searchJob?.cancel()
            searchEnrichJob?.cancel()
            inFlightSearchQuery = null
            lastCompletedSearchQuery = ""
            _homeState.update {
                it.copy(
                    isSearching = false,
                    searchResults = emptyList(),
                    unifiedSearch = UnifiedSearchResult(),
                    searchError = null
                )
            }
            return
        }
        if (inFlightSearchQuery == query && searchJob?.isActive == true) {
            return
        }
        if (!force &&
            lastCompletedSearchQuery == query &&
            _homeState.value.searchError == null &&
            !_homeState.value.unifiedSearch.isEmpty
        ) {
            _homeState.update { it.copy(isSearching = false) }
            return
        }

        val avoidMv = container.avoidMusicVideos.value
        val cacheKey = "${query.lowercase()}|$avoidMv"
        val cachedResult = searchResultCache[cacheKey]
        if (cachedResult != null && !cachedResult.isEmpty) {
            searchJob?.cancel()
            searchEnrichJob?.cancel()
            inFlightSearchQuery = null
            lastCompletedSearchQuery = query
            _homeState.update {
                it.copy(
                    isSearching = false,
                    searchResults = cachedResult.songs,
                    unifiedSearch = cachedResult,
                    searchError = null
                )
            }
            return
        }

        searchJob?.cancel()
        searchEnrichJob?.cancel()
        inFlightSearchQuery = query
        searchJob = viewModelScope.launch {
            _homeState.update { it.copy(isSearching = true, searchError = null) }
            val rawResult = runCatching { container.innerTube.searchUnifiedOrNull(query) }.getOrNull()
            if (_homeState.value.searchQuery.trim() != query) {
                return@launch
            }
            inFlightSearchQuery = null
            if (rawResult != null) {
                val finalResult = applySearchVideoFilter(rawResult, avoidMv)
                if (!finalResult.isEmpty) {
                    searchResultCache[cacheKey] = finalResult
                }
                lastCompletedSearchQuery = query
                _homeState.update {
                    it.copy(
                        isSearching = false,
                        searchResults = finalResult.songs,
                        unifiedSearch = finalResult,
                        searchError = if (finalResult.isEmpty) "Hasil tidak ditemukan untuk \"$query\"" else null
                    )
                }

                // Non-blocking Phase 2 enrichment: backfill artist discography/avatar seamlessly
                if (!finalResult.isEmpty) {
                    searchEnrichJob = viewModelScope.launch {
                        val enrichedRaw = runCatching {
                            container.innerTube.enrichUnifiedSearchWithArtistDiscography(query, rawResult)
                        }.getOrNull() ?: return@launch
                        if (_homeState.value.searchQuery.trim() != query || _homeState.value.showSearchSuggestions) {
                            return@launch
                        }
                        val enrichedFinal = applySearchVideoFilter(enrichedRaw, avoidMv)
                        if (enrichedFinal != finalResult && !enrichedFinal.isEmpty) {
                            searchResultCache[cacheKey] = enrichedFinal
                            _homeState.update {
                                it.copy(
                                    searchResults = enrichedFinal.songs,
                                    unifiedSearch = enrichedFinal
                                )
                            }
                        }
                    }
                }
            } else {
                _homeState.update {
                    it.copy(
                        isSearching = false,
                        searchError = "Gagal mencari. Periksa koneksi internet."
                    )
                }
            }
        }
    }

    private fun applySearchVideoFilter(
        raw: UnifiedSearchResult,
        avoidMv: Boolean
    ): UnifiedSearchResult {
        if (!avoidMv) return raw
        val officialOnly = raw.songs.filterNot {
            VideoContentClassifier.isMusicVideoOrYoutubeVideo(it)
        }
        // Keep non-ATV matches as fallback when a track genuinely only exists as a video on YT Music
        val finalSongs = officialOnly.ifEmpty { raw.songs }
        return if (finalSongs === raw.songs) raw else raw.copy(songs = finalSongs)
    }

    fun onArtistSearchQueryChanged(query: String) {
        _artistSearchState.update {
            it.copy(
                query = query,
                error = null,
                isSearching = query.isNotBlank()
            )
        }
        artistSearchQueryFlow.value = query
        if (query.isBlank()) {
            artistSearchJob?.cancel()
            _artistSearchState.update { it.copy(isSearching = false, results = emptyList(), error = null) }
        }
    }

    fun triggerImmediateArtistSearch() {
        executeArtistSearch(_artistSearchState.value.query)
    }

    private fun executeArtistSearch(rawQuery: String) {
        val query = rawQuery.trim()
        artistSearchJob?.cancel()
        if (query.isEmpty()) {
            _artistSearchState.update { it.copy(isSearching = false, results = emptyList(), error = null) }
            return
        }
        artistSearchJob = viewModelScope.launch {
            _artistSearchState.update { it.copy(isSearching = true, error = null) }
            val results = runCatching { container.innerTube.searchArtists(query) }.getOrNull()
            if (results != null) {
                _artistSearchState.update {
                    it.copy(
                        isSearching = false,
                        results = results,
                        error = if (results.isEmpty()) "Artis tidak ditemukan untuk \"$query\"" else null
                    )
                }
            } else {
                _artistSearchState.update {
                    it.copy(
                        isSearching = false,
                        error = "Gagal mencari artis. Periksa koneksi internet."
                    )
                }
            }
        }
    }

    fun artistKey(name: String, browseId: String?): String =
        "${browseId.orEmpty()}|${name.trim().lowercase()}"

    fun loadArtistPage(name: String, browseId: String?, forceRefresh: Boolean = false) {
        val key = artistKey(name, browseId)
        val existing = _artistPages.value[key]
        if (!forceRefresh && (existing is ArtistPageUiState.Loaded || existing is ArtistPageUiState.Loading)) {
            return
        }

        artistJobs[key]?.cancel()
        artistJobs[key] = viewModelScope.launch {
            _artistPages.update { it + (key to ArtistPageUiState.Loading) }
            val page = runCatching {
                container.innerTube.getArtistPage(browseId = browseId, artistName = name)
            }.getOrNull()

            if (page != null && (
                    page.topSongs.isNotEmpty() ||
                        page.musicVideos.isNotEmpty() ||
                        page.livePerformances.isNotEmpty() ||
                        page.albums.isNotEmpty() ||
                        page.singles.isNotEmpty() ||
                        page.relatedArtists.isNotEmpty()
                    )
            ) {
                _artistPages.update { it + (key to ArtistPageUiState.Loaded(page)) }
            } else {
                _artistPages.update {
                    it + (key to ArtistPageUiState.Error("Profil artis \"$name\" tidak dapat dimuat."))
                }
            }
        }
    }

    fun openArtistAlbum(album: ArtistAlbum) {
        albumLoadJob?.cancel()
        _activeArtistAlbumState.value = ArtistAlbumUiState(album = album, songs = emptyList(), originalSongs = emptyList(), isLoading = true)
        albumLoadJob = viewModelScope.launch {
            val result = runCatching { container.innerTube.getAlbumTracksAndPlaylistId(album.browseId) }
                .getOrNull()
            val rawSongs = result?.songs.orEmpty()
            val resolvedAlbum = if (album.playlistId.isNullOrBlank() && !result?.playlistId.isNullOrBlank()) {
                album.copy(playlistId = result?.playlistId)
            } else {
                album
            }
            val enrichedSongs = rawSongs.map { song ->
                val resolvedArtist = if (
                    (song.artist.isBlank() || song.artist.equals("Unknown Artist", ignoreCase = true)) &&
                    resolvedAlbum.artistName.isNotBlank()
                ) {
                    resolvedAlbum.artistName
                } else {
                    song.artist
                }
                song.copy(
                    artist = resolvedArtist,
                    album = song.album.ifBlank { resolvedAlbum.title },
                    thumbnailUrl = song.thumbnailUrl.ifBlank { resolvedAlbum.thumbnailUrl },
                    queueEntryId = UUID.randomUUID().toString()
                )
            }
            _activeArtistAlbumState.update {
                it.copy(
                    album = resolvedAlbum,
                    songs = enrichedSongs,
                    originalSongs = enrichedSongs,
                    isLoading = false
                )
            }
        }
    }

    fun reorderActiveAlbumSongs(fromIndex: Int, toIndex: Int) {
        _activeArtistAlbumState.update { state ->
            val current = state.songs
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = current.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            state.copy(songs = mutable)
        }
    }

    fun resetActiveAlbumOrder() {
        _activeArtistAlbumState.update { state ->
            if (state.originalSongs.isEmpty()) state else state.copy(songs = state.originalSongs)
        }
    }

    fun closeArtistAlbum() {
        albumLoadJob?.cancel()
        _activeArtistAlbumState.value = ArtistAlbumUiState()
    }

    fun selectHomeTab(tab: HomeFeedTab) {
        _homeState.update { it.copy(selectedHomeTab = tab) }
    }

    fun loadHomeQuickPicks() {
        viewModelScope.launch {
            _homeState.update { it.copy(isLoadingHome = true, homeError = null) }
            val (feed, ytHistory) = coroutineScope {
                val feedDeferred = async { runCatching { container.innerTube.getHomeFeed() }.getOrNull() }
                val historyDeferred = if (container.accountStore.isLoggedIn) {
                    async { runCatching { container.innerTube.getListeningHistory() }.getOrNull() }
                } else {
                    null
                }
                feedDeferred.await() to historyDeferred?.await()
            }
            if (!ytHistory.isNullOrEmpty()) {
                val syncedAt = System.currentTimeMillis()
                _accountState.update {
                    it.copy(
                        ytHistorySongs = ytHistory,
                        ytHistorySyncedAtMs = syncedAt
                    )
                }
                container.clearAuthSessionExpired()
            }
            if (feed != null && (
                feed.shelves.isNotEmpty() ||
                    feed.quickPicks.isNotEmpty() ||
                    feed.todayRecommendations.isNotEmpty() ||
                    feed.artists.isNotEmpty() ||
                    feed.albums.isNotEmpty() ||
                    feed.eps.isNotEmpty() ||
                    feed.communityPlaylists.isNotEmpty()
                )
            ) {
                val resolvedPicks = feed.quickPicks.ifEmpty { feed.todayRecommendations }
                _homeState.update {
                    it.copy(
                        isLoadingHome = false,
                        isLoadingMoreHome = false,
                        homeFeed = feed,
                        quickPicks = resolvedPicks.ifEmpty { it.quickPicks },
                        homeError = null
                    )
                }
            } else {
                _homeState.update {
                    it.copy(
                        isLoadingHome = false,
                        isLoadingMoreHome = false,
                        homeError = if (_homeState.value.quickPicks.isEmpty()) "Tidak dapat memuat Quick Picks" else null
                    )
                }
            }
        }
    }

    fun loadMoreHomeFeed() {
        val currentState = _homeState.value
        if (currentState.isLoadingMoreHome || currentState.isLoadingHome) return
        val token = currentState.homeFeed.continuationToken?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _homeState.update { it.copy(isLoadingMoreHome = true) }
            val nextPage = runCatching { container.innerTube.getHomeFeedContinuation(token) }.getOrNull()
            if (nextPage != null) {
                _homeState.update { state ->
                    val merged = container.innerTube.mergeHomeFeeds(
                        primary = state.homeFeed,
                        fallback = nextPage,
                        preferSecondaryToken = true
                    ).let { combined ->
                        // Ensure consumed token isn't re-fetched if response omitted next token
                        if (combined.continuationToken == token) combined.copy(continuationToken = null) else combined
                    }
                    state.copy(
                        isLoadingMoreHome = false,
                        homeFeed = merged
                    )
                }
            } else {
                _homeState.update { it.copy(isLoadingMoreHome = false) }
            }
        }
    }

    // Account & YouTube Music Library Sync
    fun completeAccountLogin(cookie: String, dataSyncId: String?, visitorData: String?) {
        val saved = container.accountStore.saveLogin(
            cookie = cookie,
            dataSyncId = dataSyncId,
            visitorData = visitorData
        )
        if (!saved) {
            _accountState.update {
                it.copy(statusMessage = "Gagal menghubungkan akun Google. Silakan masuk kembali.")
            }
            return
        }
        container.clearAuthSessionExpired()
        _accountState.update { it.copy(statusMessage = "Login berhasil, menyinkronkan akun...") }
        syncYouTubeLibrary(silent = false)
        loadHomeQuickPicks()
    }

    fun loginWithManualCookie(rawCookie: String) {
        completeAccountLogin(rawCookie, dataSyncId = null, visitorData = null)
    }

    fun logoutAccount() {
        container.accountStore.logout()
        container.clearAuthSessionExpired()
        _accountState.value = AccountUiState(statusMessage = "Berhasil logout dari YouTube Music.")
        loadHomeQuickPicks()
    }

    fun syncYouTubeLibrary(silent: Boolean = false) {
        if (!container.accountStore.isLoggedIn) return
        viewModelScope.launch {
            _accountState.update {
                it.copy(
                    isSyncing = true,
                    statusMessage = if (silent) it.statusMessage else "Menyinkronkan akun & library..."
                )
            }
            val accountDeferred = async { runCatching { container.innerTube.getAccountInfo() }.getOrNull() }
            val likedDeferred = async { runCatching { container.innerTube.getLikedSongs() }.getOrDefault(emptyList()) }
            val likedAlbumsDeferred = async { runCatching { container.innerTube.getLikedAlbums() }.getOrDefault(emptyList()) }
            val playlistsDeferred = async { runCatching { container.innerTube.getLibraryPlaylists() }.getOrDefault(emptyList()) }
            val historyDeferred = async { runCatching { container.innerTube.getListeningHistory() }.getOrDefault(emptyList()) }

            val accountInfo = accountDeferred.await()
            val ytLiked = likedDeferred.await()
            val ytLikedAlbums = likedAlbumsDeferred.await()
            val ytPlaylists = playlistsDeferred.await()
            val ytHistory = historyDeferred.await()

            if (accountInfo != null) {
                container.accountStore.updateAccountInfo(accountInfo)
            }
            if (
                accountInfo != null ||
                ytLiked.isNotEmpty() ||
                ytLikedAlbums.isNotEmpty() ||
                ytPlaylists.isNotEmpty() ||
                ytHistory.isNotEmpty()
            ) {
                container.clearAuthSessionExpired()
            }

            val syncedAt = if (ytHistory.isNotEmpty()) System.currentTimeMillis() else _accountState.value.ytHistorySyncedAtMs
            _accountState.update {
                it.copy(
                    isSyncing = false,
                    ytLikedSongs = ytLiked,
                    ytLikedAlbums = ytLikedAlbums,
                    ytPlaylists = ytPlaylists,
                    ytHistorySongs = if (ytHistory.isNotEmpty()) ytHistory else it.ytHistorySongs,
                    ytHistorySyncedAtMs = syncedAt,
                    statusMessage = when {
                        silent -> null
                        accountInfo != null -> "Terhubung sebagai ${accountInfo.name} (${ytLiked.size} favorit, ${ytPlaylists.size} playlist)"
                        ytLiked.isNotEmpty() || ytPlaylists.isNotEmpty() -> "Sinkronisasi selesai (${ytLiked.size} favorit, ${ytPlaylists.size} playlist)"
                        else -> "Akun Google belum merespons. Coba masuk kembali jika perlu."
                    }
                )
            }
        }
    }

    fun openRemotePlaylist(playlist: RemotePlaylist) {
        _accountState.update {
            it.copy(
                activeRemotePlaylist = playlist,
                activeRemotePlaylistSongs = emptyList(),
                originalRemotePlaylistSongs = emptyList(),
                isLoadingRemotePlaylist = true
            )
        }
        viewModelScope.launch {
            val songs = runCatching { container.innerTube.getPlaylistSongs(playlist.browseId) }
                .getOrDefault(emptyList())
                .map { it.copy(queueEntryId = UUID.randomUUID().toString()) }
            _accountState.update {
                it.copy(
                    activeRemotePlaylistSongs = songs,
                    originalRemotePlaylistSongs = songs,
                    isLoadingRemotePlaylist = false
                )
            }
        }
    }

    fun reorderActiveRemotePlaylistSongs(fromIndex: Int, toIndex: Int) {
        _accountState.update { state ->
            val current = state.activeRemotePlaylistSongs
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = current.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            state.copy(activeRemotePlaylistSongs = mutable)
        }
    }

    fun resetActiveRemotePlaylistOrder() {
        _accountState.update { state ->
            if (state.originalRemotePlaylistSongs.isEmpty()) {
                state
            } else {
                state.copy(activeRemotePlaylistSongs = state.originalRemotePlaylistSongs)
            }
        }
    }

    fun closeRemotePlaylist() {
        _accountState.update {
            it.copy(
                activeRemotePlaylist = null,
                activeRemotePlaylistSongs = emptyList(),
                originalRemotePlaylistSongs = emptyList(),
                isLoadingRemotePlaylist = false
            )
        }
    }

    // Spotify Integration (`FR-5`)
    fun completeSpotifyLogin(spDc: String, spKey: String = "") {
        val saved = container.spotifyAccountStore.saveLogin(spDc = spDc, spKey = spKey)
        if (!saved) {
            _spotifyState.update {
                it.copy(statusMessage = "Gagal menghubungkan Spotify. Silakan masuk kembali.")
            }
            return
        }
        container.spotifyAuthClient.invalidateToken()
        spotifyHomeLoaded = false
        _spotifyState.update { it.copy(statusMessage = "Spotify terhubung, menyinkronkan koleksi...") }
        syncSpotifyLibrary(silent = false, refreshHomeAfter = true)
    }

    fun syncSpotifyLibrary(silent: Boolean = false, refreshHomeAfter: Boolean = false) {
        if (!container.spotifyAccountStore.isLoggedIn) return
        if (silent && spotifyLibrarySyncJob?.isActive == true) return
        spotifyLibrarySyncJob?.cancel()
        spotifyLibrarySyncJob = viewModelScope.launch {
            _spotifyState.update {
                it.copy(
                    isSyncing = true,
                    statusMessage = if (silent) it.statusMessage else "Menyinkronkan library Spotify..."
                )
            }
            val profileResult: Result<com.zukatune.app.model.SpotifyAccountInfo>
            val likedResult: Result<List<SpotifyTrack>>
            val albumsResult: Result<List<SpotifyAlbum>>
            val playlistsResult: Result<List<SpotifyPlaylist>>
            val followedArtistsResult: Result<List<SpotifyArtistItem>>
            coroutineScope {
                val pDef = async { runCatching { container.spotifyApiClient.getProfile() } }
                val lDef = async { runCatching { container.spotifyApiClient.getSavedTracks() } }
                val aDef = async { runCatching { container.spotifyApiClient.getSavedAlbums() } }
                val plDef = async { runCatching { container.spotifyApiClient.getPlaylists() } }
                val faDef = async { runCatching { container.spotifyApiClient.getFollowedArtists() } }
                profileResult = pDef.await()
                likedResult = lDef.await()
                albumsResult = aDef.await()
                playlistsResult = plDef.await()
                followedArtistsResult = faDef.await()
            }
            val accountInfo = profileResult.getOrNull()
            val tracksList = likedResult.getOrNull()
            val albumsList = albumsResult.getOrNull()
            val playlistsList = playlistsResult.getOrNull()
            val artistsList = followedArtistsResult.getOrNull()

            if (accountInfo != null) {
                container.spotifyAccountStore.updateAccountInfo(accountInfo)
            }
            _spotifyState.update { state ->
                val resolvedTracks = tracksList ?: state.likedTracks
                val resolvedAlbums = albumsList ?: state.savedAlbums
                val resolvedPlaylists = playlistsList ?: state.playlists
                val resolvedArtists = artistsList ?: state.followedArtists
                state.copy(
                    isSyncing = false,
                    likedTracks = resolvedTracks,
                    savedAlbums = resolvedAlbums,
                    playlists = resolvedPlaylists,
                    followedArtists = resolvedArtists,
                    statusMessage = when {
                        silent -> null
                        accountInfo != null -> "Terhubung sebagai ${accountInfo.displayName} (${resolvedTracks.size} lagu, ${resolvedPlaylists.size} playlist)"
                        resolvedTracks.isNotEmpty() || resolvedPlaylists.isNotEmpty() -> "Sinkronisasi Spotify selesai (${resolvedTracks.size} lagu)"
                        else -> "Gagal membaca koleksi Spotify. Coba login ulang jika perlu."
                    }
                )
            }
            if (refreshHomeAfter) {
                loadSpotifyHome(forceRefresh = true, refreshLibrary = false)
            }
        }
    }

    private fun observeSpotifyQueueFeeder() {
        viewModelScope.launch {
            playbackState
                .map { Triple(it.currentIndex, it.queue.size, it.currentSong?.videoId) }
                .distinctUntilChanged()
                .collectLatest { (currentIndex, queueSize, _) ->
                    val targetSession = pendingSpotifySessionId
                    if (targetSession == -1L) return@collectLatest
                    if (container.queueSession.value.sessionId != targetSession) {
                        clearPendingSpotifyQueue()
                        return@collectLatest
                    }
                    if (pendingSpotifyTracks.isEmpty()) {
                        container.setQueueSessionPendingExternalTracks(targetSession, false)
                        pendingSpotifySessionId = -1L
                        return@collectLatest
                    }
                    val remainingInQueue = if (currentIndex >= 0) {
                        (queueSize - 1 - currentIndex).coerceAtLeast(0)
                    } else {
                        queueSize
                    }
                    if (remainingInQueue <= 8 && spotifyBatchJob?.isActive != true) {
                        spotifyBatchJob = viewModelScope.launch {
                            feedNextSpotifyBatch(targetSession, batchSize = 10)
                        }
                    }
                }
        }
    }

    private fun clearPendingSpotifyQueue() {
        spotifyBatchJob?.cancel()
        spotifyBatchJob = null
        pendingSpotifyTracks.clear()
        pendingSpotifySessionId = -1L
    }

    private suspend fun resolveSpotifyBatchInOrder(tracks: List<SpotifyTrack>): List<Song> {
        if (tracks.isEmpty()) return emptyList()
        val semaphore = Semaphore(4)
        return coroutineScope {
            tracks.mapIndexed { idx, track ->
                async {
                    semaphore.withPermit {
                        idx to runCatching { container.spotifyTrackMatcher.resolve(track) }.getOrNull()
                    }
                }
            }.awaitAll()
                .sortedBy { it.first }
                .mapNotNull { it.second }
        }
    }

    private suspend fun feedNextSpotifyBatch(sessionId: Long, batchSize: Int) {
        if (container.queueSession.value.sessionId != sessionId) return
        val batch = buildList {
            while (size < batchSize && pendingSpotifyTracks.isNotEmpty()) {
                add(pendingSpotifyTracks.removeFirst())
            }
        }
        if (batch.isEmpty()) {
            container.setQueueSessionPendingExternalTracks(sessionId, false)
            pendingSpotifySessionId = -1L
            return
        }
        val resolved = resolveSpotifyBatchInOrder(batch)
        if (container.queueSession.value.sessionId != sessionId) return
        if (resolved.isNotEmpty()) {
            container.playerController.addCollectionToQueue(resolved)
        }
        if (pendingSpotifyTracks.isEmpty()) {
            container.setQueueSessionPendingExternalTracks(sessionId, false)
            pendingSpotifySessionId = -1L
        }
    }

    fun logoutSpotify() {
        spotifyResolveJob?.cancel()
        spotifyLibrarySyncJob?.cancel()
        spotifyHomeLoadJob?.cancel()
        clearPendingSpotifyQueue()
        spotifyHomeLoaded = false
        container.spotifyAccountStore.logout()
        container.spotifyAuthClient.invalidateToken()
        _spotifyState.value = SpotifyUiState(statusMessage = "Logout dari Spotify berhasil.")
    }

    fun loadSpotifyHome(forceRefresh: Boolean = false, refreshLibrary: Boolean = forceRefresh) {
        if (!container.spotifyAccountStore.isLoggedIn) return
        if (!forceRefresh && (spotifyHomeLoaded || spotifyHomeLoadJob?.isActive == true)) return
        if (forceRefresh) {
            spotifyHomeLoadJob?.cancel()
        }
        spotifyHomeLoadJob = viewModelScope.launch {
            if (!forceRefresh && spotifyLibrarySyncJob?.isActive == true) {
                _spotifyState.update { it.copy(isLoadingHome = true, homeError = null) }
                spotifyLibrarySyncJob?.join()
            }
            val cur = _spotifyState.value
            _spotifyState.update { it.copy(isLoadingHome = true, homeError = null) }

            // Stage 1: Primary Spotify Pathfinder GraphQL calls (rich Home feed, New Releases,
            // Recents, and missing Library collections). Emits immediately before REST enrichment.
            val homeResult: Result<SpotifyHomeFeed>
            val releasesResult: Result<List<SpotifyAlbum>>
            val recentsResult: Result<List<SpotifyTrack>>
            val likedResult: Result<List<SpotifyTrack>>?
            val albumsResult: Result<List<SpotifyAlbum>>?
            val playlistsResult: Result<List<SpotifyPlaylist>>?
            val followedArtistsResult: Result<List<SpotifyArtistItem>>?

            coroutineScope {
                val hDef = async { runCatching { container.spotifyApiClient.getHomeFeed(sectionItemsLimit = 15) } }
                val relDef = async { runCatching { container.spotifyApiClient.getWhatsNewReleases(limit = 20) } }
                val rDef = async { runCatching { container.spotifyApiClient.getRecentlyPlayed(24) } }
                val lDef = if (cur.likedTracks.isEmpty() || refreshLibrary) {
                    async { runCatching { container.spotifyApiClient.getSavedTracks() } }
                } else null
                val alDef = if (cur.savedAlbums.isEmpty() || refreshLibrary) {
                    async { runCatching { container.spotifyApiClient.getSavedAlbums() } }
                } else null
                val plDef = if (cur.playlists.isEmpty() || refreshLibrary) {
                    async { runCatching { container.spotifyApiClient.getPlaylists() } }
                } else null
                val faDef = if (cur.followedArtists.isEmpty() || refreshLibrary) {
                    async { runCatching { container.spotifyApiClient.getFollowedArtists() } }
                } else null

                homeResult = hDef.await()
                releasesResult = relDef.await()
                recentsResult = rDef.await()
                likedResult = lDef?.await()
                albumsResult = alDef?.await()
                playlistsResult = plDef?.await()
                followedArtistsResult = faDef?.await()
            }

            val parsedHome = homeResult.getOrNull()
            val parsedReleases = releasesResult.getOrNull()
            val parsedRecents = recentsResult.getOrNull()
            val parsedLiked = likedResult?.getOrNull()
            val parsedAlbums = albumsResult?.getOrNull()
            val parsedPlaylists = playlistsResult?.getOrNull()
            val parsedFollowedArtists = followedArtistsResult?.getOrNull()

            _spotifyState.update { state ->
                state.copy(
                    homeFeed = parsedHome?.takeIf { !it.isEmpty } ?: state.homeFeed,
                    newReleases = parsedReleases?.takeIf { it.isNotEmpty() || forceRefresh } ?: state.newReleases,
                    recentlyPlayed = parsedRecents?.takeIf { it.isNotEmpty() } ?: state.recentlyPlayed,
                    likedTracks = parsedLiked?.takeIf { it.isNotEmpty() || forceRefresh } ?: state.likedTracks,
                    savedAlbums = parsedAlbums?.takeIf { it.isNotEmpty() || forceRefresh } ?: state.savedAlbums,
                    playlists = parsedPlaylists?.takeIf { it.isNotEmpty() || forceRefresh } ?: state.playlists,
                    followedArtists = parsedFollowedArtists?.takeIf { it.isNotEmpty() || forceRefresh } ?: state.followedArtists
                )
            }

            // Stage 2: Secondary REST enrichment (Top Tracks & Top Artists with MEDIUM_TERM fallback).
            val (topTrackList, topArtistList) = coroutineScope {
                val tDef = async {
                    val short = runCatching { container.spotifyApiClient.getTopTracks(SpotifyTimeRange.SHORT_TERM, 24) }
                    val shortList = short.getOrNull()
                    when {
                        !shortList.isNullOrEmpty() -> shortList
                        short.isSuccess -> runCatching {
                            container.spotifyApiClient.getTopTracks(SpotifyTimeRange.MEDIUM_TERM, 24)
                        }.getOrDefault(emptyList())
                        else -> emptyList()
                    }
                }
                val arDef = async {
                    val short = runCatching { container.spotifyApiClient.getTopArtists(SpotifyTimeRange.SHORT_TERM, 16) }
                    val shortList = short.getOrNull()
                    when {
                        !shortList.isNullOrEmpty() -> shortList
                        short.isSuccess -> runCatching {
                            container.spotifyApiClient.getTopArtists(SpotifyTimeRange.MEDIUM_TERM, 16)
                        }.getOrDefault(emptyList())
                        else -> emptyList()
                    }
                }
                tDef.await() to arDef.await()
            }

            // Stage 3: Last-resort preview tracks from user's first playlist when all track feeds
            // and Spotify Home sections came back empty (e.g. brand-new account or REST block).
            val afterStage2 = _spotifyState.value
            val fallbackTracks = if (
                afterStage2.recentlyPlayed.isEmpty() &&
                topTrackList.isEmpty() &&
                afterStage2.topTracks.isEmpty() &&
                afterStage2.likedTracks.isEmpty() &&
                afterStage2.homeFeed.isEmpty &&
                afterStage2.playlists.isNotEmpty()
            ) {
                runCatching {
                    container.spotifyApiClient.getPlaylistTracks(afterStage2.playlists.first().id, limit = 18)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val authExpired = listOfNotNull(
                homeResult.exceptionOrNull(),
                recentsResult.exceptionOrNull(),
                likedResult?.exceptionOrNull(),
                playlistsResult?.exceptionOrNull()
            ).any { it is SpotifyAuthException && it.statusCode == 401 }

            _spotifyState.update { state ->
                val resolvedRecents = when {
                    state.recentlyPlayed.isNotEmpty() -> state.recentlyPlayed
                    fallbackTracks.isNotEmpty() -> fallbackTracks
                    else -> state.recentlyPlayed
                }
                val hasRichContent = !state.homeFeed.isEmpty ||
                    state.newReleases.isNotEmpty() ||
                    resolvedRecents.isNotEmpty() ||
                    topTrackList.isNotEmpty() ||
                    state.topTracks.isNotEmpty() ||
                    state.likedTracks.isNotEmpty() ||
                    state.savedAlbums.isNotEmpty() ||
                    topArtistList.isNotEmpty() ||
                    state.topArtists.isNotEmpty() ||
                    state.followedArtists.isNotEmpty()
                spotifyHomeLoaded = hasRichContent
                state.copy(
                    isLoadingHome = false,
                    recentlyPlayed = resolvedRecents,
                    topTracks = if (topTrackList.isNotEmpty()) topTrackList else state.topTracks,
                    topArtists = if (topArtistList.isNotEmpty()) topArtistList else state.topArtists,
                    homeError = if (authExpired && !hasRichContent && state.playlists.isEmpty()) {
                        "Sesi Spotify berakhir. Silakan masuk kembali di tab Saya."
                    } else {
                        null
                    }
                )
            }
        }
    }

    private fun withResolvedSpotifyTrack(track: SpotifyTrack, onResolved: (Song) -> Unit) {
        viewModelScope.launch {
            _spotifyState.update { it.copy(resolvingTrackId = track.id) }
            val resolved = runCatching {
                container.spotifyTrackMatcher.resolve(track, verifyPlayable = true)
            }.getOrNull()
            _spotifyState.update { it.copy(resolvingTrackId = null) }
            if (resolved != null) {
                onResolved(resolved)
            } else {
                _spotifyState.update {
                    it.copy(statusMessage = "Tidak dapat menemukan audio YouTube Music untuk \"${track.title}\"")
                }
            }
        }
    }

    fun playSpotifyTrackAfterThis(track: SpotifyTrack) {
        withResolvedSpotifyTrack(track, ::playAfterThis)
    }

    fun addSpotifyTrackToQueue(track: SpotifyTrack) {
        withResolvedSpotifyTrack(track, ::addToQueue)
    }

    fun startSpotifyTrackRadio(track: SpotifyTrack) {
        withResolvedSpotifyTrack(track, ::startSongRadio)
    }

    fun downloadSpotifyTrack(track: SpotifyTrack) {
        if (container.isCachingDisabled()) {
            _cacheMessage.value = "Cache sedang nonaktif (0 MB). Naikkan batas cache di Pengaturan untuk mengunduh lagu."
            return
        }
        withResolvedSpotifyTrack(track, ::downloadSong)
    }

    fun resolveSpotifyTrackForAction(track: SpotifyTrack, onResolved: (Song) -> Unit) {
        withResolvedSpotifyTrack(track, onResolved)
    }

    fun spotifyTrackToPreviewSong(track: SpotifyTrack): Song = Song(
        videoId = track.id,
        title = track.title,
        artist = track.artist,
        album = track.album,
        durationSeconds = (track.durationMs / 1000).coerceAtLeast(0),
        thumbnailUrl = track.thumbnailUrl,
        sourceTrackId = track.id
    )

    fun refreshDeviceAudioFolders() {
        val granted = DeviceAudioScanner.hasAudioPermission(container.appContext)
        _deviceAudioState.update { it.copy(hasPermission = granted) }
        if (!granted) {
            _deviceAudioState.update {
                it.copy(
                    isScanning = false,
                    folders = emptyList(),
                    activeFolderId = null,
                    activeFolderSongs = emptyList(),
                    originalFolderSongs = emptyList()
                )
            }
            return
        }
        viewModelScope.launch {
            _deviceAudioState.update { it.copy(isScanning = true) }
            val scanned = DeviceAudioScanner.scanFolders(container.appContext)
            _deviceAudioState.update { cur ->
                val activeId = cur.activeFolderId
                val updatedFolder = activeId?.let { id -> scanned.firstOrNull { it.id == id } }
                cur.copy(
                    hasPermission = true,
                    isScanning = false,
                    folders = scanned,
                    activeFolderId = updatedFolder?.id,
                    activeFolderSongs = updatedFolder?.songs ?: emptyList(),
                    originalFolderSongs = updatedFolder?.songs ?: emptyList()
                )
            }
        }
    }

    fun openDeviceFolder(folder: DeviceAudioFolder) {
        _deviceAudioState.update {
            it.copy(
                activeFolderId = folder.id,
                activeFolderSongs = folder.songs,
                originalFolderSongs = folder.songs
            )
        }
    }

    fun closeDeviceFolder() {
        _deviceAudioState.update {
            it.copy(
                activeFolderId = null,
                activeFolderSongs = emptyList(),
                originalFolderSongs = emptyList()
            )
        }
    }

    fun reorderActiveDeviceFolder(fromIndex: Int, toIndex: Int) {
        _deviceAudioState.update { state ->
            val current = state.activeFolderSongs.toMutableList()
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                state
            } else {
                val moved = current.removeAt(fromIndex)
                current.add(toIndex, moved)
                state.copy(activeFolderSongs = current)
            }
        }
    }

    fun resetActiveDeviceFolderOrder() {
        _deviceAudioState.update { state ->
            if (state.originalFolderSongs.isEmpty()) state
            else state.copy(activeFolderSongs = state.originalFolderSongs)
        }
    }

    fun playDeviceFolder(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        if (shuffle) {
            playPlaylist(songs.shuffled(), 0)
        } else {
            playPlaylist(songs, startIndex)
        }
    }

    fun playDeviceFolderAfterThis(songs: List<Song>) {
        playCollectionAfterThis(songs)
    }

    fun addDeviceFolderToQueue(songs: List<Song>) {
        addCollectionToQueue(songs)
    }

    fun openSpotifyPlaylist(playlist: SpotifyPlaylist) {
        _spotifyState.update {
            it.copy(
                activeSpotifyPlaylist = playlist,
                activeSpotifyPlaylistTracks = emptyList(),
                isLoadingSpotifyPlaylist = true,
                activeSpotifyAlbum = null,
                activeSpotifyAlbumTracks = emptyList()
            )
        }
        viewModelScope.launch {
            val tracks = runCatching {
                container.spotifyApiClient.getPlaylistTracks(playlist.id)
            }.getOrDefault(emptyList())
            _spotifyState.update {
                it.copy(
                    activeSpotifyPlaylistTracks = tracks,
                    isLoadingSpotifyPlaylist = false
                )
            }
        }
    }

    fun closeSpotifyPlaylist() {
        _spotifyState.update {
            it.copy(
                activeSpotifyPlaylist = null,
                activeSpotifyPlaylistTracks = emptyList(),
                isLoadingSpotifyPlaylist = false
            )
        }
    }

    fun openSpotifyAlbum(album: SpotifyAlbum) {
        _spotifyState.update {
            it.copy(
                activeSpotifyAlbum = album,
                activeSpotifyAlbumTracks = emptyList(),
                isLoadingSpotifyAlbum = true,
                activeSpotifyPlaylist = null,
                activeSpotifyPlaylistTracks = emptyList()
            )
        }
        viewModelScope.launch {
            val tracks = runCatching {
                container.spotifyApiClient.getAlbumTracks(album.id)
            }.getOrDefault(emptyList())
            _spotifyState.update {
                it.copy(
                    activeSpotifyAlbumTracks = tracks,
                    isLoadingSpotifyAlbum = false
                )
            }
        }
    }

    fun closeSpotifyAlbum() {
        _spotifyState.update {
            it.copy(
                activeSpotifyAlbum = null,
                activeSpotifyAlbumTracks = emptyList(),
                isLoadingSpotifyAlbum = false
            )
        }
    }

    fun playSpotifyTrack(track: SpotifyTrack) {
        playSpotifyTracks(listOf(track), startIndex = 0, isAlbum = false, shuffle = false)
    }

    fun playSpotifyTracks(
        tracks: List<SpotifyTrack>,
        startIndex: Int = 0,
        isAlbum: Boolean = false,
        shuffle: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val orderedTracks = if (shuffle) tracks.shuffled() else tracks.drop(safeIdx)
        if (orderedTracks.isEmpty()) return

        spotifyResolveJob?.cancel()
        clearPendingSpotifyQueue()
        spotifyResolveJob = viewModelScope.launch {
            var resolvedFirst: Song? = null
            var firstIdx = 0
            val maxProbe = if (shuffle || safeIdx == 0) minOf(3, orderedTracks.size) else 1
            for (idx in 0 until maxProbe) {
                val candidate = orderedTracks[idx]
                _spotifyState.update { it.copy(resolvingTrackId = candidate.id) }
                val match = runCatching {
                    container.spotifyTrackMatcher.resolve(candidate, verifyPlayable = true)
                }.getOrNull()
                if (match != null) {
                    resolvedFirst = match
                    firstIdx = idx
                    break
                }
            }
            _spotifyState.update { it.copy(resolvingTrackId = null) }

            if (resolvedFirst == null) {
                _spotifyState.update {
                    it.copy(statusMessage = "Tidak dapat menemukan audio YouTube Music untuk \"${orderedTracks.first().title}\"")
                }
                return@launch
            }

            val remainingAfterFirst = orderedTracks.drop(firstIdx + 1)
            val mode = when {
                isAlbum -> QueueMode.ALBUM
                orderedTracks.size > 1 -> QueueMode.PLAYLIST
                else -> QueueMode.NON_PLAYLIST_RADIO
            }
            container.playerController.playSong(
                song = resolvedFirst,
                queue = listOf(resolvedFirst),
                startIndex = 0,
                mode = mode,
                hasPendingExternalTracks = remainingAfterFirst.isNotEmpty()
            )
            if (remainingAfterFirst.isNotEmpty()) {
                val activeSessionId = container.queueSession.value.sessionId
                pendingSpotifySessionId = activeSessionId
                pendingSpotifyTracks.addAll(remainingAfterFirst)

                val chunk1 = buildList {
                    while (size < 4 && pendingSpotifyTracks.isNotEmpty()) {
                        add(pendingSpotifyTracks.removeFirst())
                    }
                }
                val resolvedChunk1 = resolveSpotifyBatchInOrder(chunk1)
                if (container.queueSession.value.sessionId != activeSessionId) return@launch
                if (resolvedChunk1.isNotEmpty()) {
                    container.playerController.addCollectionToQueue(resolvedChunk1)
                }

                if (pendingSpotifyTracks.isNotEmpty()) {
                    val chunk2 = buildList {
                        while (size < 8 && pendingSpotifyTracks.isNotEmpty()) {
                            add(pendingSpotifyTracks.removeFirst())
                        }
                    }
                    val resolvedChunk2 = resolveSpotifyBatchInOrder(chunk2)
                    if (container.queueSession.value.sessionId != activeSessionId) return@launch
                    if (resolvedChunk2.isNotEmpty()) {
                        container.playerController.addCollectionToQueue(resolvedChunk2)
                    }
                }

                if (pendingSpotifyTracks.isEmpty()) {
                    container.setQueueSessionPendingExternalTracks(activeSessionId, false)
                    pendingSpotifySessionId = -1L
                }
            }
        }
    }

    fun setMainPlaybackPlaying(playing: Boolean) {
        container.playerController.setPlaying(playing)
    }

    suspend fun resolveRecapSoundtrackUrl(videoId: String): Pair<String, String>? {
        if (videoId.isBlank()) return null
        val resolved = container.streamResolver.resolve(videoId, container.audioQuality.value) ?: return null
        return resolved.url to resolved.userAgent
    }

    fun loadRecap(period: RecapPeriod = _recapState.value.selectedPeriod) {
        viewModelScope.launch {
            _recapState.update { it.copy(selectedPeriod = period, isLoading = true, error = null) }
            val nowMs = System.currentTimeMillis()
            val startMs = computePeriodStartMs(period, nowMs)
            val endMs = nowMs + 1L

            val dao = container.database.recapDao()
            val totals = dao.totals(startMs, endMs)
            val topSongRows = dao.topSongs(startMs, endMs)
            val topArtistRows = dao.topArtists(startMs, endMs)
            val topAlbumRows = dao.topAlbums(startMs, endMs)
            val dayHours = dao.dayHours(startMs, endMs)
            val peakHour = dayHours
                .groupBy { it.hour }
                .mapValues { (_, list) -> list.sumOf { it.milliseconds } }
                .maxByOrNull { it.value }
                ?.key

            val (spTracks, spArtists) = if (container.spotifyAccountStore.isLoggedIn) {
                coroutineScope {
                    val tDef = async {
                        runCatching { container.spotifyApiClient.getTopTracks(period.spotifyRange, limit = 10) }
                            .getOrDefault(emptyList())
                    }
                    val aDef = async {
                        runCatching { container.spotifyApiClient.getTopArtists(period.spotifyRange, limit = 10) }
                            .getOrDefault(emptyList())
                    }
                    tDef.await() to aDef.await()
                }
            } else {
                emptyList<SpotifyTrack>() to emptyList()
            }

            val topArtists = topArtistRows.map { row ->
                RecapRankItem(
                    id = row.id,
                    title = row.title,
                    subtitle = row.subtitle,
                    artworkUrl = row.artwork,
                    totalMs = row.milliseconds,
                    playCount = row.plays
                )
            }
            val topSongs = topSongRows.map { row ->
                RecapRankItem(
                    id = row.id,
                    title = row.title,
                    subtitle = row.subtitle,
                    artworkUrl = row.artwork,
                    totalMs = row.milliseconds,
                    playCount = row.plays
                )
            }
            val topAlbums = topAlbumRows.map { row ->
                RecapRankItem(
                    id = row.id,
                    title = row.title,
                    subtitle = row.subtitle,
                    artworkUrl = row.artwork,
                    totalMs = row.milliseconds,
                    playCount = row.plays
                )
            }

            val topSongVideoId = topSongs.firstOrNull()?.id?.takeIf { it.isNotBlank() }
                ?: spTracks.firstOrNull()?.let { track ->
                    runCatching { container.spotifyTrackMatcher.resolve(track)?.videoId }.getOrNull()
                }

            val hasSpotifyData = spTracks.isNotEmpty() || spArtists.isNotEmpty()
            val sourceLabel = when {
                hasSpotifyData && totals.plays > 0 -> "ZukaTune + Spotify"
                hasSpotifyData -> "Spotify"
                else -> "ZukaTune"
            }

            _recapState.update {
                it.copy(
                    isLoading = false,
                    snapshot = RecapSnapshot(
                        period = period,
                        totalMs = totals.milliseconds,
                        totalPlays = totals.plays,
                        uniqueTracks = totals.tracks,
                        peakHour = peakHour,
                        topArtists = topArtists,
                        topSongs = topSongs,
                        topAlbums = topAlbums,
                        spotifyTopArtists = spArtists,
                        spotifyTopTracks = spTracks,
                        topSongVideoId = topSongVideoId,
                        sourceLabel = sourceLabel
                    )
                )
            }
        }
    }

    private fun computePeriodStartMs(period: RecapPeriod, nowMs: Long): Long {
        if (period == RecapPeriod.ALL_TIME) return 0L
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (period) {
            RecapPeriod.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            RecapPeriod.LAST_3_MONTHS -> {
                cal.add(Calendar.DAY_OF_YEAR, -90)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            RecapPeriod.THIS_YEAR -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            RecapPeriod.ALL_TIME -> Unit
        }
        return cal.timeInMillis.coerceAtLeast(0L)
    }

    // Playback actions (`FR-3.1`)
    fun startSongRadio(song: Song) {
        if (song.isLocalFile || song.videoId.isBlank()) return
        container.playerController.playSong(
            song = song,
            queue = listOf(song),
            startIndex = 0,
            mode = QueueMode.NON_PLAYLIST_RADIO,
            forceRadio = true
        )
    }

    fun playSongNonPlaylist(song: Song) {
        container.playerController.playSong(
            song = song,
            queue = listOf(song),
            startIndex = 0,
            mode = QueueMode.NON_PLAYLIST_RADIO
        )
    }

    fun playPlaylist(songs: List<Song>, startIndex: Int = 0, sourcePlaylistId: String? = null) {
        if (songs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        container.playerController.playSong(
            song = songs[safeIdx],
            queue = songs,
            startIndex = safeIdx,
            mode = QueueMode.PLAYLIST,
            sourcePlaylistId = sourcePlaylistId
        )
    }

    fun playArtistSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        container.playerController.playSong(
            song = songs[safeIdx],
            queue = songs,
            startIndex = safeIdx,
            mode = QueueMode.ARTIST,
            shuffle = shuffle
        )
    }

    fun playAlbumSongs(
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        album: ArtistAlbum? = _activeArtistAlbumState.value.album
    ) {
        if (songs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        if (album != null) {
            container.playerController.playAlbum(
                album = album,
                songs = songs,
                startIndex = safeIdx,
                shuffle = shuffle
            )
        } else {
            container.playerController.playSong(
                song = songs[safeIdx],
                queue = songs,
                startIndex = safeIdx,
                mode = QueueMode.ALBUM,
                shuffle = shuffle
            )
        }
    }

    fun playSong(
        song: Song,
        queue: List<Song> = listOf(song),
        startIndex: Int = 0,
        mode: QueueMode = QueueMode.NON_PLAYLIST_RADIO
    ) {
        container.playerController.playSong(song, queue, startIndex, mode)
    }

    fun playAfterThis(song: Song) = container.playerController.playAfterThis(song)
    fun addToQueue(song: Song) = container.playerController.addToQueue(song)
    fun playNext(song: Song) = container.playerController.playNext(song)
    fun playCollectionAfterThis(
        songs: List<Song>,
        album: ArtistAlbum? = null
    ) {
        if (album != null) {
            container.playerController.playCollectionAfterThis(
                songs = songs,
                modeIfEmpty = QueueMode.ALBUM,
                albumPlaylistId = album.playlistId,
                sourceArtistName = album.artistName
            )
        } else {
            container.playerController.playCollectionAfterThis(songs = songs)
        }
    }

    fun addCollectionToQueue(
        songs: List<Song>,
        album: ArtistAlbum? = null
    ) {
        if (album != null) {
            container.playerController.addCollectionToQueue(
                songs = songs,
                modeIfEmpty = QueueMode.ALBUM,
                albumPlaylistId = album.playlistId,
                sourceArtistName = album.artistName
            )
        } else {
            container.playerController.addCollectionToQueue(songs = songs)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = container.playerController.moveQueueItem(fromIndex, toIndex)
    fun moveQueueItemToNext(fromIndex: Int) = container.playerController.moveQueueItemToNext(fromIndex)
    fun jumpToQueueIndex(index: Int) = container.playerController.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = container.playerController.removeFromQueue(index)
    fun removeFromQueueByVideoId(videoId: String) = container.playerController.removeFromQueueByVideoId(videoId)
    fun undoRemoveFromQueue() = container.playerController.undoRemoveFromQueue()
    fun dismissUndoRemoval() = container.playerController.dismissUndoRemoval()
    fun togglePlayPause() = container.playerController.togglePlayPause()
    fun skipNext() = container.playerController.skipNext()
    fun skipPrevious() = container.playerController.skipPrevious()
    fun seekTo(ms: Long) = container.playerController.seekTo(ms)
    fun toggleShuffle() = container.playerController.toggleShuffle()
    fun cycleRepeatMode() = container.playerController.cycleRepeatMode()
    fun clearPlaybackError() = container.playerController.clearError()

    fun retryCurrentTrack() {
        playbackState.value.currentSong?.videoId?.let { vid ->
            container.streamResolver.invalidate(vid)
        }
        container.playerController.retryCurrent()
    }

    fun setAudioQuality(quality: AudioQuality) {
        container.setAudioQuality(quality)
    }

    fun setNotificationLyricsEnabled(enabled: Boolean) {
        container.setNotificationLyricsEnabled(enabled)
    }

    fun setYtHistorySyncEnabled(enabled: Boolean) {
        container.setYtHistorySyncEnabled(enabled)
    }

    fun setArtistIncludeMv(enabled: Boolean) {
        container.setArtistIncludeMv(enabled)
    }

    fun setArtistIncludeLive(enabled: Boolean) {
        container.setArtistIncludeLive(enabled)
    }

    fun setPreferOfficialAudio(enabled: Boolean) {
        container.setPreferOfficialAudio(enabled)
    }

    fun setAvoidMusicVideos(enabled: Boolean) {
        container.setAvoidMusicVideos(enabled)
        val activeQuery = _homeState.value.searchQuery
        if (activeQuery.isNotBlank()) {
            executeSearch(activeQuery, force = true)
        }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        container.setAutoplayEnabled(enabled)
    }

    fun updatePlayerStyleConfig(transform: (PlayerStyleConfig) -> PlayerStyleConfig) {
        container.updatePlayerStyleConfig(transform)
    }

    fun selectThemePreset(preset: ThemePreset) {
        container.selectThemePreset(preset)
    }

    fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        container.updateThemeConfig(transform)
    }

    // Favorites & Playlists (syncs Like/Unlike to YT Music when logged in)
    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val nowLiked = container.database.songDao().toggleLike(song)
            if (!song.isLocalFile && container.accountStore.isLoggedIn) {
                runCatching { container.innerTube.setLikeStatus(song.videoId, nowLiked) }
            }
            if (!nowLiked && song.videoId != playbackState.value.currentSong?.videoId) {
                container.evictSongCacheIfNotEligible(song.videoId)
            }
            container.refreshAudioCacheUsage()
            _cachedSongs.value = container.loadCachedSongs()
        }
    }

    fun createPlaylist(name: String, initialSong: Song? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val playlistId = container.database.playlistDao().createPlaylist(
                PlaylistEntity(name = trimmed)
            )
            if (initialSong != null) {
                addSongToPlaylistInternal(playlistId, initialSong)
            }
        }
    }

    fun createPlaylistFromSongs(name: String, songs: List<Song>) {
        val trimmed = name.trim()
        val uniqueSongs = songs.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
        if (trimmed.isEmpty() || uniqueSongs.isEmpty()) return
        viewModelScope.launch {
            val songDao = container.database.songDao()
            val playlistDao = container.database.playlistDao()
            val playlistId = playlistDao.createPlaylist(PlaylistEntity(name = trimmed))
            uniqueSongs.forEachIndexed { idx, song ->
                if (songDao.getById(song.videoId) == null) {
                    songDao.upsert(SongEntity.fromSong(song))
                }
                playlistDao.addSongToPlaylist(
                    PlaylistSongCrossRef(
                        playlistId = playlistId,
                        videoId = song.videoId,
                        position = idx
                    )
                )
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            container.database.playlistDao().deletePlaylist(playlistId)
            container.clearSyncedPlaylistLinks(playlistId)
        }
    }

    fun clearPlaylistSyncState() {
        _playlistSyncState.value = PlaylistSyncUiState()
    }

    fun getSyncedRemotePlaylistId(localPlaylistId: Long, target: PlaylistSyncTarget): String? =
        when (target) {
            PlaylistSyncTarget.YOUTUBE_MUSIC -> container.getSyncedYtmPlaylistId(localPlaylistId)
            PlaylistSyncTarget.SPOTIFY -> container.getSyncedSpotifyPlaylistId(localPlaylistId)
        }

    fun syncLocalPlaylist(
        playlist: PlaylistWithSongs,
        target: PlaylistSyncTarget,
        createNew: Boolean = false
    ) {
        if (_playlistSyncState.value.isSyncing) return
        val songs = playlist.songs.map { it.toSong() }
        if (songs.isEmpty()) {
            _playlistSyncState.value = PlaylistSyncUiState(
                isSyncing = false,
                target = target,
                resultMessage = "Playlist kosong, tidak ada lagu untuk disinkronkan.",
                isError = true
            )
            return
        }

        viewModelScope.launch {
            _playlistSyncState.value = PlaylistSyncUiState(
                isSyncing = true,
                target = target,
                progressText = "Menyiapkan sinkronisasi ke ${target.label}..."
            )
            try {
                when (target) {
                    PlaylistSyncTarget.YOUTUBE_MUSIC -> {
                        if (authSession.value?.isLoggedIn != true) {
                            _playlistSyncState.value = PlaylistSyncUiState(
                                isSyncing = false,
                                target = target,
                                resultMessage = "Hubungkan akun YouTube Music terlebih dahulu.",
                                isError = true
                            )
                            return@launch
                        }

                        var skippedCount = 0
                        val resolvedIds = withContext(Dispatchers.IO) {
                            val ids = ArrayList<String>(songs.size)
                            songs.forEachIndexed { idx, song ->
                                _playlistSyncState.update {
                                    it.copy(progressText = "Memproses lagu ${idx + 1}/${songs.size}...")
                                }
                                val resolved = if (!song.isLocalFile && song.videoId.isNotBlank()) {
                                    song.videoId
                                } else {
                                    val query = LocalPlaylistSyncMatcher.buildSearchQuery(song)
                                        .ifBlank { song.title.trim() }
                                    if (query.isBlank()) {
                                        null
                                    } else {
                                        runCatching { container.innerTube.searchSongs(query) }
                                            .getOrNull()
                                            ?.firstOrNull { !it.isLocalFile && it.videoId.isNotBlank() }
                                            ?.videoId
                                    }
                                }
                                if (!resolved.isNullOrBlank()) {
                                    ids.add(resolved)
                                } else {
                                    skippedCount++
                                }
                            }
                            ids.distinct()
                        }

                        if (resolvedIds.isEmpty()) {
                            _playlistSyncState.value = PlaylistSyncUiState(
                                isSyncing = false,
                                target = target,
                                resultMessage = "Tidak ada lagu yang cocok di YouTube Music.",
                                isError = true
                            )
                            return@launch
                        }

                        val existingId = if (!createNew) container.getSyncedYtmPlaylistId(playlist.playlist.id) else null
                        val skippedSuffix = if (skippedCount > 0) " ($skippedCount lagu tidak ditemukan)" else ""

                        var syncedCount = 0
                        var alreadyUpToDate = false
                        var updatedExisting = false

                        if (existingId != null) {
                            _playlistSyncState.update { it.copy(progressText = "Memeriksa playlist YouTube Music...") }
                            val remoteSongs = runCatching {
                                container.innerTube.getPlaylistSongs("VL$existingId", maxPages = 10)
                            }.getOrNull()
                            if (remoteSongs != null) {
                                val existingVideoIds = remoteSongs.map { it.videoId }.toHashSet()
                                val missingIds = resolvedIds.filterNot { it in existingVideoIds }
                                if (missingIds.isEmpty() && remoteSongs.isNotEmpty()) {
                                    alreadyUpToDate = true
                                    updatedExisting = true
                                } else {
                                    val toAdd = missingIds.ifEmpty { resolvedIds }
                                    _playlistSyncState.update { it.copy(progressText = "Menambahkan ${toAdd.size} lagu ke playlist...") }
                                    if (container.innerTube.addSongsToPlaylist(existingId, toAdd)) {
                                        syncedCount = toAdd.size
                                        updatedExisting = true
                                    }
                                }
                            }
                        }

                        if (!updatedExisting) {
                            _playlistSyncState.update { it.copy(progressText = "Membuat playlist baru di YouTube Music...") }
                            val createdId = container.innerTube.createPlaylist(
                                title = playlist.playlist.name,
                                videoIds = resolvedIds
                            )
                            if (createdId.isNullOrBlank()) {
                                _playlistSyncState.value = PlaylistSyncUiState(
                                    isSyncing = false,
                                    target = target,
                                    resultMessage = "Gagal membuat playlist di YouTube Music. Pastikan akun terhubung.",
                                    isError = true
                                )
                                return@launch
                            }
                            container.setSyncedYtmPlaylistId(playlist.playlist.id, createdId)
                            syncedCount = resolvedIds.size
                        }

                        syncYouTubeLibrary(silent = true)
                        val msg = if (alreadyUpToDate) {
                            "Playlist sudah sinkron dengan YouTube Music.$skippedSuffix"
                        } else {
                            "Berhasil menyinkronkan $syncedCount lagu ke YouTube Music.$skippedSuffix"
                        }
                        _playlistSyncState.value = PlaylistSyncUiState(
                            isSyncing = false,
                            target = target,
                            resultMessage = msg,
                            isError = false
                        )
                    }

                    PlaylistSyncTarget.SPOTIFY -> {
                        if (!spotifyLoggedIn.value) {
                            _playlistSyncState.value = PlaylistSyncUiState(
                                isSyncing = false,
                                target = target,
                                resultMessage = "Hubungkan akun Spotify terlebih dahulu.",
                                isError = true
                            )
                            return@launch
                        }

                        var skippedCount = 0
                        val resolvedUris = withContext(Dispatchers.IO) {
                            val mapDao = container.database.spotifyTrackMapDao()
                            val uris = ArrayList<String>(songs.size)
                            songs.forEachIndexed { idx, song ->
                                _playlistSyncState.update {
                                    it.copy(progressText = "Mencocokkan lagu ${idx + 1}/${songs.size}...")
                                }
                                var matchedUri: String? = null
                                if (!song.isLocalFile && song.videoId.isNotBlank()) {
                                    val cached = runCatching { mapDao.getByVideoId(song.videoId) }.getOrNull()
                                    if (cached != null && cached.spotifyTrackId.isNotBlank()) {
                                        matchedUri = "spotify:track:${cached.spotifyTrackId}"
                                    }
                                }
                                if (matchedUri == null) {
                                    val query = LocalPlaylistSyncMatcher.buildSearchQuery(song)
                                        .ifBlank { song.title.trim() }
                                    if (query.isNotBlank()) {
                                        val candidates = container.spotifyApiClient.searchTracks(query, limit = 5)
                                        val match = LocalPlaylistSyncMatcher.pickBestSpotifyTrack(song, candidates)
                                        if (match != null && match.id.isNotBlank()) {
                                            matchedUri = match.uri.takeIf { it.startsWith("spotify:track:") }
                                                ?: "spotify:track:${match.id}"
                                            if (!song.isLocalFile && song.videoId.isNotBlank()) {
                                                runCatching {
                                                    mapDao.upsert(
                                                        SpotifyTrackMapEntity(
                                                            spotifyTrackId = match.id,
                                                            videoId = song.videoId,
                                                            matchScore = 1f,
                                                            updatedAtMs = System.currentTimeMillis()
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (matchedUri != null) {
                                    uris.add(matchedUri)
                                } else {
                                    skippedCount++
                                }
                            }
                            uris.distinct()
                        }

                        if (resolvedUris.isEmpty()) {
                            _playlistSyncState.value = PlaylistSyncUiState(
                                isSyncing = false,
                                target = target,
                                resultMessage = "Tidak ada lagu yang cocok di Spotify.",
                                isError = true
                            )
                            return@launch
                        }

                        val existingId = if (!createNew) container.getSyncedSpotifyPlaylistId(playlist.playlist.id) else null
                        val skippedSuffix = if (skippedCount > 0) " ($skippedCount lagu tidak cocok)" else ""

                        var syncedCount = 0
                        var alreadyUpToDate = false
                        var updatedExisting = false

                        if (existingId != null) {
                            _playlistSyncState.update { it.copy(progressText = "Memeriksa playlist Spotify...") }
                            val remoteTracks = runCatching {
                                container.spotifyApiClient.getPlaylistTracks(existingId, limit = 100)
                            }.getOrNull()
                            if (remoteTracks != null) {
                                val existingTrackUris = remoteTracks.mapNotNull { t ->
                                    t.uri.takeIf { it.startsWith("spotify:track:") }
                                        ?: t.id.takeIf { it.isNotBlank() }?.let { "spotify:track:$it" }
                                }.toHashSet()
                                val missingUris = resolvedUris.filterNot { it in existingTrackUris }
                                if (missingUris.isEmpty()) {
                                    alreadyUpToDate = true
                                    updatedExisting = true
                                } else {
                                    _playlistSyncState.update { it.copy(progressText = "Menambahkan ${missingUris.size} lagu ke Spotify...") }
                                    container.spotifyApiClient.addTracksToPlaylist(existingId, missingUris)
                                    syncedCount = missingUris.size
                                    updatedExisting = true
                                }
                            }
                        }

                        if (!updatedExisting) {
                            _playlistSyncState.update { it.copy(progressText = "Membuat playlist baru di Spotify...") }
                            val created = container.spotifyApiClient.createPlaylist(name = playlist.playlist.name)
                            _playlistSyncState.update { it.copy(progressText = "Menambahkan ${resolvedUris.size} lagu ke Spotify...") }
                            container.spotifyApiClient.addTracksToPlaylist(created.id, resolvedUris)
                            container.setSyncedSpotifyPlaylistId(playlist.playlist.id, created.id)
                            syncedCount = resolvedUris.size
                        }

                        syncSpotifyLibrary(silent = true)
                        val msg = if (alreadyUpToDate) {
                            "Playlist sudah sinkron dengan Spotify.$skippedSuffix"
                        } else {
                            "Berhasil menyinkronkan $syncedCount lagu ke Spotify.$skippedSuffix"
                        }
                        _playlistSyncState.value = PlaylistSyncUiState(
                            isSyncing = false,
                            target = target,
                            resultMessage = msg,
                            isError = false
                        )
                    }
                }
            } catch (e: SpotifyAuthException) {
                val msg = when (e.statusCode) {
                    403 -> "Spotify menolak pembuatan playlist dari sesi web saat ini (403)."
                    401 -> "Sesi Spotify kedaluwarsa. Silakan hubungkan ulang akun Spotify."
                    429 -> "Terlalu banyak permintaan ke Spotify. Coba lagi sebentar."
                    else -> e.message.ifBlank { "Gagal menyinkronkan ke Spotify (${e.statusCode})." }
                }
                _playlistSyncState.value = PlaylistSyncUiState(
                    isSyncing = false,
                    target = target,
                    resultMessage = msg,
                    isError = true
                )
            } catch (e: Exception) {
                _playlistSyncState.value = PlaylistSyncUiState(
                    isSyncing = false,
                    target = target,
                    resultMessage = e.message?.takeIf { it.isNotBlank() }
                        ?: "Gagal menyinkronkan playlist ke ${target.label}.",
                    isError = true
                )
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            addSongToPlaylistInternal(playlistId, song)
        }
    }

    private suspend fun addSongToPlaylistInternal(playlistId: Long, song: Song) {
        val songDao = container.database.songDao()
        if (songDao.getById(song.videoId) == null) {
            songDao.upsert(SongEntity.fromSong(song))
        }
        val playlistDao = container.database.playlistDao()
        val nextPos = playlistDao.getMaxPosition(playlistId) + 1
        playlistDao.addSongToPlaylist(
            PlaylistSongCrossRef(playlistId = playlistId, videoId = song.videoId, position = nextPos)
        )
    }

    fun reorderLocalPlaylistSongs(playlistId: Long, orderedVideoIds: List<String>) {
        if (orderedVideoIds.isEmpty()) return
        viewModelScope.launch {
            container.database.playlistDao().updateSongPositions(playlistId, orderedVideoIds)
        }
    }

    fun toggleFavoriteLocalPlaylist(playlistId: Long, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            container.database.playlistDao().setFavorite(playlistId, !currentlyFavorite)
        }
    }

    fun toggleFavoriteAlbum(album: ArtistAlbum) {
        viewModelScope.launch {
            container.database.favoriteCollectionDao().toggleFavoriteAlbum(album)
        }
    }

    fun toggleFavoriteRemotePlaylist(playlist: RemotePlaylist, source: String = "YT_MUSIC") {
        viewModelScope.launch {
            container.database.favoriteCollectionDao().toggleFavoriteRemotePlaylist(playlist, source)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, videoId: String) {
        viewModelScope.launch {
            container.database.playlistDao().removeSongFromPlaylist(playlistId, videoId)
        }
    }

    // Lyrics & Sync Offset (`FR-4.2`, `FR-4.4`)
    fun loadLyricsForCurrentSong(forceRefresh: Boolean = false) {
        val song = playbackState.value.currentSong ?: return
        val currentState = _lyricsState.value
        if (!forceRefresh && currentState is LyricsUiState.Loaded && currentState.result.videoId == song.videoId) {
            return
        }
        if (!forceRefresh && currentState is LyricsUiState.Loading && currentState.videoId == song.videoId) {
            return
        }

        val actualDurSec = (playbackState.value.durationMs / 1000L).toInt().takeIf { it > 0 } ?: song.durationSeconds
        lyricsJob?.cancel()
        lyricsEnhanceJob?.cancel()
        _lyricsEnhancement.value = null
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading(song.videoId)
            val browseId = container.getRememberedLyricsBrowseId(song.videoId)
            val result = runCatching {
                container.lyricsRepository.getLyrics(
                    song = song,
                    knownLyricsBrowseId = browseId,
                    forceRefresh = forceRefresh,
                    actualDurationSeconds = actualDurSec
                )
            }.getOrNull()

            container.loadLyricsOffsetMs(song.videoId)

            if (result != null) {
                if (forceRefresh) {
                    container.lyricsEnhancer.invalidate(song.videoId)
                }
                _lyricsState.value = LyricsUiState.Loaded(result)
                launchLyricsEnhancement(song, result)
            } else {
                if (forceRefresh) {
                    container.lyricsEnhancer.invalidate(song.videoId)
                }
                val eligibility = LyricsQueryCleaner.checkAutoLyricsEligibility(song.title, song.artist)
                val message = if (!eligibility.eligible) {
                    "Lirik otomatis dimatikan (${eligibility.reason ?: "bukan penerbit asli"}). Gunakan Cari Manual jika ingin mencari lirik lagu aslinya."
                } else {
                    "Lirik terverifikasi tidak ditemukan untuk judul & artis ini. Coba muat ulang atau cari manual."
                }
                _lyricsState.value = LyricsUiState.NotFound(
                    videoId = song.videoId,
                    message = message
                )
            }
        }
    }

    fun searchLyricsManual(customTitle: String, customArtist: String) {
        val song = playbackState.value.currentSong ?: return
        val actualDurSec = (playbackState.value.durationMs / 1000L).toInt().takeIf { it > 0 } ?: song.durationSeconds
        lyricsJob?.cancel()
        lyricsEnhanceJob?.cancel()
        _lyricsEnhancement.value = null
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading(song.videoId)
            val result = runCatching {
                container.lyricsRepository.searchManual(
                    videoId = song.videoId,
                    customTitle = customTitle,
                    customArtist = customArtist,
                    durationSeconds = actualDurSec
                )
            }.getOrNull()

            container.loadLyricsOffsetMs(song.videoId)

            if (result != null) {
                container.lyricsEnhancer.invalidate(song.videoId)
                _lyricsState.value = LyricsUiState.Loaded(result)
                launchLyricsEnhancement(song, result)
            } else {
                _lyricsState.value = LyricsUiState.NotFound(
                    videoId = song.videoId,
                    message = "Tidak ada hasil untuk \"$customTitle\". Coba judul/artis lain."
                )
            }
        }
    }

    private fun launchLyricsEnhancement(song: Song, result: LyricsResult) {
        lyricsEnhanceJob?.cancel()
        val prefs = container.lyricsEnhancer.prefs.value
        val initial = container.lyricsEnhancer.buildInitialEnhancement(result, prefs)
        _lyricsEnhancement.value = initial
        if (!initial.isLoading) return

        lyricsEnhanceJob = viewModelScope.launch {
            val enhanced = runCatching {
                container.lyricsEnhancer.enhanceLyrics(song, result, container.lyricsEnhancer.prefs.value)
            }.getOrNull()
            if (enhanced != null && (_lyricsState.value as? LyricsUiState.Loaded)?.result?.videoId == result.videoId) {
                _lyricsEnhancement.value = enhanced
            } else {
                _lyricsEnhancement.update { cur -> cur?.copy(isLoading = false) }
            }
        }
    }

    fun toggleFurigana() {
        val next = container.lyricsEnhancer.updatePrefs { it.copy(showFurigana = !it.showFurigana) }
        refreshEnhancementForPrefs(next)
    }

    fun toggleRomaji() {
        val next = container.lyricsEnhancer.updatePrefs { it.copy(showRomaji = !it.showRomaji) }
        refreshEnhancementForPrefs(next)
    }

    fun toggleTranslationId() {
        val next = container.lyricsEnhancer.updatePrefs { it.copy(showTranslationId = !it.showTranslationId) }
        refreshEnhancementForPrefs(next)
    }

    fun cycleRomajiMode() {
        val next = container.lyricsEnhancer.updatePrefs { it.copy(romajiMode = it.romajiMode.next()) }
        refreshEnhancementForPrefs(next)
    }

    fun saveKanjiOverride(
        videoId: String,
        surface: String,
        readingHiragana: String,
        romaji: String?,
        isGlobal: Boolean
    ) {
        container.lyricsEnhancer.saveKanjiOverride(
            videoId = videoId,
            surface = surface,
            readingHiragana = readingHiragana,
            romaji = romaji,
            isGlobal = isGlobal
        )
        val loaded = (_lyricsState.value as? LyricsUiState.Loaded)?.result ?: return
        _lyricsEnhancement.value = container.lyricsEnhancer.reprocessLocally(
            lyrics = loaded,
            displayPrefs = container.lyricsEnhancer.prefs.value
        )
    }

    private fun refreshEnhancementForPrefs(prefs: LyricsDisplayPrefs) {
        val loaded = (_lyricsState.value as? LyricsUiState.Loaded)?.result ?: return
        val song = playbackState.value.currentSong ?: return
        val initial = container.lyricsEnhancer.buildInitialEnhancement(loaded, prefs)
        _lyricsEnhancement.value = initial
        if (initial.isLoading) {
            launchLyricsEnhancement(song, loaded)
        }
    }

    fun adjustLyricsOffset(videoId: String, deltaMs: Long) {
        viewModelScope.launch {
            val current = container.getLyricsOffsetMs(videoId)
            container.setLyricsOffsetMs(videoId, current + deltaMs)
        }
    }

    fun resetLyricsOffset(videoId: String) {
        viewModelScope.launch {
            container.setLyricsOffsetMs(videoId, 0L)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(container) as T
    }
}
