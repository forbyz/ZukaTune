package com.zukatune.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.R
import com.zukatune.app.data.db.LocalArtistRow
import com.zukatune.app.data.db.PlaylistWithSongs
import com.zukatune.app.data.innertube.VideoContentClassifier
import com.zukatune.app.data.local.DeviceAudioScanner
import com.zukatune.app.model.AccountSource
import com.zukatune.app.model.AccountSourceHierarchy
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.CommunityPlaylistItem
import com.zukatune.app.model.DeviceAudioFolder
import com.zukatune.app.model.HomeFeedData
import com.zukatune.app.model.HomeShelf
import com.zukatune.app.model.HomeShelfItem
import com.zukatune.app.model.HomeShelfLayout
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.SearchFilter
import com.zukatune.app.model.SearchQuerySuggestion
import com.zukatune.app.model.SearchSuggestionEntity
import com.zukatune.app.model.SearchSuggestionsResult
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyAlbum
import com.zukatune.app.model.SpotifyArtistItem
import com.zukatune.app.model.SpotifyHomeItem
import com.zukatune.app.model.SpotifyHomeSection
import com.zukatune.app.model.SpotifyPlaylist
import com.zukatune.app.model.SpotifyTrack
import com.zukatune.app.model.UnifiedSearchResult
import com.zukatune.app.ui.MainViewModel
import com.zukatune.app.ui.PlaylistSyncTarget
import com.zukatune.app.ui.PlaylistSyncUiState
import com.zukatune.app.ui.components.AccountAvatar
import com.zukatune.app.ui.components.AccountCardSliderSection
import com.zukatune.app.ui.components.AccountSettingsSheet
import com.zukatune.app.ui.components.AccountSourceSlider
import com.zukatune.app.ui.components.AddAccountPromptCard
import com.zukatune.app.ui.components.AddToPlaylistDialog
import com.zukatune.app.ui.components.AlbumCard
import com.zukatune.app.ui.components.AlbumTracksBottomSheet
import com.zukatune.app.ui.components.AppleMusicNavigationToolbar
import com.zukatune.app.ui.components.ArtistAvatar
import com.zukatune.app.ui.components.ArtistPickerSheet
import com.zukatune.app.ui.components.ConfirmDeleteDialog
import com.zukatune.app.ui.components.CoverArt
import com.zukatune.app.ui.components.CreatePlaylistDialog
import com.zukatune.app.ui.components.LocalTrackExtraActions
import com.zukatune.app.ui.components.MiniPlayerBar
import com.zukatune.app.ui.components.QueueRemovalUndoBanner
import com.zukatune.app.ui.components.SongActionSheet
import com.zukatune.app.ui.components.SongRow
import com.zukatune.app.ui.components.dispatchArtistNavigation
import com.zukatune.app.ui.components.formatBytes
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AmoledBlack
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.LocalFloatingBottomInset
import com.zukatune.app.ui.theme.LocalThemeSpec
import com.zukatune.app.ui.theme.PlayerLayout
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenPlayer: () -> Unit,
    onOpenArtist: (name: String, browseId: String?) -> Unit,
    onLaunchYtMusicLogin: (clearCookies: Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onLaunchSpotifyLogin: () -> Unit = {},
    onOpenRecap: () -> Unit = {}
) {
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val historySongs by viewModel.historySongs.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val frequentArtists by viewModel.frequentArtists.collectAsStateWithLifecycle()
    val likedArtists by viewModel.likedArtists.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteLocalPlaylists by viewModel.favoriteLocalPlaylists.collectAsStateWithLifecycle()
    val favoriteAlbums by viewModel.favoriteAlbums.collectAsStateWithLifecycle()
    val favoriteAlbumIds by viewModel.favoriteAlbumIds.collectAsStateWithLifecycle()
    val favoriteRemotePlaylists by viewModel.favoriteRemotePlaylists.collectAsStateWithLifecycle()
    val favoriteRemotePlaylistIds by viewModel.favoriteRemotePlaylistIds.collectAsStateWithLifecycle()
    val authSession by viewModel.authSession.collectAsStateWithLifecycle()
    val spotifySession by viewModel.spotifySession.collectAsStateWithLifecycle()
    val spotifyLoggedIn by viewModel.spotifyLoggedIn.collectAsStateWithLifecycle()
    val spotifyState by viewModel.spotifyState.collectAsStateWithLifecycle()
    val deviceAudioState by viewModel.deviceAudioState.collectAsStateWithLifecycle()
    val homeSource by viewModel.homeSource.collectAsStateWithLifecycle()
    val playlistSource by viewModel.playlistSource.collectAsStateWithLifecycle()
    val meAccountSource by viewModel.meAccountSource.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val authSessionExpired by viewModel.authSessionExpired.collectAsStateWithLifecycle()
    val ytHistorySyncEnabled by viewModel.ytHistorySyncEnabled.collectAsStateWithLifecycle()
    val notificationLyricsEnabled by viewModel.notificationLyricsEnabled.collectAsStateWithLifecycle()
    val preferOfficialAudio by viewModel.preferOfficialAudio.collectAsStateWithLifecycle()
    val avoidMusicVideos by viewModel.avoidMusicVideos.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val playerStyleConfig by viewModel.playerStyleConfig.collectAsStateWithLifecycle()
    val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
    val themeSpec = LocalThemeSpec.current
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val cachedSongs by viewModel.cachedSongs.collectAsStateWithLifecycle()
    val cachedIds by viewModel.cachedVideoIds.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingVideoIds.collectAsStateWithLifecycle()
    val cacheLimitMb by viewModel.audioCacheLimitMb.collectAsStateWithLifecycle()
    val effectiveCacheLimitMb by viewModel.effectiveAudioCacheLimitMb.collectAsStateWithLifecycle()
    val adaptiveCacheEnabled by viewModel.adaptiveCacheEnabled.collectAsStateWithLifecycle()
    val availableStorageBytes by viewModel.availableStorageBytes.collectAsStateWithLifecycle()
    val cacheUsageBytes by viewModel.audioCacheUsageBytes.collectAsStateWithLifecycle()
    val cacheMessage by viewModel.cacheMessage.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val activeAlbumState by viewModel.activeArtistAlbumState.collectAsStateWithLifecycle()
    val removableQueueIds by viewModel.removableQueueVideoIds.collectAsStateWithLifecycle()
    val lastRemovedQueueItem by viewModel.lastRemovedQueueItem.collectAsStateWithLifecycle()
    val playlistSyncState by viewModel.playlistSyncState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var playlistToSync by remember { mutableStateOf<PlaylistWithSongs?>(null) }
    var artistPickerCandidates by remember { mutableStateOf<List<ArtistRef>?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    var searchFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = homeState.searchQuery,
                selection = TextRange(homeState.searchQuery.length)
            )
        )
    }
    LaunchedEffect(homeState.searchQuery) {
        if (searchFieldValue.text != homeState.searchQuery) {
            searchFieldValue = TextFieldValue(
                text = homeState.searchQuery,
                selection = TextRange(homeState.searchQuery.length)
            )
        }
    }
    val activeSong = playbackState.currentSong
    val activeVideoId = activeSong?.videoId
    val isLoggedIn = authSession?.isLoggedIn == true
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshDeviceAudioFolders()
    }
    val requestAudioPermission: () -> Unit = {
        audioPermissionLauncher.launch(DeviceAudioScanner.requiredAudioPermission())
    }

    fun clearTopSearch() {
        if (homeState.searchQuery.isNotEmpty()) {
            viewModel.onSearchQueryChanged("")
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val openSongArtist: (Song) -> Unit = { song ->
        dispatchArtistNavigation(
            song = song,
            onNavigate = onOpenArtist,
            onPickMultiple = { artistPickerCandidates = it }
        )
    }

    androidx.compose.runtime.LaunchedEffect(showAccountSheet, selectedTab) {
        if (showAccountSheet || selectedTab == 2) viewModel.refreshCacheInfo()
        if (!showAccountSheet) viewModel.consumeCacheMessage()
    }

    androidx.compose.runtime.LaunchedEffect(homeSource, selectedTab, meAccountSource) {
        if (homeSource == AccountSource.SPOTIFY && spotifyLoggedIn) {
            viewModel.loadSpotifyHome(forceRefresh = false)
        }
        if (selectedTab == 2 || meAccountSource == AccountSource.LOCAL) {
            viewModel.refreshDeviceAudioFolders()
        }
    }

    androidx.compose.runtime.LaunchedEffect(downloadProgress?.done, downloadProgress?.finished) {
        if (downloadProgress != null) viewModel.refreshCacheInfo()
    }

    androidx.compose.runtime.LaunchedEffect(lastRemovedQueueItem) {
        if (lastRemovedQueueItem != null) {
            delay(4_500L)
            viewModel.dismissUndoRemoval()
        }
    }

    if (showAccountSheet) {
        AccountSettingsSheet(
            session = authSession,
            isSyncing = accountState.isSyncing,
            statusMessage = accountState.statusMessage,
            authSessionExpired = authSessionExpired,
            autoplayEnabled = autoplayEnabled,
            preferOfficialAudio = preferOfficialAudio,
            avoidMusicVideos = avoidMusicVideos,
            ytHistorySyncEnabled = ytHistorySyncEnabled,
            notificationLyricsEnabled = notificationLyricsEnabled,
            audioQuality = audioQuality,
            onDismiss = { showAccountSheet = false },
            onLoginWithWebView = onLaunchYtMusicLogin,
            onLoginWithManualCookie = viewModel::loginWithManualCookie,
            onSyncLibrary = { viewModel.syncYouTubeLibrary(silent = false) },
            onLogout = viewModel::logoutAccount,
            onToggleAutoplay = viewModel::setAutoplayEnabled,
            onTogglePreferOfficialAudio = viewModel::setPreferOfficialAudio,
            onToggleAvoidMusicVideos = viewModel::setAvoidMusicVideos,
            onToggleYtHistorySync = viewModel::setYtHistorySyncEnabled,
            onToggleNotificationLyrics = { enabled ->
                if (enabled) onRequestNotificationPermission()
                viewModel.setNotificationLyricsEnabled(enabled)
            },
            onSelectAudioQuality = viewModel::setAudioQuality,
            cacheLimitMb = cacheLimitMb,
            effectiveCacheLimitMb = effectiveCacheLimitMb,
            adaptiveCacheEnabled = adaptiveCacheEnabled,
            availableStorageBytes = availableStorageBytes,
            cacheUsageBytes = cacheUsageBytes,
            cacheLimitOptionsMb = viewModel.cacheLimitOptionsMb,
            cacheMessage = cacheMessage,
            onSelectCacheLimit = viewModel::setAudioCacheLimitMb,
            onToggleAdaptiveCache = viewModel::setAdaptiveCacheEnabled,
            onClearAudioCache = viewModel::clearAudioCache,
            onClearLyricsCache = viewModel::clearLyricsCache,
            spotifyLoggedIn = spotifyLoggedIn,
            spotifyDisplayName = spotifySession?.account?.displayName,
            onConnectSpotify = onLaunchSpotifyLogin,
            onLogoutSpotify = viewModel::logoutSpotify,
            playerStyleConfig = playerStyleConfig,
            onUpdatePlayerStyleConfig = viewModel::updatePlayerStyleConfig,
            themeConfig = themeConfig,
            onSelectThemePreset = viewModel::selectThemePreset,
            onUpdateThemeConfig = viewModel::updateThemeConfig
        )
    }

    songForPlaylistDialog?.let { song ->
        AddToPlaylistDialog(
            song = song,
            playlists = playlists,
            onDismiss = { songForPlaylistDialog = null },
            onSelectPlaylist = { playlistId -> viewModel.addSongToPlaylist(playlistId, song) },
            onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, initialSong = song) }
        )
    }

    artistPickerCandidates?.let { refs ->
        ArtistPickerSheet(
            artists = refs,
            onDismiss = { artistPickerCandidates = null },
            onSelectArtist = { ref ->
                viewModel.closeArtistAlbum()
                onOpenArtist(ref.name, ref.browseId)
            }
        )
    }

    val activeAlbum = activeAlbumState.album
    if (activeAlbum != null) {
        AlbumTracksBottomSheet(
            album = activeAlbum,
            songs = activeAlbumState.songs,
            isLoading = activeAlbumState.isLoading,
            activeVideoId = activeVideoId,
            likedIds = likedIds,
            cachedIds = cachedIds,
            downloadingIds = downloadingIds,
            onDismiss = viewModel::closeArtistAlbum,
            onPlayAll = { songs -> viewModel.playAlbumSongs(songs, 0, shuffle = false, album = activeAlbum) },
            onShuffleAll = { songs -> viewModel.playAlbumSongs(songs, 0, shuffle = true, album = activeAlbum) },
            onPlaySong = { songs, idx -> viewModel.playAlbumSongs(songs, idx, shuffle = false, album = activeAlbum) },
            onPlayNext = viewModel::playNext,
            onAddToQueue = viewModel::addToQueue,
            onToggleLike = viewModel::toggleLike,
            onAddToPlaylist = { songForPlaylistDialog = it },
            onDownloadAll = viewModel::downloadSongs,
            onDownloadSong = viewModel::downloadSong,
            onRemoveDownload = { song -> viewModel.removeDownloadedSong(song.videoId) },
            onOpenArtist = { song ->
                dispatchArtistNavigation(
                    song = song,
                    onNavigate = { targetName, targetBrowseId ->
                        viewModel.closeArtistAlbum()
                        onOpenArtist(targetName, targetBrowseId)
                    },
                    onPickMultiple = { artistPickerCandidates = it }
                )
            },
            isAlbumFavorite = activeAlbum.browseId in favoriteAlbumIds,
            onToggleAlbumFavorite = { viewModel.toggleFavoriteAlbum(activeAlbum) },
            isReordered = activeAlbumState.isReordered,
            onPlayAfterThis = viewModel::playAfterThis,
            onPlayCollectionAfterThis = { songs -> viewModel.playCollectionAfterThis(songs, activeAlbum) },
            onAddCollectionToQueue = { songs -> viewModel.addCollectionToQueue(songs, activeAlbum) },
            removableQueueIds = removableQueueIds,
            onRemoveFromQueue = { song -> viewModel.removeFromQueueByVideoId(song.videoId) },
            onReorderSongs = viewModel::reorderActiveAlbumSongs,
            onResetOrder = viewModel::resetActiveAlbumOrder
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name -> viewModel.createPlaylist(name) }
        )
    }

    playlistToSync?.let { targetRaw ->
        val freshTarget = playlists.firstOrNull { it.playlist.id == targetRaw.playlist.id } ?: targetRaw
        SyncLocalPlaylistDialog(
            playlist = freshTarget,
            syncState = playlistSyncState,
            ytConnected = isLoggedIn,
            ytAccountName = authSession?.account?.name,
            spotifyConnected = spotifyLoggedIn,
            spotifyAccountName = spotifySession?.account?.displayName,
            linkedYtmId = viewModel.getSyncedRemotePlaylistId(
                freshTarget.playlist.id,
                PlaylistSyncTarget.YOUTUBE_MUSIC
            ),
            linkedSpotifyId = viewModel.getSyncedRemotePlaylistId(
                freshTarget.playlist.id,
                PlaylistSyncTarget.SPOTIFY
            ),
            onSyncToTarget = { target, createNew ->
                viewModel.syncLocalPlaylist(freshTarget, target, createNew)
            },
            onDismiss = {
                if (!playlistSyncState.isSyncing) {
                    viewModel.clearPlaylistSyncState()
                    playlistToSync = null
                }
            }
        )
    }

    fun selectNavTab(index: Int) {
        val reselected = selectedTab == index
        selectedTab = index
        if (index != 1 || reselected) {
            selectedPlaylistId = null
        }
        viewModel.closeDeviceFolder()
        viewModel.closeRemotePlaylist()
        viewModel.closeSpotifyPlaylist()
        viewModel.closeSpotifyAlbum()
        clearTopSearch()
    }

    val safeTab = selectedTab.coerceIn(0, 2)
    val navTabTitles = remember { listOf("Beranda", "Playlist", "Saya") }

    BackHandler(
        enabled = homeState.searchQuery.isNotBlank() ||
            spotifyState.activeSpotifyPlaylist != null ||
            spotifyState.activeSpotifyAlbum != null ||
            accountState.activeRemotePlaylist != null ||
            deviceAudioState.activeFolder != null ||
            selectedPlaylistId != null
    ) {
        when {
            homeState.showSearchSuggestions && !homeState.unifiedSearch.isEmpty -> {
                viewModel.dismissSearchSuggestions()
                focusManager.clearFocus()
                keyboardController?.hide()
            }
            homeState.searchQuery.isNotBlank() -> clearTopSearch()
            spotifyState.activeSpotifyPlaylist != null -> viewModel.closeSpotifyPlaylist()
            spotifyState.activeSpotifyAlbum != null -> viewModel.closeSpotifyAlbum()
            accountState.activeRemotePlaylist != null -> viewModel.closeRemotePlaylist()
            deviceAudioState.activeFolder != null -> viewModel.closeDeviceFolder()
            selectedPlaylistId != null -> selectedPlaylistId = null
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideWindow = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 540.dp
        val railCompactLabels = maxHeight < 460.dp
        val layoutDirection = LocalLayoutDirection.current
        val useAppleFloatingDock = !isWideWindow && (
            themeSpec.isLiquidGlass ||
                (playerStyleConfig.layout == PlayerLayout.APPLE_MUSIC &&
                    !themeSpec.isBatterySaver &&
                    !themeSpec.isMinimalInstant)
            )
        val hazeState = remember { HazeState() }
        val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val floatingBottomReserve = if (useAppleFloatingDock) {
            navBarsBottom + if (playbackState.currentSong != null) 156.dp else 86.dp
        } else {
            0.dp
        }

        CompositionLocalProvider(LocalFloatingBottomInset provides floatingBottomReserve) {
            Scaffold(
                containerColor = AmoledBlack,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                bottomBar = {
                    if (!useAppleFloatingDock) {
                        if (!isWideWindow) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                lastRemovedQueueItem?.let { removed ->
                                    QueueRemovalUndoBanner(
                                        removedTitle = removed.song.title,
                                        onUndo = viewModel::undoRemoveFromQueue,
                                        onDismiss = viewModel::dismissUndoRemoval
                                    )
                                }
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenPlayer = onOpenPlayer,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onSkipPrevious = viewModel::skipPrevious
                                )
                                if (themeSpec.trueOledBlack) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(thickness = 1.dp, color = DividerSubtle)
                                        NavigationBar(
                                            containerColor = AmoledBlack,
                                            tonalElevation = 0.dp,
                                            windowInsets = NavigationBarDefaults.windowInsets
                                        ) {
                                            navTabTitles.forEachIndexed { idx, title ->
                                                NavigationBarItem(
                                                    selected = safeTab == idx,
                                                    onClick = { selectNavTab(idx) },
                                                    icon = { HomeNavTabIcon(index = idx, contentDescription = title) },
                                                    label = { Text(title) }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    NavigationBar(
                                        containerColor = SurfaceDark,
                                        tonalElevation = 0.dp,
                                        windowInsets = NavigationBarDefaults.windowInsets
                                    ) {
                                        navTabTitles.forEachIndexed { idx, title ->
                                            NavigationBarItem(
                                                selected = safeTab == idx,
                                                onClick = { selectNavTab(idx) },
                                                icon = { HomeNavTabIcon(index = idx, contentDescription = title) },
                                                label = { Text(title) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                lastRemovedQueueItem?.let { removed ->
                                    QueueRemovalUndoBanner(
                                        removedTitle = removed.song.title,
                                        onUndo = viewModel::undoRemoveFromQueue,
                                        onDismiss = viewModel::dismissUndoRemoval
                                    )
                                }
                                if (playbackState.currentSong != null) {
                                    Surface(color = if (themeSpec.isLiquidGlass) Color.Transparent else SurfaceDark) {
                                        MiniPlayerBar(
                                            playbackState = playbackState,
                                            onOpenPlayer = onOpenPlayer,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onSkipNext = viewModel::skipNext,
                                            onSkipPrevious = viewModel::skipPrevious,
                                            modifier = Modifier
                                                .navigationBarsPadding()
                                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = innerPadding.calculateTopPadding(),
                                start = innerPadding.calculateStartPadding(layoutDirection),
                                end = innerPadding.calculateEndPadding(layoutDirection),
                                bottom = if (useAppleFloatingDock) 0.dp else innerPadding.calculateBottomPadding()
                            )
                            .consumeWindowInsets(innerPadding)
                            .then(if (useAppleFloatingDock) Modifier.hazeSource(hazeState) else Modifier)
                            .imePadding()
                    ) {
                if (isWideWindow) {
                    NavigationRail(
                        containerColor = if (themeSpec.trueOledBlack) AmoledBlack else SurfaceDark,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        navTabTitles.forEachIndexed { idx, title ->
                            NavigationRailItem(
                                selected = safeTab == idx,
                                onClick = { selectNavTab(idx) },
                                icon = { HomeNavTabIcon(index = idx, contentDescription = title) },
                                label = { Text(title) },
                                alwaysShowLabel = !railCompactLabels
                            )
                        }
                    }
                    if (themeSpec.trueOledBlack) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(DividerSubtle)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Top Brand + Account Avatar / Settings + Search Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp,
                                vertical = if (isCompactHeight) 4.dp else 10.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(R.drawable.ic_app_logo),
                                    contentDescription = "Logo ZukaTune",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(if (isCompactHeight) 24.dp else 30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "ZukaTune",
                                        style = if (isCompactHeight) {
                                            MaterialTheme.typography.titleMedium
                                        } else {
                                            MaterialTheme.typography.titleLarge
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    val accountName = authSession?.account?.name
                                    if (isLoggedIn && !accountName.isNullOrBlank()) {
                                        Text(
                                            text = "YT Music · $accountName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AccentCoral,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Connected account quick indicator (tap opens Settings)
                                if (isLoggedIn) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = SurfaceElevated,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { selectNavTab(2) }
                                    ) {
                                        AccountAvatar(
                                            avatarUrl = authSession?.account?.avatarUrl.orEmpty(),
                                            isLoggedIn = true,
                                            sizeDp = 30,
                                            modifier = Modifier.padding(3.dp)
                                        )
                                    }
                                }

                                // Top-right Settings gear button
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = SurfaceElevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { showAccountSheet = true }
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_settings),
                                            contentDescription = "Pengaturan",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(if (isCompactHeight) 4.dp else 8.dp))
                        OutlinedTextField(
                            value = searchFieldValue,
                            onValueChange = { next ->
                                searchFieldValue = next
                                if (next.text != homeState.searchQuery) {
                                    viewModel.onSearchQueryChanged(next.text)
                                }
                            },
                            placeholder = { Text("Cari lagu, artis, album, atau EP...", color = TextSecondary) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                            trailingIcon = {
                                if (homeState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", tint = TextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    viewModel.submitSearchQuery()
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceElevated,
                                unfocusedContainerColor = SurfaceDark,
                                focusedBorderColor = AccentCoral,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = AccentCoral
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused && homeState.searchQuery.isNotBlank()) {
                                        viewModel.onSearchFieldFocused()
                                    }
                                }
                        )
                    }

            // Peringatan ramah sesi akun Google berakhir
            if (isLoggedIn && authSessionExpired) {
                Surface(
                    color = AccentCoral.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sesi akun Google berakhir. Masuk kembali agar riwayat & favorit tetap tersinkron.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onLaunchYtMusicLogin(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Masuk Kembali", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Status unduhan
            downloadProgress?.let { dp ->
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (dp.finished) {
                                        "Unduhan selesai: ${dp.done} berhasil" +
                                            if (dp.failed > 0) ", ${dp.failed} gagal" else ""
                                    } else {
                                        "Mengunduh ${dp.done + dp.failed + 1}/${dp.total}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!dp.finished && dp.currentTitle != null) {
                                    Text(
                                        text = "${dp.currentTitle} · ${dp.currentPercent}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (dp.finished) viewModel.dismissDownloadStatus() else viewModel.cancelDownloads()
                                }
                            ) {
                                Text(if (dp.finished) "Tutup" else "Batal", color = AccentCoral)
                            }
                        }
                        if (!dp.finished) {
                            Spacer(Modifier.height(6.dp))
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { if (dp.total == 0) 0f else (dp.done + dp.failed + dp.currentPercent / 100f) / dp.total },
                                color = AccentCoral,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Content Area
            if (homeState.searchQuery.isNotBlank() && homeState.showSearchSuggestions) {
                SearchSuggestionsContent(
                    query = homeState.searchQuery,
                    isLoading = homeState.isLoadingSuggestions,
                    suggestions = homeState.searchSuggestions,
                    activeVideoId = activeVideoId,
                    onSelectQuery = { suggestedQuery ->
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        viewModel.submitSearchQuery(suggestedQuery)
                    },
                    onFillQuery = { suggestedQuery ->
                        viewModel.fillSearchSuggestion(suggestedQuery)
                    },
                    onRemoveLocalHistory = viewModel::removeRecentSearch,
                    onOpenArtist = { artist ->
                        viewModel.recordSearchInteraction(artist.name)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onOpenArtist(artist.name, artist.browseId)
                    },
                    onPlaySong = { song ->
                        viewModel.recordSearchInteraction(song.title)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        viewModel.playSongNonPlaylist(song)
                    },
                    onOpenAlbum = { album ->
                        viewModel.recordSearchInteraction(album.title)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        viewModel.openArtistAlbum(album)
                    },
                    onSubmitCurrentQuery = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        viewModel.submitSearchQuery()
                    }
                )
            } else if (homeState.searchQuery.isNotBlank()) {
                SearchResultsContent(
                    query = homeState.searchQuery,
                    isSearching = homeState.isSearching,
                    unifiedResult = homeState.unifiedSearch,
                    selectedFilter = homeState.selectedSearchFilter,
                    error = homeState.searchError,
                    activeVideoId = activeVideoId,
                    likedIds = likedIds,
                    cachedIds = cachedIds,
                    downloadingIds = downloadingIds,
                    removableQueueIds = removableQueueIds,
                    onSelectFilter = viewModel::onSearchFilterSelected,
                    onOpenArtistSummary = { artist ->
                        keyboardController?.hide()
                        onOpenArtist(artist.name, artist.browseId)
                    },
                    onOpenAlbum = { album ->
                        keyboardController?.hide()
                        viewModel.openArtistAlbum(album)
                    },
                    onPlaySong = { song ->
                        keyboardController?.hide()
                        viewModel.playSongNonPlaylist(song)
                    },
                    onPlayAfterThis = viewModel::playAfterThis,
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                    onToggleLike = viewModel::toggleLike,
                    onAddToPlaylist = { songForPlaylistDialog = it },
                    onDownloadSong = viewModel::downloadSong,
                    onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                    onOpenArtist = openSongArtist,
                    onRetry = viewModel::triggerImmediateSearch
                )
            } else {
                val activeRemote = accountState.activeRemotePlaylist
                val activeLocal = selectedPlaylistId?.let { id ->
                    playlists.firstOrNull { it.playlist.id == id }
                }
                val activeDeviceFolder = deviceAudioState.activeFolder
                val activeSpPlaylist = spotifyState.activeSpotifyPlaylist
                val activeSpAlbum = spotifyState.activeSpotifyAlbum
                when {
                    activeSpPlaylist != null -> {
                        SpotifyCollectionDetailContent(
                            title = activeSpPlaylist.title,
                            subtitle = activeSpPlaylist.ownerName.ifBlank { "Playlist Spotify" },
                            artworkUrl = activeSpPlaylist.thumbnailUrl,
                            tracks = spotifyState.activeSpotifyPlaylistTracks,
                            isLoading = spotifyState.isLoadingSpotifyPlaylist,
                            resolvingTrackId = spotifyState.resolvingTrackId,
                            activeSong = activeSong,
                            onBack = viewModel::closeSpotifyPlaylist,
                            onPlayAll = {
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyPlaylistTracks,
                                    startIndex = 0,
                                    isAlbum = false,
                                    shuffle = false
                                )
                            },
                            onShuffleAll = {
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyPlaylistTracks,
                                    startIndex = 0,
                                    isAlbum = false,
                                    shuffle = true
                                )
                            },
                            onPlayTrack = { idx ->
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyPlaylistTracks,
                                    startIndex = idx,
                                    isAlbum = false,
                                    shuffle = false
                                )
                            },
                            onPlayTrackAfterThis = viewModel::playSpotifyTrackAfterThis,
                            onAddTrackToQueue = viewModel::addSpotifyTrackToQueue,
                            onStartTrackRadio = viewModel::startSpotifyTrackRadio,
                            onAddTrackToPlaylist = { track ->
                                viewModel.resolveSpotifyTrackForAction(track) { resolved ->
                                    songForPlaylistDialog = resolved
                                }
                            },
                            onDownloadTrack = viewModel::downloadSpotifyTrack
                        )
                    }

                    activeSpAlbum != null -> {
                        val sub = listOfNotNull(
                            activeSpAlbum.artistName.takeIf { it.isNotBlank() },
                            activeSpAlbum.year.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { "Album Spotify" }
                        SpotifyCollectionDetailContent(
                            title = activeSpAlbum.title,
                            subtitle = sub,
                            artworkUrl = activeSpAlbum.thumbnailUrl,
                            tracks = spotifyState.activeSpotifyAlbumTracks,
                            isLoading = spotifyState.isLoadingSpotifyAlbum,
                            resolvingTrackId = spotifyState.resolvingTrackId,
                            activeSong = activeSong,
                            onBack = viewModel::closeSpotifyAlbum,
                            onPlayAll = {
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyAlbumTracks,
                                    startIndex = 0,
                                    isAlbum = true,
                                    shuffle = false
                                )
                            },
                            onShuffleAll = {
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyAlbumTracks,
                                    startIndex = 0,
                                    isAlbum = true,
                                    shuffle = true
                                )
                            },
                            onPlayTrack = { idx ->
                                viewModel.playSpotifyTracks(
                                    tracks = spotifyState.activeSpotifyAlbumTracks,
                                    startIndex = idx,
                                    isAlbum = true,
                                    shuffle = false
                                )
                            },
                            onPlayTrackAfterThis = viewModel::playSpotifyTrackAfterThis,
                            onAddTrackToQueue = viewModel::addSpotifyTrackToQueue,
                            onStartTrackRadio = viewModel::startSpotifyTrackRadio,
                            onAddTrackToPlaylist = { track ->
                                viewModel.resolveSpotifyTrackForAction(track) { resolved ->
                                    songForPlaylistDialog = resolved
                                }
                            },
                            onDownloadTrack = viewModel::downloadSpotifyTrack
                        )
                    }

                    activeDeviceFolder != null -> {
                        DeviceFolderDetailContent(
                            folder = activeDeviceFolder,
                            songs = deviceAudioState.activeFolderSongs,
                            isReordered = deviceAudioState.isReordered,
                            activeVideoId = activeVideoId,
                            likedIds = likedIds,
                            removableQueueIds = removableQueueIds,
                            onBack = viewModel::closeDeviceFolder,
                            onPlayAll = { ordered ->
                                viewModel.playDeviceFolder(ordered, startIndex = 0, shuffle = false)
                            },
                            onShuffleAll = { ordered ->
                                viewModel.playDeviceFolder(ordered, startIndex = 0, shuffle = true)
                            },
                            onPlayCollectionAfterThis = viewModel::playDeviceFolderAfterThis,
                            onAddCollectionToQueue = viewModel::addDeviceFolderToQueue,
                            onReorderSongs = viewModel::reorderActiveDeviceFolder,
                            onResetOrder = viewModel::resetActiveDeviceFolderOrder,
                            onPlaySong = { list, idx -> viewModel.playDeviceFolder(list, idx, shuffle = false) },
                            onPlayAfterThis = viewModel::playAfterThis,
                            onPlayNext = viewModel::playNext,
                            onAddToQueue = viewModel::addToQueue,
                            onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                            onToggleLike = viewModel::toggleLike,
                            onAddToPlaylist = { songForPlaylistDialog = it },
                            onOpenArtist = openSongArtist
                        )
                    }

                    activeRemote != null -> {
                        RemotePlaylistDetailContent(
                            playlist = activeRemote,
                            songs = accountState.activeRemotePlaylistSongs,
                            isLoading = accountState.isLoadingRemotePlaylist,
                            isFavorite = activeRemote.browseId in favoriteRemotePlaylistIds,
                            isReordered = accountState.isRemotePlaylistReordered,
                            activeVideoId = activeVideoId,
                            likedIds = likedIds,
                            cachedIds = cachedIds,
                            downloadingIds = downloadingIds,
                            removableQueueIds = removableQueueIds,
                            onBack = viewModel::closeRemotePlaylist,
                            onToggleFavorite = { viewModel.toggleFavoriteRemotePlaylist(activeRemote, "YT_MUSIC") },
                            onPlayAll = {
                                viewModel.playPlaylist(
                                    accountState.activeRemotePlaylistSongs,
                                    0,
                                    sourcePlaylistId = activeRemote.browseId
                                )
                            },
                            onPlayCollectionAfterThis = {
                                viewModel.playCollectionAfterThis(accountState.activeRemotePlaylistSongs)
                            },
                            onAddCollectionToQueue = {
                                viewModel.addCollectionToQueue(accountState.activeRemotePlaylistSongs)
                            },
                            onDownloadAll = {
                                viewModel.downloadSongs(accountState.activeRemotePlaylistSongs)
                            },
                            onReorderSongs = viewModel::reorderActiveRemotePlaylistSongs,
                            onResetOrder = viewModel::resetActiveRemotePlaylistOrder,
                            onPlaySong = { list, idx ->
                                viewModel.playPlaylist(list, idx, sourcePlaylistId = activeRemote.browseId)
                            },
                            onPlayAfterThis = viewModel::playAfterThis,
                            onPlayNext = viewModel::playNext,
                            onAddToQueue = viewModel::addToQueue,
                            onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                            onToggleLike = viewModel::toggleLike,
                            onAddToPlaylist = { songForPlaylistDialog = it },
                            onDownloadSong = viewModel::downloadSong,
                            onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                            onOpenArtist = openSongArtist
                        )
                    }

                    activeLocal != null -> {
                        PlaylistDetailContent(
                            playlist = activeLocal,
                            activeVideoId = activeVideoId,
                            likedIds = likedIds,
                            cachedIds = cachedIds,
                            downloadingIds = downloadingIds,
                            removableQueueIds = removableQueueIds,
                            onBack = { selectedPlaylistId = null },
                            onToggleFavorite = {
                                viewModel.toggleFavoriteLocalPlaylist(
                                    activeLocal.playlist.id,
                                    activeLocal.playlist.isFavorite
                                )
                            },
                            onPlayAll = { orderedSongs ->
                                viewModel.playPlaylist(orderedSongs, 0)
                            },
                            onPlayCollectionAfterThis = { orderedSongs ->
                                viewModel.playCollectionAfterThis(orderedSongs)
                            },
                            onAddCollectionToQueue = { orderedSongs ->
                                viewModel.addCollectionToQueue(orderedSongs)
                            },
                            onDownloadAll = { orderedSongs ->
                                viewModel.downloadSongs(orderedSongs)
                            },
                            onPlaySong = { songs, idx -> viewModel.playPlaylist(songs, idx) },
                            onPlayAfterThis = viewModel::playAfterThis,
                            onPlayNext = viewModel::playNext,
                            onAddToQueue = viewModel::addToQueue,
                            onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                            onToggleLike = viewModel::toggleLike,
                            onAddToPlaylist = { songForPlaylistDialog = it },
                            onDownloadSong = viewModel::downloadSong,
                            onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                            onOpenArtist = openSongArtist,
                            onRemoveSong = { videoId ->
                                viewModel.removeSongFromPlaylist(activeLocal.playlist.id, videoId)
                            },
                            onReorderPersisted = { orderedIds ->
                                viewModel.reorderLocalPlaylistSongs(activeLocal.playlist.id, orderedIds)
                            },
                            onSyncPlaylist = {
                                viewModel.clearPlaylistSyncState()
                                playlistToSync = activeLocal
                            }
                        )
                    }

                    else -> {
                        when (safeTab) {
                            0 -> Column(Modifier.fillMaxSize()) {
                                AccountSourceSlider(
                                    selectedSource = homeSource,
                                    ytLoggedIn = isLoggedIn,
                                    spotifyLoggedIn = spotifyLoggedIn,
                                    onSelectSource = viewModel::setHomeSource,
                                    includeLocal = false,
                                    allowGuestYtMusic = true
                                )
                                val homeMissingTarget = remember(isLoggedIn, spotifyLoggedIn) {
                                    AccountSourceHierarchy.resolveSlides(
                                        ytLoggedIn = isLoggedIn,
                                        spotifyLoggedIn = spotifyLoggedIn,
                                        includeLocal = false,
                                        allowGuestYtMusic = true
                                    )
                                        .firstOrNull { it.source == AccountSource.ADD_ACCOUNT }
                                        ?.missingTarget
                                }
                                when (homeSource) {
                                    AccountSource.YT_MUSIC, AccountSource.LOCAL -> HomeFeedContent(
                                        historySongs = historySongs,
                                        showYtHistoryTag = isLoggedIn && accountState.ytHistorySongs.isNotEmpty(),
                                        homeFeed = homeState.homeFeed,
                                        quickPicksFallback = homeState.quickPicks,
                                        avoidMusicVideos = avoidMusicVideos,
                                        isLoadingHome = homeState.isLoadingHome,
                                        isLoadingMoreHome = homeState.isLoadingMoreHome,
                                        homeError = homeState.homeError,
                                        frequentArtists = frequentArtists,
                                        likedArtists = likedArtists,
                                        favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
                                        activeVideoId = activeVideoId,
                                        likedIds = likedIds,
                                        cachedIds = cachedIds,
                                        downloadingIds = downloadingIds,
                                        removableQueueIds = removableQueueIds,
                                        onPlaySong = { song -> viewModel.playSongNonPlaylist(song) },
                                        onPlayAllSongs = { list -> viewModel.playPlaylist(list, 0) },
                                        onPlayAfterThis = viewModel::playAfterThis,
                                        onPlayNext = viewModel::playNext,
                                        onAddToQueue = viewModel::addToQueue,
                                        onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                                        onToggleLike = viewModel::toggleLike,
                                        onAddToPlaylist = { songForPlaylistDialog = it },
                                        onDownloadSong = viewModel::downloadSong,
                                        onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                                        onOpenArtist = openSongArtist,
                                        onOpenArtistById = { name, browseId ->
                                            keyboardController?.hide()
                                            onOpenArtist(name, browseId)
                                        },
                                        onOpenAlbum = viewModel::openArtistAlbum,
                                        onOpenCommunityPlaylist = { item ->
                                            viewModel.openRemotePlaylist(item.toRemotePlaylist())
                                        },
                                        onToggleFavoriteRemotePlaylist = { rp ->
                                            viewModel.toggleFavoriteRemotePlaylist(rp, "YT_MUSIC")
                                        },
                                        onRefreshHome = viewModel::loadHomeQuickPicks,
                                        onLoadMoreHome = viewModel::loadMoreHomeFeed
                                    )

                                    AccountSource.SPOTIFY -> SpotifyHomeFeedContent(
                                        spotifyState = spotifyState,
                                        activeSong = activeSong,
                                        onRefreshSpotifyHome = { viewModel.loadSpotifyHome(forceRefresh = true) },
                                        onPlayTracks = { tracks, idx, isAlbum, shuffle ->
                                            viewModel.playSpotifyTracks(
                                                tracks = tracks,
                                                startIndex = idx,
                                                isAlbum = isAlbum,
                                                shuffle = shuffle
                                            )
                                        },
                                        onPlayTrackAfterThis = viewModel::playSpotifyTrackAfterThis,
                                        onAddTrackToQueue = viewModel::addSpotifyTrackToQueue,
                                        onStartTrackRadio = viewModel::startSpotifyTrackRadio,
                                        onAddTrackToPlaylist = { track ->
                                            viewModel.resolveSpotifyTrackForAction(track) { resolved ->
                                                songForPlaylistDialog = resolved
                                            }
                                        },
                                        onDownloadTrack = viewModel::downloadSpotifyTrack,
                                        onOpenPlaylist = viewModel::openSpotifyPlaylist,
                                        onOpenAlbum = viewModel::openSpotifyAlbum,
                                        onOpenArtist = { artistName ->
                                            keyboardController?.hide()
                                            onOpenArtist(artistName, null)
                                        }
                                    )

                                    AccountSource.ADD_ACCOUNT -> Box(
                                        Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AddAccountPromptCard(
                                            missingTarget = homeMissingTarget,
                                            ytLoggedIn = isLoggedIn,
                                            spotifyLoggedIn = spotifyLoggedIn,
                                            onConnectYtMusic = { onLaunchYtMusicLogin(false) },
                                            onConnectSpotify = onLaunchSpotifyLogin
                                        )
                                    }
                                }
                            }

                            1 -> PlaylistsTabContent(
                                selectedSource = playlistSource,
                                ytLoggedIn = isLoggedIn,
                                spotifyLoggedIn = spotifyLoggedIn,
                                isYtSyncing = accountState.isSyncing,
                                isSpotifySyncing = spotifyState.isSyncing,
                                localPlaylists = playlists,
                                ytPlaylists = accountState.ytPlaylists,
                                spotifyPlaylists = spotifyState.playlists,
                                deviceAudioState = deviceAudioState,
                                localLikedSongs = likedSongs,
                                ytLikedSongs = accountState.ytLikedSongs,
                                spotifyLikedTracks = spotifyState.likedTracks,
                                localFavoriteAlbums = favoriteAlbums,
                                ytLikedAlbums = accountState.ytLikedAlbums,
                                spotifySavedAlbums = spotifyState.savedAlbums,
                                localFavoritePlaylists = favoriteLocalPlaylists,
                                remoteFavoritePlaylists = favoriteRemotePlaylists,
                                favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
                                resolvingSpotifyTrackId = spotifyState.resolvingTrackId,
                                activeSong = activeSong,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                cachedIds = cachedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onSelectSource = viewModel::setPlaylistSource,
                                onConnectYtMusic = { onLaunchYtMusicLogin(false) },
                                onConnectSpotify = onLaunchSpotifyLogin,
                                onSelectLocalPlaylist = { selectedPlaylistId = it },
                                onToggleFavoriteLocalPlaylist = viewModel::toggleFavoriteLocalPlaylist,
                                onDeleteLocalPlaylist = viewModel::deletePlaylist,
                                onCreateLocalPlaylist = { showCreatePlaylistDialog = true },
                                onSelectRemotePlaylist = viewModel::openRemotePlaylist,
                                onSelectSpotifyPlaylist = viewModel::openSpotifyPlaylist,
                                onToggleFavoriteRemotePlaylist = { rp ->
                                    viewModel.toggleFavoriteRemotePlaylist(rp, "YT_MUSIC")
                                },
                                onOpenAlbum = viewModel::openArtistAlbum,
                                onOpenSpotifyAlbum = viewModel::openSpotifyAlbum,
                                onRequestAudioPermission = requestAudioPermission,
                                onRefreshDeviceFolders = viewModel::refreshDeviceAudioFolders,
                                onOpenDeviceFolder = viewModel::openDeviceFolder,
                                onPlayAllSongs = { list -> viewModel.playPlaylist(list, 0) },
                                onPlaySong = { list, idx -> viewModel.playPlaylist(list, idx) },
                                onPlaySpotifyTracks = { tracks, idx, shuffle ->
                                    viewModel.playSpotifyTracks(
                                        tracks = tracks,
                                        startIndex = idx,
                                        isAlbum = false,
                                        shuffle = shuffle
                                    )
                                },
                                onPlaySpotifyTrackAfterThis = viewModel::playSpotifyTrackAfterThis,
                                onAddSpotifyTrackToQueue = viewModel::addSpotifyTrackToQueue,
                                onStartSpotifyTrackRadio = viewModel::startSpotifyTrackRadio,
                                onAddSpotifyTrackToPlaylist = { track ->
                                    viewModel.resolveSpotifyTrackForAction(track) { resolved ->
                                        songForPlaylistDialog = resolved
                                    }
                                },
                                onDownloadSpotifyTrack = viewModel::downloadSpotifyTrack,
                                onPlayAfterThis = viewModel::playAfterThis,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = { songForPlaylistDialog = it },
                                onDownloadSong = viewModel::downloadSong,
                                onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                                onOpenArtist = openSongArtist,
                                onSyncYtPlaylists = { viewModel.syncYouTubeLibrary(silent = false) },
                                onSyncSpotifyPlaylists = { viewModel.syncSpotifyLibrary(silent = false) }
                            )

                            else -> MeTabContent(
                                selectedSource = meAccountSource,
                                onSelectSource = viewModel::setMeAccountSource,
                                ytSession = authSession,
                                isYtSyncing = accountState.isSyncing,
                                ytStatusMessage = accountState.statusMessage,
                                ytExpired = authSessionExpired,
                                onConnectYtMusic = { onLaunchYtMusicLogin(false) },
                                onSyncYtMusic = { viewModel.syncYouTubeLibrary(silent = false) },
                                onLogoutYtMusic = viewModel::logoutAccount,
                                spotifyLoggedIn = spotifyLoggedIn,
                                spotifyDisplayName = spotifySession?.account?.displayName,
                                spotifyEmailOrHandle = spotifySession?.account?.email?.takeIf { it.isNotBlank() },
                                spotifyAvatarUrl = spotifySession?.account?.avatarUrl,
                                isSpotifySyncing = spotifyState.isSyncing,
                                spotifyStatusMessage = spotifyState.statusMessage,
                                onConnectSpotify = onLaunchSpotifyLogin,
                                onSyncSpotify = { viewModel.syncSpotifyLibrary(silent = false) },
                                onLogoutSpotify = viewModel::logoutSpotify,
                                localFavCount = likedSongs.size,
                                localPlaylistCount = playlists.size,
                                deviceFolderCount = deviceAudioState.folders.size,
                                deviceAudioCount = deviceAudioState.totalSongs,
                                offlineSongs = cachedSongs,
                                localPlaylists = playlists,
                                deviceAudioState = deviceAudioState,
                                usageBytes = cacheUsageBytes,
                                limitMb = effectiveCacheLimitMb,
                                adaptiveCacheEnabled = adaptiveCacheEnabled,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onOpenRecap = onOpenRecap,
                                onRequestAudioPermission = requestAudioPermission,
                                onRefreshDeviceFolders = viewModel::refreshDeviceAudioFolders,
                                onOpenDeviceFolder = viewModel::openDeviceFolder,
                                onCreateLocalPlaylist = { showCreatePlaylistDialog = true },
                                onSelectLocalPlaylist = { selectedPlaylistId = it },
                                onToggleFavoriteLocalPlaylist = viewModel::toggleFavoriteLocalPlaylist,
                                onDeleteLocalPlaylist = viewModel::deletePlaylist,
                                onSyncLocalPlaylist = { item ->
                                    viewModel.clearPlaylistSyncState()
                                    playlistToSync = item
                                },
                                onPlayAllOffline = { list -> viewModel.playPlaylist(list, 0) },
                                onPlayOfflineSong = { list, idx -> viewModel.playPlaylist(list, idx) },
                                onPlayAfterThis = viewModel::playAfterThis,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = { songForPlaylistDialog = it },
                                onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                                onOpenArtist = openSongArtist
                            )
                        }
                    }
                }
            }
                }
            }
                    if (useAppleFloatingDock) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        ) {
                            lastRemovedQueueItem?.let { removed ->
                                QueueRemovalUndoBanner(
                                    removedTitle = removed.song.title,
                                    onUndo = viewModel::undoRemoveFromQueue,
                                    onDismiss = viewModel::dismissUndoRemoval
                                )
                            }
                            MiniPlayerBar(
                                playbackState = playbackState,
                                onOpenPlayer = onOpenPlayer,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onSkipPrevious = viewModel::skipPrevious,
                                hazeState = hazeState,
                                useAppleGlassStyle = true
                            )
                            Spacer(Modifier.height(2.dp))
                            AppleMusicNavigationToolbar(
                                titles = navTabTitles,
                                selectedIndex = safeTab,
                                pureBlack = themeSpec.trueOledBlack,
                                animationsEnabled = themeSpec.enableAnimations,
                                hazeState = hazeState,
                                isSearchActive = homeState.searchQuery.isNotBlank() || homeState.showSearchSuggestions,
                                onSelectTab = ::selectNavTab,
                                onSearchClick = {
                                    selectedTab = 0
                                    selectedPlaylistId = null
                                    viewModel.closeDeviceFolder()
                                    viewModel.closeRemotePlaylist()
                                    viewModel.closeSpotifyPlaylist()
                                    viewModel.closeSpotifyAlbum()
                                    runCatching { searchFocusRequester.requestFocus() }
                                    keyboardController?.show()
                                },
                                tabIcon = { idx, desc ->
                                    HomeNavTabIcon(index = idx, contentDescription = desc)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeNavTabIcon(
    index: Int,
    contentDescription: String
) {
    when (index) {
        0 -> Icon(Icons.Default.Home, contentDescription = contentDescription)
        1 -> Icon(
            painter = painterResource(R.drawable.ic_library_music),
            contentDescription = contentDescription
        )
        else -> Icon(Icons.Default.Person, contentDescription = contentDescription)
    }
}

@Composable
private fun SearchSuggestionsContent(
    query: String,
    isLoading: Boolean,
    suggestions: SearchSuggestionsResult,
    activeVideoId: String?,
    onSelectQuery: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onRemoveLocalHistory: (String) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onPlaySong: (Song) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onSubmitCurrentQuery: () -> Unit
) {
    val trimmedQuery = query.trim()

    Column(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            androidx.compose.material3.LinearProgressIndicator(
                color = AccentCoral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp + LocalFloatingBottomInset.current)
        ) {
            itemsIndexed(
                suggestions.queries,
                key = { idx, item -> "sq_${idx}_${item.query.lowercase()}" }
            ) { _, item ->
                SearchQuerySuggestionRow(
                    suggestion = item,
                    typedQuery = trimmedQuery,
                    onClick = { onSelectQuery(item.query) },
                    onFill = { onFillQuery(item.query) },
                    onRemove = if (item.isLocalHistory) {
                        { onRemoveLocalHistory(item.query) }
                    } else {
                        null
                    }
                )
            }

            if (suggestions.entities.isNotEmpty()) {
                if (suggestions.queries.isNotEmpty()) {
                    item(key = "sq_entities_divider") {
                        HorizontalDivider(
                            color = DividerSubtle,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
                item(key = "sq_entities_header") {
                    Text(
                        text = "Paling dikenal saat ini",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                itemsIndexed(
                    suggestions.entities,
                    key = { idx, entity ->
                        when (entity) {
                            is SearchSuggestionEntity.Artist -> "se_art_${idx}_${entity.artist.browseId ?: entity.artist.name}"
                            is SearchSuggestionEntity.Track -> "se_trk_${idx}_${entity.song.videoId}"
                            is SearchSuggestionEntity.Album -> "se_alb_${idx}_${entity.album.browseId}"
                        }
                    }
                ) { _, entity ->
                    when (entity) {
                        is SearchSuggestionEntity.Artist -> {
                            SearchSuggestionArtistRow(
                                artist = entity.artist,
                                onClick = { onOpenArtist(entity.artist) }
                            )
                        }
                        is SearchSuggestionEntity.Track -> {
                            SearchSuggestionTrackRow(
                                song = entity.song,
                                popularityText = entity.popularityText,
                                isPlaying = entity.song.videoId == activeVideoId,
                                onClick = { onPlaySong(entity.song) }
                            )
                        }
                        is SearchSuggestionEntity.Album -> {
                            SearchSuggestionAlbumRow(
                                album = entity.album,
                                onClick = { onOpenAlbum(entity.album) }
                            )
                        }
                    }
                }
            }

            if (trimmedQuery.isNotEmpty()) {
                item(key = "sq_submit_footer") {
                    if (!suggestions.isEmpty) {
                        HorizontalDivider(
                            color = DividerSubtle,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSubmitCurrentQuery)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = AccentCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "Cari semua hasil untuk \"$trimmedQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = AccentCoral,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchQuerySuggestionRow(
    suggestion: SearchQuerySuggestion,
    typedQuery: String,
    onClick: () -> Unit,
    onFill: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val annotated = remember(suggestion.query, typedQuery) {
        val text = suggestion.query
        val needle = typedQuery.trim()
        val matchStart = if (needle.isNotEmpty()) text.indexOf(needle, ignoreCase = true) else -1
        buildAnnotatedString {
            if (matchStart >= 0) {
                val matchEnd = (matchStart + needle.length).coerceAtMost(text.length)
                if (matchStart > 0) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                        append(text.substring(0, matchStart))
                    }
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Color.White.copy(alpha = 0.78f))) {
                    append(text.substring(matchStart, matchEnd))
                }
                if (matchEnd < text.length) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                        append(text.substring(matchEnd))
                    }
                }
            } else {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = Color.White)) {
                    append(text)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (suggestion.isHistory) {
            Icon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = "Riwayat pencarian",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onRemove != null) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Hapus riwayat",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        IconButton(
            onClick = onFill,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_north_west),
                contentDescription = "Isi teks pencarian",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SearchSuggestionArtistRow(
    artist: ArtistSummary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtistAvatar(
            name = artist.name,
            thumbnailUrl = artist.thumbnailUrl,
            sizeDp = 44.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                "Artis",
                artist.subtitle.takeIf { it.isNotBlank() && !it.equals("Artis", ignoreCase = true) && !it.equals("Artist", ignoreCase = true) }
            ).joinToString(" · ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchSuggestionTrackRow(
    song: Song,
    popularityText: String,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(
            song = song,
            decodeSizePx = 160,
            displaySize = 44.dp,
            cornerRadius = 8.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) AccentCoral else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                "Lagu",
                song.artist.takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) },
                popularityText.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "Putar",
            tint = if (isPlaying) AccentCoral else TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SearchSuggestionAlbumRow(
    album: ArtistAlbum,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val context = LocalContext.current
        Surface(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp)),
            color = SurfaceElevated
        ) {
            if (album.thumbnailUrl.isNotBlank()) {
                val request = remember(album.thumbnailUrl) {
                    ImageRequest.Builder(context)
                        .data(Song.normalizeThumbnailUrl(album.thumbnailUrl))
                        .size(Size(160, 160))
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_album),
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                album.releaseType.badge,
                album.artistName.takeIf { it.isNotBlank() },
                album.yearOrType.takeIf { it.isNotBlank() && !it.equals(album.releaseType.badge, ignoreCase = true) }
            ).joinToString(" · ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchResultsContent(
    query: String,
    isSearching: Boolean,
    unifiedResult: UnifiedSearchResult,
    selectedFilter: SearchFilter,
    error: String?,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onSelectFilter: (SearchFilter) -> Unit,
    onOpenArtistSummary: (ArtistSummary) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onRetry: () -> Unit
) {
    val trimmedQuery = query.trim()

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries, key = { it.name }) { filter ->
                val count = when (filter) {
                    SearchFilter.ALL -> null
                    SearchFilter.SONGS -> unifiedResult.songs.size
                    SearchFilter.ARTISTS -> unifiedResult.artists.size
                    SearchFilter.ALBUMS -> unifiedResult.albums.size
                    SearchFilter.SINGLES -> unifiedResult.singlesAndEps.size
                }
                val label = if (count != null && count > 0) "${filter.label} ($count)" else filter.label
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCoral,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (isSearching && !unifiedResult.isEmpty) {
            androidx.compose.material3.LinearProgressIndicator(
                color = AccentCoral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isSearching && unifiedResult.isEmpty -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentCoral)
                    }
                }
                error != null && unifiedResult.isEmpty -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(error, color = TextSecondary)
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = onRetry) { Text("Coba Lagi") }
                        }
                    }
                }
                else -> {
                    when (selectedFilter) {
                        SearchFilter.ALL -> {
                            if (unifiedResult.isEmpty) {
                                SearchFilterEmptyState("Hasil tidak ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                val hasOtherSections = unifiedResult.artists.isNotEmpty() ||
                                    unifiedResult.albums.isNotEmpty() ||
                                    unifiedResult.singlesAndEps.isNotEmpty()
                                val previewSongs = if (hasOtherSections && unifiedResult.songs.size > 5) {
                                    unifiedResult.songs.take(5)
                                } else {
                                    unifiedResult.songs
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 16.dp + LocalFloatingBottomInset.current)
                                ) {
                                    if (previewSongs.isNotEmpty()) {
                                        item(key = "sr_songs_header") {
                                            SearchSectionHeader(
                                                title = "Lagu",
                                                showSeeAll = hasOtherSections && unifiedResult.songs.size > 5,
                                                onSeeAll = { onSelectFilter(SearchFilter.SONGS) }
                                            )
                                        }
                                        itemsIndexed(
                                            previewSongs,
                                            key = { idx, s -> "sr_song_${idx}_${s.videoId}" }
                                        ) { _, song ->
                                            SongRow(
                                                song = song,
                                                isPlaying = song.videoId == activeVideoId,
                                                isLiked = song.videoId in likedIds,
                                                onClick = { onPlaySong(song) },
                                                onPlayAfterThis = { onPlayAfterThis(song) },
                                                onPlayNext = { onPlayNext(song) },
                                                onAddToQueue = { onAddToQueue(song) },
                                                isInQueue = song.videoId in removableQueueIds,
                                                onRemoveFromQueue = { onRemoveFromQueue(song) },
                                                onToggleLike = { onToggleLike(song) },
                                                onAddToPlaylist = { onAddToPlaylist(song) },
                                                onOpenArtist = { onOpenArtist(song) },
                                                isDownloaded = song.videoId in cachedIds,
                                                isDownloading = song.videoId in downloadingIds,
                                                onDownload = { onDownloadSong(song) },
                                                onRemoveDownload = { onRemoveDownload(song) }
                                            )
                                        }
                                    }

                                    if (unifiedResult.artists.isNotEmpty()) {
                                        item(key = "sr_artists_header") {
                                            SearchSectionHeader(
                                                title = "Artis",
                                                showSeeAll = unifiedResult.artists.size > 3,
                                                onSeeAll = { onSelectFilter(SearchFilter.ARTISTS) }
                                            )
                                        }
                                        itemsIndexed(
                                            unifiedResult.artists.take(3),
                                            key = { idx, a -> "sr_art_${idx}_${a.browseId ?: a.name}" }
                                        ) { _, artist ->
                                            SearchArtistCard(
                                                artist = artist,
                                                onClick = { onOpenArtistSummary(artist) },
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (unifiedResult.albums.isNotEmpty()) {
                                        item(key = "sr_albums_header") {
                                            SearchSectionHeader(
                                                title = "Album",
                                                showSeeAll = unifiedResult.albums.size > 4,
                                                onSeeAll = { onSelectFilter(SearchFilter.ALBUMS) }
                                            )
                                        }
                                        item(key = "sr_albums_row") {
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = 16.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                itemsIndexed(
                                                    unifiedResult.albums,
                                                    key = { idx, alb -> "sr_alb_${idx}_${alb.browseId}" }
                                                ) { _, album ->
                                                    AlbumCard(
                                                        album = album,
                                                        onClick = { onOpenAlbum(album) },
                                                        showArtistName = true,
                                                        modifier = Modifier.width(136.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (unifiedResult.singlesAndEps.isNotEmpty()) {
                                        item(key = "sr_singles_header") {
                                            SearchSectionHeader(
                                                title = "Single & EP",
                                                showSeeAll = unifiedResult.singlesAndEps.size > 4,
                                                onSeeAll = { onSelectFilter(SearchFilter.SINGLES) }
                                            )
                                        }
                                        item(key = "sr_singles_row") {
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = 16.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                itemsIndexed(
                                                    unifiedResult.singlesAndEps,
                                                    key = { idx, sgl -> "sr_sgl_${idx}_${sgl.browseId}" }
                                                ) { _, single ->
                                                    AlbumCard(
                                                        album = single,
                                                        onClick = { onOpenAlbum(single) },
                                                        showArtistName = true,
                                                        modifier = Modifier.width(136.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SearchFilter.SONGS -> {
                            if (unifiedResult.songs.isEmpty()) {
                                SearchFilterEmptyState("Tidak ada lagu ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 16.dp + LocalFloatingBottomInset.current)
                                ) {
                                    itemsIndexed(
                                        unifiedResult.songs,
                                        key = { idx, s -> "sr_tab_song_${idx}_${s.videoId}" }
                                    ) { _, song ->
                                        SongRow(
                                            song = song,
                                            isPlaying = song.videoId == activeVideoId,
                                            isLiked = song.videoId in likedIds,
                                            onClick = { onPlaySong(song) },
                                            onPlayAfterThis = { onPlayAfterThis(song) },
                                            onPlayNext = { onPlayNext(song) },
                                            onAddToQueue = { onAddToQueue(song) },
                                            isInQueue = song.videoId in removableQueueIds,
                                            onRemoveFromQueue = { onRemoveFromQueue(song) },
                                            onToggleLike = { onToggleLike(song) },
                                            onAddToPlaylist = { onAddToPlaylist(song) },
                                            onOpenArtist = { onOpenArtist(song) },
                                            isDownloaded = song.videoId in cachedIds,
                                            isDownloading = song.videoId in downloadingIds,
                                            onDownload = { onDownloadSong(song) },
                                            onRemoveDownload = { onRemoveDownload(song) }
                                        )
                                    }
                                }
                            }
                        }

                        SearchFilter.ARTISTS -> {
                            if (unifiedResult.artists.isEmpty()) {
                                SearchFilterEmptyState("Tidak ada artis ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        top = 8.dp,
                                        end = 16.dp,
                                        bottom = 8.dp + LocalFloatingBottomInset.current
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(
                                        unifiedResult.artists,
                                        key = { idx, a -> "sr_tab_art_${idx}_${a.browseId ?: a.name}" }
                                    ) { _, artist ->
                                        SearchArtistCard(
                                            artist = artist,
                                            onClick = { onOpenArtistSummary(artist) }
                                        )
                                    }
                                }
                            }
                        }

                        SearchFilter.ALBUMS -> {
                            if (unifiedResult.albums.isEmpty()) {
                                SearchFilterEmptyState("Tidak ada album ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                SearchReleaseGrid(
                                    releases = unifiedResult.albums,
                                    keyPrefix = "sr_tab_alb",
                                    onOpenAlbum = onOpenAlbum
                                )
                            }
                        }

                        SearchFilter.SINGLES -> {
                            if (unifiedResult.singlesAndEps.isEmpty()) {
                                SearchFilterEmptyState("Tidak ada single atau EP ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                SearchReleaseGrid(
                                    releases = unifiedResult.singlesAndEps,
                                    keyPrefix = "sr_tab_sgl",
                                    onOpenAlbum = onOpenAlbum
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    showSeeAll: Boolean,
    onSeeAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        if (showSeeAll) {
            TextButton(onClick = onSeeAll) {
                Text("Lihat semua", color = AccentCoral, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SearchArtistCard(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtistAvatar(name = artist.name, thumbnailUrl = artist.thumbnailUrl, sizeDp = 50.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = artist.subtitle.ifBlank { "Artis" }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SearchReleaseGrid(
    releases: List<ArtistAlbum>,
    keyPrefix: String,
    onOpenAlbum: (ArtistAlbum) -> Unit
) {
    val rows = remember(releases) { releases.chunked(2) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 10.dp,
            end = 16.dp,
            bottom = 10.dp + LocalFloatingBottomInset.current
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            rows,
            key = { rowIdx, row -> "${keyPrefix}_${rowIdx}_${row.first().browseId}" }
        ) { _, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { album ->
                    AlbumCard(
                        album = album,
                        onClick = { onOpenAlbum(album) },
                        showArtistName = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SearchFilterEmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun HomeFeedContent(
    historySongs: List<Song>,
    showYtHistoryTag: Boolean,
    homeFeed: HomeFeedData,
    quickPicksFallback: List<Song>,
    avoidMusicVideos: Boolean,
    isLoadingHome: Boolean,
    isLoadingMoreHome: Boolean,
    homeError: String?,
    frequentArtists: List<LocalArtistRow>,
    likedArtists: List<LocalArtistRow>,
    favoriteRemotePlaylistIds: Set<String>,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onPlaySong: (Song) -> Unit,
    onPlayAllSongs: (List<Song>) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onOpenArtistById: (String, String?) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onOpenCommunityPlaylist: (CommunityPlaylistItem) -> Unit,
    onToggleFavoriteRemotePlaylist: (RemotePlaylist) -> Unit,
    onRefreshHome: () -> Unit,
    onLoadMoreHome: () -> Unit
) {
    val visibleShelves = remember(homeFeed.shelves, avoidMusicVideos) {
        if (!avoidMusicVideos) {
            homeFeed.shelves
        } else {
            homeFeed.shelves.mapNotNull { shelf ->
                if (VideoContentClassifier.isVideoShelfTitle(shelf.title)) return@mapNotNull null
                val filteredItems = shelf.items.filter { item ->
                    when (item) {
                        is HomeShelfItem.SongItem ->
                            !VideoContentClassifier.isMusicVideoOrYoutubeVideo(item.song, shelf.title)
                        else -> true
                    }
                }
                if (filteredItems.isEmpty()) null else shelf.copy(items = filteredItems)
            }
        }
    }

    val renderedSongIds = remember(visibleShelves) {
        visibleShelves
            .flatMap { it.items }
            .filterIsInstance<HomeShelfItem.SongItem>()
            .mapTo(HashSet()) { it.song.videoId }
    }
    val renderedArtistKeys = remember(visibleShelves) {
        visibleShelves
            .flatMap { it.items }
            .filterIsInstance<HomeShelfItem.ArtistItem>()
            .mapTo(HashSet()) { it.artist.browseId ?: it.artist.name.lowercase() }
    }
    val renderedAlbumIds = remember(visibleShelves) {
        visibleShelves
            .flatMap { it.items }
            .filterIsInstance<HomeShelfItem.AlbumItem>()
            .mapTo(HashSet()) { it.album.browseId }
    }
    val renderedPlaylistIds = remember(visibleShelves) {
        visibleShelves
            .flatMap { it.items }
            .filterIsInstance<HomeShelfItem.PlaylistItem>()
            .mapTo(HashSet()) { it.playlist.browseId }
    }

    val fallbackQuickPicks = remember(homeFeed.quickPicks, quickPicksFallback, renderedSongIds, avoidMusicVideos) {
        homeFeed.quickPicks.ifEmpty { quickPicksFallback }
            .filterNot { it.videoId in renderedSongIds }
            .let { list ->
                if (avoidMusicVideos) list.filterNot { VideoContentClassifier.isMusicVideoOrYoutubeVideo(it) }
                else list
            }
    }
    val fallbackQuickPickIds = remember(fallbackQuickPicks) {
        fallbackQuickPicks.mapTo(HashSet()) { it.videoId }
    }
    val fallbackTodayRecs = remember(homeFeed.todayRecommendations, renderedSongIds, fallbackQuickPickIds, avoidMusicVideos) {
        homeFeed.todayRecommendations
            .filterNot { it.videoId in renderedSongIds || it.videoId in fallbackQuickPickIds }
            .let { list ->
                if (avoidMusicVideos) list.filterNot { VideoContentClassifier.isMusicVideoOrYoutubeVideo(it) }
                else list
            }
    }
    val fallbackArtists = remember(homeFeed.artists, frequentArtists, likedArtists, renderedArtistKeys) {
        val seen = HashSet<String>(renderedArtistKeys)
        buildList {
            for (art in homeFeed.artists) {
                val key = art.browseId ?: art.name.lowercase()
                if (seen.add(key)) add(art)
            }
            for (row in frequentArtists) {
                val key = row.artistBrowseId ?: row.artist.lowercase()
                if (row.artist.isNotBlank() && seen.add(key)) {
                    add(ArtistSummary(name = row.artist, browseId = row.artistBrowseId, thumbnailUrl = row.thumbnailUrl))
                }
            }
            for (row in likedArtists) {
                val key = row.artistBrowseId ?: row.artist.lowercase()
                if (row.artist.isNotBlank() && seen.add(key)) {
                    add(ArtistSummary(name = row.artist, browseId = row.artistBrowseId, thumbnailUrl = row.thumbnailUrl))
                }
            }
        }.take(20)
    }
    val fallbackAlbums = remember(homeFeed.albums, renderedAlbumIds) {
        homeFeed.albums.filterNot { it.browseId in renderedAlbumIds }
    }
    val fallbackEps = remember(homeFeed.eps, renderedAlbumIds) {
        homeFeed.eps.filterNot { it.browseId in renderedAlbumIds }
    }
    val fallbackCommunity = remember(homeFeed.communityPlaylists, renderedPlaylistIds) {
        homeFeed.communityPlaylists.filterNot { it.browseId in renderedPlaylistIds }
    }

    val hasAnyBodyContent = visibleShelves.isNotEmpty() ||
        fallbackQuickPicks.isNotEmpty() ||
        fallbackTodayRecs.isNotEmpty() ||
        fallbackArtists.isNotEmpty() ||
        fallbackAlbums.isNotEmpty() ||
        fallbackEps.isNotEmpty() ||
        fallbackCommunity.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalFloatingBottomInset.current)
    ) {
        // 1. Speed Dial / Terakhir Diputar (3x3 HorizontalPager)
        if (historySongs.isNotEmpty()) {
            item(key = "home_speed_dial") {
                HomeSpeedDialSection(
                    songs = historySongs,
                    showYtHistoryTag = showYtHistoryTag,
                    activeVideoId = activeVideoId,
                    onPlaySong = onPlaySong,
                    onRefreshHome = onRefreshHome
                )
            }
        } else {
            item(key = "home_top_refresh_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Untuk Anda",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    IconButton(onClick = onRefreshHome) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang beranda",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (isLoadingHome && !hasAnyBodyContent) {
            item(key = "home_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentCoral)
                }
            }
        } else if (homeError != null && !hasAnyBodyContent) {
            item(key = "home_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(homeError, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefreshHome) { Text("Coba Lagi", color = AccentCoral) }
                }
            }
        } else {
            // 2. Dynamic YouTube Music Vertical Shelves (scroll down)
            itemsIndexed(
                visibleShelves,
                key = { idx, shelf -> "hshelf_${idx}_${shelf.id}" }
            ) { idx, shelf ->
                when (shelf.layout) {
                    HomeShelfLayout.SONG_COLUMNS -> {
                        val songs = shelf.items
                            .filterIsInstance<HomeShelfItem.SongItem>()
                            .map { it.song }
                        if (songs.isNotEmpty()) {
                            HomeSongColumnsCarousel(
                                sectionKey = "shelf_${idx}_${shelf.id}",
                                title = shelf.title,
                                songs = songs,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                cachedIds = cachedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onPlayAllSongs = onPlayAllSongs,
                                onPlaySong = onPlaySong,
                                onPlayAfterThis = onPlayAfterThis,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onRemoveFromQueue = onRemoveFromQueue,
                                onToggleLike = onToggleLike,
                                onAddToPlaylist = onAddToPlaylist,
                                onDownloadSong = onDownloadSong,
                                onRemoveDownload = onRemoveDownload,
                                onOpenArtist = onOpenArtist
                            )
                        }
                    }

                    HomeShelfLayout.COMMUNITY_CARDS -> {
                        val playlists = shelf.items
                            .filterIsInstance<HomeShelfItem.PlaylistItem>()
                            .map { it.playlist }
                        if (playlists.isNotEmpty()) {
                            HomeCommunityPlaylistsCarousel(
                                sectionKey = "shelf_cpl_${idx}_${shelf.id}",
                                title = shelf.title,
                                playlists = playlists,
                                favoriteIds = favoriteRemotePlaylistIds,
                                onOpenPlaylist = onOpenCommunityPlaylist,
                                onToggleFavorite = onToggleFavoriteRemotePlaylist
                            )
                        }
                    }

                    HomeShelfLayout.CAROUSEL_CARDS -> {
                        HomeCardsCarousel(
                            sectionKey = "shelf_cards_${idx}_${shelf.id}",
                            title = shelf.title,
                            items = shelf.items,
                            activeVideoId = activeVideoId,
                            onPlaySong = onPlaySong,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtistById = onOpenArtistById,
                            onOpenCommunityPlaylist = onOpenCommunityPlaylist
                        )
                    }
                }
            }

            // 3. Guaranteed Fallback Shelves for categories missing from parsed shelves
            if (fallbackQuickPicks.isNotEmpty()) {
                item(key = "fb_quick_picks") {
                    HomeSongColumnsCarousel(
                        sectionKey = "fb_qp",
                        title = "Quick Picks",
                        songs = fallbackQuickPicks,
                        activeVideoId = activeVideoId,
                        likedIds = likedIds,
                        cachedIds = cachedIds,
                        downloadingIds = downloadingIds,
                        removableQueueIds = removableQueueIds,
                        onPlayAllSongs = onPlayAllSongs,
                        onPlaySong = onPlaySong,
                        onPlayAfterThis = onPlayAfterThis,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onRemoveFromQueue = onRemoveFromQueue,
                        onToggleLike = onToggleLike,
                        onAddToPlaylist = onAddToPlaylist,
                        onDownloadSong = onDownloadSong,
                        onRemoveDownload = onRemoveDownload,
                        onOpenArtist = onOpenArtist
                    )
                }
            }

            if (fallbackTodayRecs.isNotEmpty()) {
                item(key = "fb_today_recs") {
                    HomeSongColumnsCarousel(
                        sectionKey = "fb_trec",
                        title = "Rekomendasi Hari Ini",
                        songs = fallbackTodayRecs,
                        activeVideoId = activeVideoId,
                        likedIds = likedIds,
                        cachedIds = cachedIds,
                        downloadingIds = downloadingIds,
                        removableQueueIds = removableQueueIds,
                        onPlayAllSongs = onPlayAllSongs,
                        onPlaySong = onPlaySong,
                        onPlayAfterThis = onPlayAfterThis,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onRemoveFromQueue = onRemoveFromQueue,
                        onToggleLike = onToggleLike,
                        onAddToPlaylist = onAddToPlaylist,
                        onDownloadSong = onDownloadSong,
                        onRemoveDownload = onRemoveDownload,
                        onOpenArtist = onOpenArtist
                    )
                }
            }

            if (fallbackArtists.isNotEmpty()) {
                item(key = "fb_artists") {
                    HomeCardsCarousel(
                        sectionKey = "fb_art",
                        title = "Artis untuk Anda",
                        items = fallbackArtists.map { HomeShelfItem.ArtistItem(it) },
                        activeVideoId = activeVideoId,
                        onPlaySong = onPlaySong,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtistById = onOpenArtistById,
                        onOpenCommunityPlaylist = onOpenCommunityPlaylist
                    )
                }
            }

            if (fallbackAlbums.isNotEmpty()) {
                item(key = "fb_albums") {
                    HomeCardsCarousel(
                        sectionKey = "fb_alb",
                        title = "Album Pilihan",
                        items = fallbackAlbums.map { HomeShelfItem.AlbumItem(it) },
                        activeVideoId = activeVideoId,
                        onPlaySong = onPlaySong,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtistById = onOpenArtistById,
                        onOpenCommunityPlaylist = onOpenCommunityPlaylist
                    )
                }
            }

            if (fallbackEps.isNotEmpty()) {
                item(key = "fb_eps") {
                    HomeCardsCarousel(
                        sectionKey = "fb_ep",
                        title = "Single & EP",
                        items = fallbackEps.map { HomeShelfItem.AlbumItem(it) },
                        activeVideoId = activeVideoId,
                        onPlaySong = onPlaySong,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtistById = onOpenArtistById,
                        onOpenCommunityPlaylist = onOpenCommunityPlaylist
                    )
                }
            }

            if (fallbackCommunity.isNotEmpty()) {
                item(key = "fb_community") {
                    HomeCommunityPlaylistsCarousel(
                        sectionKey = "fb_cpl",
                        title = "Playlist Komunitas",
                        playlists = fallbackCommunity,
                        favoriteIds = favoriteRemotePlaylistIds,
                        onOpenPlaylist = onOpenCommunityPlaylist,
                        onToggleFavorite = onToggleFavoriteRemotePlaylist
                    )
                }
            }

            // 4. Load More Continuation Footer
            if (homeFeed.continuationToken != null) {
                item(key = "home_load_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoadingMoreHome) {
                            CircularProgressIndicator(
                                color = AccentCoral,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            OutlinedButton(
                                onClick = onLoadMoreHome,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, TextSecondary.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                            ) {
                                Text("Muat lainnya", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSpeedDialSection(
    songs: List<Song>,
    showYtHistoryTag: Boolean,
    activeVideoId: String?,
    onPlaySong: (Song) -> Unit,
    onRefreshHome: () -> Unit
) {
    val pages = remember(songs) { songs.take(27).chunked(9) }
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Terakhir Diputar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (showYtHistoryTag) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentCoral.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "YT Music",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCoral,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onRefreshHome, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Muat ulang beranda",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { pageIdx ->
            val pageSongs = pages[pageIdx]
            val rows = remember(pageSongs) { pageSongs.chunked(3) }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowSongs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowSongs.forEach { song ->
                            val isActive = song.videoId == activeVideoId
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (isActive) {
                                            Modifier.border(2.dp, AccentCoral, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onPlaySong(song) }
                            ) {
                                CoverArt(
                                    song = song,
                                    decodeSizePx = 240,
                                    displaySize = null,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.matchParentSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.25f),
                                                    Color.Black.copy(alpha = 0.86f)
                                                )
                                            )
                                        )
                                )
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isActive) AccentCoral else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 7.dp, vertical = 6.dp)
                                )
                            }
                        }
                        repeat(3 - rowSongs.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { dotIdx ->
                    val selected = pagerState.currentPage == dotIdx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (selected) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else TextSecondary.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeShelfSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, TextSecondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onActionClick)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeSongColumnsCarousel(
    sectionKey: String,
    title: String,
    songs: List<Song>,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onPlayAllSongs: (List<Song>) -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit
) {
    val columns = remember(songs) { songs.chunked(4) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        HomeShelfSectionHeader(
            title = title,
            actionLabel = if (songs.size > 1) "Putar semua" else null,
            onActionClick = { onPlayAllSongs(songs) }
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnWidth = (maxWidth * 0.84f).coerceIn(260.dp, 340.dp)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    columns,
                    key = { colIdx, _ -> "hcol_${sectionKey}_$colIdx" }
                ) { _, colSongs ->
                    Column(
                        modifier = Modifier.width(columnWidth),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        colSongs.forEach { song ->
                            HomeColumnSongRow(
                                song = song,
                                isPlaying = song.videoId == activeVideoId,
                                isLiked = song.videoId in likedIds,
                                isDownloaded = song.videoId in cachedIds,
                                isDownloading = song.videoId in downloadingIds,
                                isInQueue = song.videoId in removableQueueIds,
                                onClick = { onPlaySong(song) },
                                onPlayAfterThis = { onPlayAfterThis(song) },
                                onPlayNext = { onPlayNext(song) },
                                onAddToQueue = { onAddToQueue(song) },
                                onRemoveFromQueue = { onRemoveFromQueue(song) },
                                onToggleLike = { onToggleLike(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                onDownload = { onDownloadSong(song) },
                                onRemoveDownload = { onRemoveDownload(song) },
                                onOpenArtist = { onOpenArtist(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeColumnSongRow(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isInQueue: Boolean,
    onClick: () -> Unit,
    onPlayAfterThis: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemoveFromQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onOpenArtist: () -> Unit
) {
    var actionSheetOpen by remember { mutableStateOf(false) }

    if (actionSheetOpen) {
        SongActionSheet(
            song = song,
            isLiked = isLiked,
            isInQueue = isInQueue,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDismiss = { actionSheetOpen = false },
            onPlayAfterThis = onPlayAfterThis,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onRemoveFromQueue = if (isInQueue) onRemoveFromQueue else null,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onOpenArtist = if (!song.artist.equals("Unknown Artist", ignoreCase = true)) onOpenArtist else null,
            onDownload = onDownload,
            onRemoveDownload = onRemoveDownload
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (isPlaying) {
                    Modifier.background(AccentCoral.copy(alpha = 0.14f))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (isPlaying) 6.dp else 0.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(song = song, decodeSizePx = 180, displaySize = 48.dp, cornerRadius = 6.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlaying) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volume_up),
                        contentDescription = "Sedang diputar",
                        tint = AccentCoral,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isPlaying) AccentCoral else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (!song.artist.equals("Unknown Artist", ignoreCase = true)) {
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenArtist)
                } else {
                    Modifier
                }
            )
        }
        IconButton(onClick = { actionSheetOpen = true }, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Opsi lagu",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HomeCardsCarousel(
    sectionKey: String,
    title: String,
    items: List<HomeShelfItem>,
    activeVideoId: String?,
    onPlaySong: (Song) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onOpenArtistById: (String, String?) -> Unit,
    onOpenCommunityPlaylist: (CommunityPlaylistItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        HomeShelfSectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items,
                key = { itemIdx, item ->
                    val rawId = when (item) {
                        is HomeShelfItem.AlbumItem -> "alb_${item.album.browseId}"
                        is HomeShelfItem.PlaylistItem -> "pl_${item.playlist.browseId}"
                        is HomeShelfItem.ArtistItem -> "art_${item.artist.browseId ?: item.artist.name}"
                        is HomeShelfItem.SongItem -> "sng_${item.song.videoId}"
                    }
                    "hcard_${sectionKey}_${itemIdx}_$rawId"
                }
            ) { _, item ->
                when (item) {
                    is HomeShelfItem.AlbumItem -> {
                        AlbumCard(
                            album = item.album,
                            onClick = { onOpenAlbum(item.album) },
                            showArtistName = true,
                            modifier = Modifier.width(140.dp)
                        )
                    }

                    is HomeShelfItem.PlaylistItem -> {
                        HomeSquarePlaylistCard(
                            playlist = item.playlist,
                            onClick = { onOpenCommunityPlaylist(item.playlist) }
                        )
                    }

                    is HomeShelfItem.ArtistItem -> {
                        HomeArtistCircleItem(
                            artist = item.artist,
                            onClick = { onOpenArtistById(item.artist.name, item.artist.browseId) }
                        )
                    }

                    is HomeShelfItem.SongItem -> {
                        HomeSquareSongCard(
                            song = item.song,
                            isActive = item.song.videoId == activeVideoId,
                            onClick = { onPlaySong(item.song) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeArtistCircleItem(
    artist: ArtistSummary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(100.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArtistAvatar(
            name = artist.name,
            thumbnailUrl = artist.thumbnailUrl,
            sizeDp = 92.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (artist.subtitle.isNotBlank()) {
            Text(
                text = artist.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HomeSquarePlaylistCard(
    playlist: CommunityPlaylistItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_library_music),
                contentDescription = null,
                tint = AccentCoral,
                modifier = Modifier.size(36.dp)
            )
            if (playlist.thumbnailUrl.isNotBlank()) {
                val req = remember(playlist.thumbnailUrl) {
                    ImageRequest.Builder(context)
                        .data(playlist.thumbnailUrl)
                        .size(Size(300, 300))
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (playlist.subtitle.isNotBlank()) {
            Text(
                text = playlist.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeSquareSongCard(
    song: Song,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        CoverArt(
            song = song,
            decodeSizePx = 280,
            displaySize = 132.dp,
            cornerRadius = 10.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) AccentCoral else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeCommunityPlaylistsCarousel(
    sectionKey: String,
    title: String,
    playlists: List<CommunityPlaylistItem>,
    favoriteIds: Set<String>,
    onOpenPlaylist: (CommunityPlaylistItem) -> Unit,
    onToggleFavorite: (RemotePlaylist) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        HomeShelfSectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                playlists,
                key = { idx, item -> "hcpl_${sectionKey}_${idx}_${item.browseId}" }
            ) { _, item ->
                val isFav = item.browseId in favoriteIds
                Surface(
                    modifier = Modifier
                        .width(276.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenPlaylist(item) },
                    color = SurfaceDark
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_library_music),
                                    contentDescription = null,
                                    tint = AccentCoral
                                )
                                if (item.thumbnailUrl.isNotBlank()) {
                                    val req = remember(item.thumbnailUrl) {
                                        ImageRequest.Builder(context)
                                            .data(item.thumbnailUrl)
                                            .size(Size(200, 200))
                                            .build()
                                    }
                                    AsyncImage(
                                        model = req,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.subtitle.isNotBlank()) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onToggleFavorite(item.toRemotePlaylist()) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favoritkan playlist",
                                    tint = if (isFav) AccentCoral else TextSecondary
                                )
                            }
                        }
                        if (item.previewSongs.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                item.previewSongs.take(3).forEachIndexed { idx, track ->
                                    Text(
                                        text = "${idx + 1}. ${track.title} — ${track.artist}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTabContent(
    selectedSource: AccountSource,
    ytLoggedIn: Boolean,
    spotifyLoggedIn: Boolean,
    isYtSyncing: Boolean,
    isSpotifySyncing: Boolean,
    localPlaylists: List<PlaylistWithSongs>,
    ytPlaylists: List<RemotePlaylist>,
    spotifyPlaylists: List<SpotifyPlaylist>,
    deviceAudioState: com.zukatune.app.ui.DeviceAudioUiState,
    localLikedSongs: List<Song>,
    ytLikedSongs: List<Song>,
    spotifyLikedTracks: List<SpotifyTrack>,
    localFavoriteAlbums: List<ArtistAlbum>,
    ytLikedAlbums: List<ArtistAlbum>,
    spotifySavedAlbums: List<SpotifyAlbum>,
    localFavoritePlaylists: List<PlaylistWithSongs>,
    remoteFavoritePlaylists: List<RemotePlaylist>,
    favoriteRemotePlaylistIds: Set<String>,
    resolvingSpotifyTrackId: String?,
    activeSong: Song?,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onSelectSource: (AccountSource) -> Unit,
    onConnectYtMusic: () -> Unit,
    onConnectSpotify: () -> Unit,
    onSelectLocalPlaylist: (Long) -> Unit,
    onToggleFavoriteLocalPlaylist: (Long, Boolean) -> Unit,
    onDeleteLocalPlaylist: (Long) -> Unit,
    onCreateLocalPlaylist: () -> Unit,
    onSelectRemotePlaylist: (RemotePlaylist) -> Unit,
    onSelectSpotifyPlaylist: (SpotifyPlaylist) -> Unit,
    onToggleFavoriteRemotePlaylist: (RemotePlaylist) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onOpenSpotifyAlbum: (SpotifyAlbum) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRefreshDeviceFolders: () -> Unit,
    onOpenDeviceFolder: (DeviceAudioFolder) -> Unit,
    onPlayAllSongs: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlaySpotifyTracks: (List<SpotifyTrack>, Int, Boolean) -> Unit,
    onPlaySpotifyTrackAfterThis: (SpotifyTrack) -> Unit,
    onAddSpotifyTrackToQueue: (SpotifyTrack) -> Unit,
    onStartSpotifyTrackRadio: (SpotifyTrack) -> Unit,
    onAddSpotifyTrackToPlaylist: (SpotifyTrack) -> Unit,
    onDownloadSpotifyTrack: (SpotifyTrack) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onSyncYtPlaylists: () -> Unit,
    onSyncSpotifyPlaylists: () -> Unit
) {
    val missingTarget = remember(ytLoggedIn, spotifyLoggedIn) {
        AccountSourceHierarchy.resolveSlides(
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            includeLocal = false,
            allowGuestYtMusic = false
        )
            .firstOrNull { it.source == AccountSource.ADD_ACCOUNT }
            ?.missingTarget
    }
    var subTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Playlist, 1 = Favorit

    Column(Modifier.fillMaxSize()) {
        AccountSourceSlider(
            selectedSource = selectedSource,
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            onSelectSource = onSelectSource,
            includeLocal = false,
            allowGuestYtMusic = false
        )

        if (selectedSource == AccountSource.ADD_ACCOUNT) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AddAccountPromptCard(
                    missingTarget = missingTarget,
                    ytLoggedIn = ytLoggedIn,
                    spotifyLoggedIn = spotifyLoggedIn,
                    onConnectYtMusic = onConnectYtMusic,
                    onConnectSpotify = onConnectSpotify
                )
            }
            return
        }

        // Segmented sub-tab inside Playlist: [Playlist | Favorit]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "Playlist",
                "Favorit"
            ).forEachIndexed { idx, label ->
                val selected = subTab == idx
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) AccentCoral else SurfaceDark,
                    border = if (selected) null else BorderStroke(1.dp, TextSecondary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { subTab = idx }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (subTab == 1) {
            UnifiedFavoritFeed(
                selectedSource = selectedSource,
                ytLoggedIn = ytLoggedIn,
                spotifyLoggedIn = spotifyLoggedIn,
                isYtSyncing = isYtSyncing,
                isSpotifySyncing = isSpotifySyncing,
                localLikedSongs = localLikedSongs,
                ytLikedSongs = ytLikedSongs,
                spotifyLikedTracks = spotifyLikedTracks,
                localFavoriteAlbums = localFavoriteAlbums,
                ytLikedAlbums = ytLikedAlbums,
                spotifySavedAlbums = spotifySavedAlbums,
                localFavoritePlaylists = localFavoritePlaylists,
                remoteFavoritePlaylists = remoteFavoritePlaylists,
                ytPlaylists = ytPlaylists,
                spotifyPlaylists = spotifyPlaylists,
                favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
                resolvingSpotifyTrackId = resolvingSpotifyTrackId,
                activeSong = activeSong,
                activeVideoId = activeVideoId,
                likedIds = likedIds,
                cachedIds = cachedIds,
                downloadingIds = downloadingIds,
                removableQueueIds = removableQueueIds,
                onSyncYtMusic = onSyncYtPlaylists,
                onSyncSpotify = onSyncSpotifyPlaylists,
                onPlayAllSongs = onPlayAllSongs,
                onPlaySong = onPlaySong,
                onPlaySpotifyTracks = onPlaySpotifyTracks,
                onPlaySpotifyTrackAfterThis = onPlaySpotifyTrackAfterThis,
                onAddSpotifyTrackToQueue = onAddSpotifyTrackToQueue,
                onStartSpotifyTrackRadio = onStartSpotifyTrackRadio,
                onAddSpotifyTrackToPlaylist = onAddSpotifyTrackToPlaylist,
                onDownloadSpotifyTrack = onDownloadSpotifyTrack,
                onPlayAfterThis = onPlayAfterThis,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onRemoveFromQueue = onRemoveFromQueue,
                onToggleLike = onToggleLike,
                onAddToPlaylist = onAddToPlaylist,
                onDownloadSong = onDownloadSong,
                onRemoveDownload = onRemoveDownload,
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                onOpenSpotifyAlbum = onOpenSpotifyAlbum,
                onSelectLocalPlaylist = onSelectLocalPlaylist,
                onToggleFavoriteLocalPlaylist = onToggleFavoriteLocalPlaylist,
                onOpenRemotePlaylist = onSelectRemotePlaylist,
                onOpenSpotifyPlaylist = onSelectSpotifyPlaylist,
                onToggleFavoriteRemotePlaylist = onToggleFavoriteRemotePlaylist
            )
            return
        }

        when (selectedSource) {
            AccountSource.ADD_ACCOUNT, AccountSource.LOCAL -> Unit

            AccountSource.YT_MUSIC -> {
                if (ytPlaylists.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Belum ada playlist di akun YouTube Music.", color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = onSyncYtPlaylists, enabled = !isYtSyncing) {
                                Text(if (isYtSyncing) "Menyinkronkan..." else "Sinkronkan", color = AccentCoral)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 8.dp,
                            end = 16.dp,
                            bottom = 8.dp + LocalFloatingBottomInset.current
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "yt_pl_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Playlist YouTube Music (${ytPlaylists.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentCoral
                                )
                                IconButton(onClick = onSyncYtPlaylists, enabled = !isYtSyncing) {
                                    if (isYtSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        items(ytPlaylists, key = { "ytpl_${it.browseId}" }) { rp ->
                            RemotePlaylistRow(
                                playlist = rp,
                                isFavorite = rp.browseId in favoriteRemotePlaylistIds,
                                onToggleFavorite = { onToggleFavoriteRemotePlaylist(rp) },
                                onClick = { onSelectRemotePlaylist(rp) }
                            )
                        }
                    }
                }
            }

            AccountSource.SPOTIFY -> {
                if (spotifyPlaylists.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Belum ada playlist di akun Spotify.", color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = onSyncSpotifyPlaylists, enabled = !isSpotifySyncing) {
                                Text(
                                    if (isSpotifySyncing) "Menyinkronkan..." else "Sinkronkan",
                                    color = Color(0xFF1DB954)
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 8.dp,
                            end = 16.dp,
                            bottom = 8.dp + LocalFloatingBottomInset.current
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "sp_pl_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Playlist Spotify (${spotifyPlaylists.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1DB954)
                                )
                                IconButton(onClick = onSyncSpotifyPlaylists, enabled = !isSpotifySyncing) {
                                    if (isSpotifySyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF1DB954))
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        items(spotifyPlaylists, key = { "sppl_${it.id}" }) { sp ->
                            SpotifyPlaylistRow(
                                playlist = sp,
                                onClick = { onSelectSpotifyPlaylist(sp) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class FavoriteMixFilter(val label: String) {
    ALL("Semua"),
    SONGS("Lagu"),
    ALBUMS("Album"),
    PLAYLISTS("Playlist")
}

private sealed interface UnifiedFavoriteEntry {
    val stableKey: String
    val badgeLabel: String

    data class LocalSongEntry(val song: Song, val indexInSongs: Int, val allSongs: List<Song>) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_song_${song.videoId}_$indexInSongs"
        override val badgeLabel: String = "Lagu"
    }

    data class SpotifySongEntry(
        val track: SpotifyTrack,
        val indexInTracks: Int,
        val allTracks: List<SpotifyTrack>
    ) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_spsong_${track.id}_$indexInTracks"
        override val badgeLabel: String = "Lagu"
    }

    data class AlbumEntry(val album: ArtistAlbum) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_alb_${album.browseId}"
        override val badgeLabel: String = "Album"
    }

    data class SpotifyAlbumEntry(val album: SpotifyAlbum) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_spalb_${album.id}"
        override val badgeLabel: String = "Album"
    }

    data class LocalPlaylistEntry(val playlist: PlaylistWithSongs) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_lpl_${playlist.playlist.id}"
        override val badgeLabel: String = "Playlist"
    }

    data class RemotePlaylistEntry(val playlist: RemotePlaylist) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_rpl_${playlist.browseId}"
        override val badgeLabel: String = "Playlist"
    }

    data class SpotifyPlaylistEntry(val playlist: SpotifyPlaylist) : UnifiedFavoriteEntry {
        override val stableKey: String = "uf_sppl_${playlist.id}"
        override val badgeLabel: String = "Playlist"
    }
}

@Composable
private fun UnifiedFavoritFeed(
    selectedSource: AccountSource,
    ytLoggedIn: Boolean,
    spotifyLoggedIn: Boolean,
    isYtSyncing: Boolean,
    isSpotifySyncing: Boolean,
    localLikedSongs: List<Song>,
    ytLikedSongs: List<Song>,
    spotifyLikedTracks: List<SpotifyTrack>,
    localFavoriteAlbums: List<ArtistAlbum>,
    ytLikedAlbums: List<ArtistAlbum>,
    spotifySavedAlbums: List<SpotifyAlbum>,
    localFavoritePlaylists: List<PlaylistWithSongs>,
    remoteFavoritePlaylists: List<RemotePlaylist>,
    ytPlaylists: List<RemotePlaylist>,
    spotifyPlaylists: List<SpotifyPlaylist>,
    favoriteRemotePlaylistIds: Set<String>,
    resolvingSpotifyTrackId: String?,
    activeSong: Song?,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onSyncYtMusic: () -> Unit,
    onSyncSpotify: () -> Unit,
    onPlayAllSongs: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlaySpotifyTracks: (List<SpotifyTrack>, Int, Boolean) -> Unit,
    onPlaySpotifyTrackAfterThis: (SpotifyTrack) -> Unit,
    onAddSpotifyTrackToQueue: (SpotifyTrack) -> Unit,
    onStartSpotifyTrackRadio: (SpotifyTrack) -> Unit,
    onAddSpotifyTrackToPlaylist: (SpotifyTrack) -> Unit,
    onDownloadSpotifyTrack: (SpotifyTrack) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onOpenSpotifyAlbum: (SpotifyAlbum) -> Unit,
    onSelectLocalPlaylist: (Long) -> Unit,
    onToggleFavoriteLocalPlaylist: (Long, Boolean) -> Unit,
    onOpenRemotePlaylist: (RemotePlaylist) -> Unit,
    onOpenSpotifyPlaylist: (SpotifyPlaylist) -> Unit,
    onToggleFavoriteRemotePlaylist: (RemotePlaylist) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf(FavoriteMixFilter.ALL) }
    val activeAccent = if (selectedSource == AccountSource.SPOTIFY) Color(0xFF1DB954) else AccentCoral

    val entries: List<UnifiedFavoriteEntry> = remember(
        selectedSource,
        filter,
        localLikedSongs,
        ytLikedSongs,
        spotifyLikedTracks,
        localFavoriteAlbums,
        ytLikedAlbums,
        spotifySavedAlbums,
        localFavoritePlaylists,
        remoteFavoritePlaylists,
        ytPlaylists,
        spotifyPlaylists
    ) {
        val list = mutableListOf<UnifiedFavoriteEntry>()
        val includeSongs = filter == FavoriteMixFilter.ALL || filter == FavoriteMixFilter.SONGS
        val includeAlbums = filter == FavoriteMixFilter.ALL || filter == FavoriteMixFilter.ALBUMS
        val includePlaylists = filter == FavoriteMixFilter.ALL || filter == FavoriteMixFilter.PLAYLISTS

        when (selectedSource) {
            AccountSource.SPOTIFY -> {
                if (includeSongs) {
                    spotifyLikedTracks.forEachIndexed { idx, track ->
                        list.add(UnifiedFavoriteEntry.SpotifySongEntry(track, idx, spotifyLikedTracks))
                    }
                }
                if (includeAlbums) {
                    spotifySavedAlbums.forEach { list.add(UnifiedFavoriteEntry.SpotifyAlbumEntry(it)) }
                }
                if (includePlaylists) {
                    spotifyPlaylists.forEach { list.add(UnifiedFavoriteEntry.SpotifyPlaylistEntry(it)) }
                }
            }

            AccountSource.YT_MUSIC -> {
                if (includeSongs) {
                    ytLikedSongs.forEachIndexed { idx, song ->
                        list.add(UnifiedFavoriteEntry.LocalSongEntry(song, idx, ytLikedSongs))
                    }
                }
                if (includeAlbums) {
                    ytLikedAlbums.forEach { list.add(UnifiedFavoriteEntry.AlbumEntry(it)) }
                }
                if (includePlaylists) {
                    ytPlaylists.forEach { list.add(UnifiedFavoriteEntry.RemotePlaylistEntry(it)) }
                }
            }

            AccountSource.LOCAL -> {
                if (includeSongs) {
                    localLikedSongs.forEachIndexed { idx, song ->
                        list.add(UnifiedFavoriteEntry.LocalSongEntry(song, idx, localLikedSongs))
                    }
                }
                if (includeAlbums) {
                    localFavoriteAlbums.forEach { list.add(UnifiedFavoriteEntry.AlbumEntry(it)) }
                }
                if (includePlaylists) {
                    localFavoritePlaylists.forEach { list.add(UnifiedFavoriteEntry.LocalPlaylistEntry(it)) }
                    remoteFavoritePlaylists.forEach { list.add(UnifiedFavoriteEntry.RemotePlaylistEntry(it)) }
                }
            }

            AccountSource.ADD_ACCOUNT -> Unit
        }
        list
    }

    val songListForPlayAll = when (selectedSource) {
        AccountSource.YT_MUSIC -> ytLikedSongs
        AccountSource.LOCAL -> localLikedSongs
        else -> emptyList()
    }

    Column(Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(FavoriteMixFilter.entries, key = { it.name }) { itemFilter ->
                val isSelected = filter == itemFilter
                FilterChip(
                    selected = isSelected,
                    onClick = { filter = itemFilter },
                    label = { Text(itemFilter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = activeAccent,
                        selectedLabelColor = if (selectedSource == AccountSource.SPOTIFY) Color.Black else Color.White,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
            if ((selectedSource == AccountSource.SPOTIFY && spotifyLikedTracks.isNotEmpty()) || songListForPlayAll.isNotEmpty()) {
                item(key = "uf_play_all") {
                    TextButton(
                        onClick = {
                            if (selectedSource == AccountSource.SPOTIFY) {
                                onPlaySpotifyTracks(spotifyLikedTracks, 0, false)
                            } else {
                                onPlayAllSongs(songListForPlayAll)
                            }
                        }
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Putar Lagu", color = activeAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (selectedSource == AccountSource.YT_MUSIC && ytLoggedIn) {
                item(key = "uf_sync_yt") {
                    IconButton(onClick = onSyncYtMusic, enabled = !isYtSyncing, modifier = Modifier.size(36.dp)) {
                        if (isYtSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan YT Music", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else if (selectedSource == AccountSource.SPOTIFY && spotifyLoggedIn) {
                item(key = "uf_sync_sp") {
                    IconButton(onClick = onSyncSpotify, enabled = !isSpotifySyncing, modifier = Modifier.size(36.dp)) {
                        if (isSpotifySyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF1DB954))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan Spotify", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = when (selectedSource) {
                        AccountSource.SPOTIFY -> "Belum ada lagu, album, atau playlist di akun Spotify."
                        AccountSource.YT_MUSIC -> "Belum ada lagu, album, atau playlist favorit di YT Music."
                        AccountSource.LOCAL -> "Belum ada lagu, album, atau playlist favorit."
                        AccountSource.ADD_ACCOUNT -> ""
                    },
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 6.dp,
                    end = 16.dp,
                    bottom = 6.dp + LocalFloatingBottomInset.current
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.stableKey }) { entry ->
                    when (entry) {
                        is UnifiedFavoriteEntry.LocalSongEntry -> UnifiedFavoriteSongRow(
                            song = entry.song,
                            badgeLabel = entry.badgeLabel,
                            isPlaying = entry.song.videoId == activeVideoId,
                            isLiked = entry.song.videoId in likedIds || selectedSource == AccountSource.YT_MUSIC,
                            isDownloaded = entry.song.videoId in cachedIds,
                            isDownloading = entry.song.videoId in downloadingIds,
                            isInQueue = entry.song.videoId in removableQueueIds,
                            onClick = { onPlaySong(entry.allSongs, entry.indexInSongs) },
                            onPlayAfterThis = { onPlayAfterThis(entry.song) },
                            onPlayNext = { onPlayNext(entry.song) },
                            onAddToQueue = { onAddToQueue(entry.song) },
                            onRemoveFromQueue = { onRemoveFromQueue(entry.song) },
                            onToggleLike = { onToggleLike(entry.song) },
                            onAddToPlaylist = { onAddToPlaylist(entry.song) },
                            onDownload = { onDownloadSong(entry.song) },
                            onRemoveDownload = { onRemoveDownload(entry.song) },
                            onOpenArtist = { onOpenArtist(entry.song) }
                        )

                        is UnifiedFavoriteEntry.SpotifySongEntry -> SpotifyTrackRow(
                            track = entry.track,
                            isResolving = resolvingSpotifyTrackId == entry.track.id,
                            isPlaying = isSpotifyTrackPlaying(entry.track, activeSong),
                            objectTypeBadge = entry.badgeLabel,
                            horizontalPadding = 0.dp,
                            onClick = { onPlaySpotifyTracks(entry.allTracks, entry.indexInTracks, false) },
                            onPlayAfterThis = { onPlaySpotifyTrackAfterThis(entry.track) },
                            onAddToQueue = { onAddSpotifyTrackToQueue(entry.track) },
                            onStartRadio = { onStartSpotifyTrackRadio(entry.track) },
                            onAddToPlaylist = { onAddSpotifyTrackToPlaylist(entry.track) },
                            onDownload = { onDownloadSpotifyTrack(entry.track) }
                        )

                        is UnifiedFavoriteEntry.AlbumEntry -> UnifiedFavoriteCollectionCard(
                            title = entry.album.title,
                            subtitle = listOfNotNull(
                                entry.album.artistName.takeIf { it.isNotBlank() },
                                entry.album.yearOrType.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            thumbnailUrl = entry.album.thumbnailUrl,
                            badgeLabel = entry.badgeLabel,
                            fallbackIconRes = R.drawable.ic_album,
                            fallbackTint = AccentCoral,
                            onClick = { onOpenAlbum(entry.album) }
                        )

                        is UnifiedFavoriteEntry.SpotifyAlbumEntry -> UnifiedFavoriteCollectionCard(
                            title = entry.album.title,
                            subtitle = listOfNotNull(
                                entry.album.artistName.takeIf { it.isNotBlank() },
                                entry.album.year.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            thumbnailUrl = entry.album.thumbnailUrl,
                            badgeLabel = entry.badgeLabel,
                            fallbackIconRes = R.drawable.ic_spotify,
                            fallbackTint = Color(0xFF1DB954),
                            onClick = { onOpenSpotifyAlbum(entry.album) }
                        )

                        is UnifiedFavoriteEntry.LocalPlaylistEntry -> {
                            val coverSong = entry.playlist.songs.firstOrNull()?.toSong()
                            UnifiedFavoriteCollectionCard(
                                title = entry.playlist.playlist.name,
                                subtitle = "${entry.playlist.songs.size} lagu",
                                thumbnailUrl = coverSong?.thumbnailForSize(200).orEmpty(),
                                badgeLabel = entry.badgeLabel,
                                fallbackIconRes = R.drawable.ic_library_music,
                                fallbackTint = AccentCoral,
                                isFavorite = entry.playlist.playlist.isFavorite,
                                onToggleFavorite = {
                                    onToggleFavoriteLocalPlaylist(
                                        entry.playlist.playlist.id,
                                        entry.playlist.playlist.isFavorite
                                    )
                                },
                                onClick = { onSelectLocalPlaylist(entry.playlist.playlist.id) }
                            )
                        }

                        is UnifiedFavoriteEntry.RemotePlaylistEntry -> UnifiedFavoriteCollectionCard(
                            title = entry.playlist.title,
                            subtitle = entry.playlist.subtitle.ifBlank { "Playlist YouTube Music" },
                            thumbnailUrl = entry.playlist.thumbnailUrl,
                            badgeLabel = entry.badgeLabel,
                            fallbackIconRes = R.drawable.ic_library_music,
                            fallbackTint = AccentCoral,
                            isFavorite = entry.playlist.browseId in favoriteRemotePlaylistIds,
                            onToggleFavorite = { onToggleFavoriteRemotePlaylist(entry.playlist) },
                            onClick = { onOpenRemotePlaylist(entry.playlist) }
                        )

                        is UnifiedFavoriteEntry.SpotifyPlaylistEntry -> UnifiedFavoriteCollectionCard(
                            title = entry.playlist.title,
                            subtitle = listOfNotNull(
                                entry.playlist.ownerName.takeIf { it.isNotBlank() },
                                entry.playlist.trackCount.takeIf { it > 0 }?.let { "$it lagu" }
                            ).joinToString(" · "),
                            thumbnailUrl = entry.playlist.thumbnailUrl,
                            badgeLabel = entry.badgeLabel,
                            fallbackIconRes = R.drawable.ic_spotify,
                            fallbackTint = Color(0xFF1DB954),
                            onClick = { onOpenSpotifyPlaylist(entry.playlist) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedFavoriteSongRow(
    song: Song,
    badgeLabel: String,
    isPlaying: Boolean,
    isLiked: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isInQueue: Boolean,
    onClick: () -> Unit,
    onPlayAfterThis: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemoveFromQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onOpenArtist: () -> Unit
) {
    var actionSheetOpen by remember { mutableStateOf(false) }

    if (actionSheetOpen) {
        SongActionSheet(
            song = song,
            isLiked = isLiked,
            isInQueue = isInQueue,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDismiss = { actionSheetOpen = false },
            onPlayAfterThis = onPlayAfterThis,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onRemoveFromQueue = if (isInQueue) onRemoveFromQueue else null,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onOpenArtist = if (!song.artist.equals("Unknown Artist", ignoreCase = true)) onOpenArtist else null,
            onDownload = if (song.isLocalFile) null else onDownload,
            onRemoveDownload = if (song.isLocalFile) null else onRemoveDownload
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (isPlaying) AccentCoral.copy(alpha = 0.16f) else SurfaceDark,
        border = if (isPlaying) BorderStroke(1.dp, AccentCoral.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song = song, decodeSizePx = 200, displaySize = 50.dp, cornerRadius = 8.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaying) {
                        Icon(
                            painter = painterResource(R.drawable.ic_volume_up),
                            contentDescription = "Sedang diputar",
                            tint = AccentCoral,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isPlaying) AccentCoral else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FavoriteTypeBadge(label = badgeLabel, tint = AccentCoral)
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            IconButton(onClick = { actionSheetOpen = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opsi lagu", tint = TextSecondary)
            }
        }
    }
}

@Composable
private fun UnifiedFavoriteCollectionCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String,
    badgeLabel: String,
    fallbackIconRes: Int,
    fallbackTint: Color,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(fallbackIconRes),
                    contentDescription = null,
                    tint = fallbackTint,
                    modifier = Modifier.size(22.dp)
                )
                if (thumbnailUrl.isNotBlank()) {
                    val req = remember(thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(thumbnailUrl)
                            .size(Size(180, 180))
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FavoriteTypeBadge(label = badgeLabel, tint = fallbackTint)
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
            if (isFavorite != null && onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favoritkan",
                        tint = if (isFavorite) AccentCoral else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteTypeBadge(
    label: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = tint.copy(alpha = 0.18f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun SpotifyHomeFeedContent(
    spotifyState: com.zukatune.app.ui.SpotifyUiState,
    activeSong: Song?,
    onRefreshSpotifyHome: () -> Unit,
    onPlayTracks: (List<SpotifyTrack>, Int, Boolean, Boolean) -> Unit,
    onPlayTrackAfterThis: (SpotifyTrack) -> Unit,
    onAddTrackToQueue: (SpotifyTrack) -> Unit,
    onStartTrackRadio: (SpotifyTrack) -> Unit,
    onAddTrackToPlaylist: (SpotifyTrack) -> Unit,
    onDownloadTrack: (SpotifyTrack) -> Unit,
    onOpenPlaylist: (SpotifyPlaylist) -> Unit,
    onOpenAlbum: (SpotifyAlbum) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val context = LocalContext.current
    val spotifyGreen = Color(0xFF1DB954)

    val shortcutSection = remember(spotifyState.homeFeed.sections) {
        spotifyState.homeFeed.sections.firstOrNull { it.isShortcuts && it.items.isNotEmpty() }
    }
    val dynamicHomeSections = remember(spotifyState.homeFeed.sections) {
        spotifyState.homeFeed.sections.filter { !it.isShortcuts && it.items.isNotEmpty() }
    }
    val speedDialTracks = remember(spotifyState.recentlyPlayed, spotifyState.topTracks, spotifyState.likedTracks) {
        (spotifyState.recentlyPlayed + spotifyState.topTracks + spotifyState.likedTracks)
            .distinctBy { it.id }
            .take(18)
    }
    val shelfTracks = remember(spotifyState.topTracks, spotifyState.likedTracks, spotifyState.recentlyPlayed) {
        (spotifyState.topTracks + spotifyState.likedTracks + spotifyState.recentlyPlayed)
            .distinctBy { it.id }
            .take(24)
    }
    val mergedArtists = remember(spotifyState.topArtists, spotifyState.followedArtists) {
        (spotifyState.topArtists + spotifyState.followedArtists)
            .distinctBy { it.id.ifBlank { it.name.lowercase() } }
    }
    val hasAnyContent = shortcutSection != null ||
        dynamicHomeSections.isNotEmpty() ||
        speedDialTracks.isNotEmpty() ||
        spotifyState.newReleases.isNotEmpty() ||
        spotifyState.playlists.isNotEmpty() ||
        spotifyState.savedAlbums.isNotEmpty() ||
        mergedArtists.isNotEmpty()

    val headerTitle = remember(spotifyState.homeFeed.greeting, shortcutSection, speedDialTracks) {
        when {
            spotifyState.homeFeed.greeting.isNotBlank() -> spotifyState.homeFeed.greeting
            shortcutSection == null && speedDialTracks.isNotEmpty() -> "Terakhir Diputar"
            else -> "Beranda Spotify"
        }
    }
    val showSpeedDialHeading = spotifyState.homeFeed.greeting.isNotBlank() || shortcutSection != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalFloatingBottomInset.current)
    ) {
        item(key = "sp_home_hdr") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = spotifyGreen.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "Spotify",
                            style = MaterialTheme.typography.labelSmall,
                            color = spotifyGreen,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (spotifyState.isLoadingHome && hasAnyContent) {
                    CircularProgressIndicator(
                        color = spotifyGreen,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp)
                    )
                } else {
                    IconButton(onClick = onRefreshSpotifyHome, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang beranda Spotify",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (spotifyState.isLoadingHome && !hasAnyContent) {
            item(key = "sp_home_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = spotifyGreen)
                }
            }
        } else if (spotifyState.homeError != null && !hasAnyContent) {
            item(key = "sp_home_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = spotifyState.homeError,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefreshSpotifyHome) {
                        Text("Coba Lagi", color = spotifyGreen)
                    }
                }
            }
        } else {
            if (shortcutSection != null) {
                item(key = "sp_home_shortcuts") {
                    SpotifyHomeShortcutsGrid(
                        items = shortcutSection.items.take(6),
                        spotifyGreen = spotifyGreen,
                        onOpenPlaylist = onOpenPlaylist,
                        onOpenAlbum = onOpenAlbum,
                        onOpenArtist = onOpenArtist,
                        onPlayTrack = { track -> onPlayTracks(listOf(track), 0, false, false) }
                    )
                }
            }

            if (speedDialTracks.isNotEmpty()) {
                item(key = "sp_speed_dial") {
                    val pages = remember(speedDialTracks) { speedDialTracks.chunked(9) }
                    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        if (showSpeedDialHeading) {
                            HomeShelfSectionHeader(title = "Terakhir Diputar")
                        }
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { pageIdx ->
                            val pageItems = pages[pageIdx]
                            val rows = remember(pageItems) { pageItems.chunked(3) }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { track ->
                                            val isActive = isSpotifyTrackPlaying(track, activeSong)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .then(
                                                        if (isActive) {
                                                            Modifier.border(2.dp, spotifyGreen, RoundedCornerShape(10.dp))
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .clickable {
                                                        val startIdx = speedDialTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                                        onPlayTracks(speedDialTracks, startIdx, false, false)
                                                    }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .background(SurfaceElevated),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_spotify),
                                                        contentDescription = null,
                                                        tint = spotifyGreen.copy(alpha = 0.6f),
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                    if (track.thumbnailUrl.isNotBlank()) {
                                                        val req = remember(track.thumbnailUrl) {
                                                            ImageRequest.Builder(context)
                                                                .data(track.thumbnailUrl)
                                                                .size(Size(240, 240))
                                                                .build()
                                                        }
                                                        AsyncImage(
                                                            model = req,
                                                            contentDescription = track.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.matchParentSize()
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    Color.Transparent,
                                                                    Color.Black.copy(alpha = 0.25f),
                                                                    Color.Black.copy(alpha = 0.86f)
                                                                )
                                                            )
                                                        )
                                                )
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isActive) spotifyGreen else Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(horizontal = 7.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        if (pages.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(pages.size) { dotIdx ->
                                    val selected = pagerState.currentPage == dotIdx
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .size(if (selected) 7.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) spotifyGreen else TextSecondary.copy(alpha = 0.4f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (shelfTracks.isNotEmpty()) {
                item(key = "sp_song_columns") {
                    val columns = remember(shelfTracks) { shelfTracks.chunked(4) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        HomeShelfSectionHeader(
                            title = "Lagu Teratas & Disukai",
                            actionLabel = if (shelfTracks.size > 1) "Putar semua" else null,
                            onActionClick = { onPlayTracks(shelfTracks, 0, false, false) }
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val colWidth = (maxWidth * 0.86f).coerceIn(268.dp, 348.dp)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(columns, key = { idx, _ -> "sp_col_$idx" }) { colIdx, colTracks ->
                                    Column(
                                        modifier = Modifier.width(colWidth),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        colTracks.forEachIndexed { rowIdx, track ->
                                            val globalIdx = colIdx * 4 + rowIdx
                                            SpotifyTrackRow(
                                                track = track,
                                                isResolving = spotifyState.resolvingTrackId == track.id,
                                                isPlaying = isSpotifyTrackPlaying(track, activeSong),
                                                horizontalPadding = 0.dp,
                                                onClick = { onPlayTracks(shelfTracks, globalIdx, false, false) },
                                                onPlayAfterThis = { onPlayTrackAfterThis(track) },
                                                onAddToQueue = { onAddTrackToQueue(track) },
                                                onStartRadio = { onStartTrackRadio(track) },
                                                onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                                onDownload = { onDownloadTrack(track) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                dynamicHomeSections,
                key = { idx, sec -> "sp_hsec_${idx}_${sec.id}" }
            ) { idx, section ->
                SpotifyDynamicHomeSectionRow(
                    sectionKey = "sec_${idx}_${section.id}",
                    section = section,
                    activeSong = activeSong,
                    spotifyGreen = spotifyGreen,
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onPlayTracks = onPlayTracks
                )
            }

            if (spotifyState.newReleases.isNotEmpty()) {
                item(key = "sp_new_releases") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        HomeShelfSectionHeader(title = "Rilis Terbaru")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(spotifyState.newReleases, key = { "sph_rel_${it.id}" }) { alb ->
                                val mapped = ArtistAlbum(
                                    browseId = alb.id,
                                    title = alb.title,
                                    yearOrType = alb.year,
                                    thumbnailUrl = alb.thumbnailUrl,
                                    artistName = alb.artistName
                                )
                                AlbumCard(
                                    album = mapped,
                                    showArtistName = true,
                                    onClick = { onOpenAlbum(alb) },
                                    modifier = Modifier.width(140.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (spotifyState.savedAlbums.isNotEmpty()) {
                item(key = "sp_albums_carousel") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        HomeShelfSectionHeader(title = "Album Tersimpan")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(spotifyState.savedAlbums, key = { "sph_alb_${it.id}" }) { alb ->
                                val mapped = ArtistAlbum(
                                    browseId = alb.id,
                                    title = alb.title,
                                    yearOrType = alb.year,
                                    thumbnailUrl = alb.thumbnailUrl,
                                    artistName = alb.artistName
                                )
                                AlbumCard(
                                    album = mapped,
                                    showArtistName = true,
                                    onClick = { onOpenAlbum(alb) },
                                    modifier = Modifier.width(140.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (mergedArtists.isNotEmpty()) {
                item(key = "sp_artists_carousel") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        HomeShelfSectionHeader(title = "Artis Favorit & Diikuti")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(mergedArtists, key = { "sph_art_${it.id}" }) { art ->
                                Column(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenArtist(art.name) }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    ArtistAvatar(
                                        name = art.name,
                                        thumbnailUrl = art.thumbnailUrl,
                                        sizeDp = 76.dp
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = art.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (spotifyState.playlists.isNotEmpty()) {
                item(key = "sp_playlists_carousel") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        HomeShelfSectionHeader(title = "Playlist Spotify Kamu")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(spotifyState.playlists, key = { "sph_pl_${it.id}" }) { pl ->
                                SpotifyHomePlaylistCard(
                                    playlist = pl,
                                    spotifyGreen = spotifyGreen,
                                    onClick = { onOpenPlaylist(pl) }
                                )
                            }
                        }
                    }
                }
            }

            if (!hasAnyContent) {
                item(key = "sp_home_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Beranda Spotify belum memuat data.",
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onRefreshSpotifyHome) {
                            Text("Muat Ulang", color = spotifyGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyHomeShortcutsGrid(
    items: List<SpotifyHomeItem>,
    spotifyGreen: Color,
    onOpenPlaylist: (SpotifyPlaylist) -> Unit,
    onOpenAlbum: (SpotifyAlbum) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayTrack: (SpotifyTrack) -> Unit
) {
    val context = LocalContext.current
    val rows = remember(items) { items.chunked(2) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    val title = when (item) {
                        is SpotifyHomeItem.PlaylistItem -> item.playlist.title
                        is SpotifyHomeItem.AlbumItem -> item.album.title
                        is SpotifyHomeItem.ArtistItem -> item.artist.name
                        is SpotifyHomeItem.TrackItem -> item.track.title
                    }
                    val thumb = when (item) {
                        is SpotifyHomeItem.PlaylistItem -> item.playlist.thumbnailUrl
                        is SpotifyHomeItem.AlbumItem -> item.album.thumbnailUrl
                        is SpotifyHomeItem.ArtistItem -> item.artist.thumbnailUrl
                        is SpotifyHomeItem.TrackItem -> item.track.thumbnailUrl
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceElevated,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                when (item) {
                                    is SpotifyHomeItem.PlaylistItem -> onOpenPlaylist(item.playlist)
                                    is SpotifyHomeItem.AlbumItem -> onOpenAlbum(item.album)
                                    is SpotifyHomeItem.ArtistItem -> onOpenArtist(item.artist.name)
                                    is SpotifyHomeItem.TrackItem -> onPlayTrack(item.track)
                                }
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(SurfaceDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_spotify),
                                    contentDescription = null,
                                    tint = spotifyGreen.copy(alpha = 0.7f),
                                    modifier = Modifier.size(22.dp)
                                )
                                if (thumb.isNotBlank()) {
                                    val req = remember(thumb) {
                                        ImageRequest.Builder(context)
                                            .data(thumb)
                                            .size(Size(160, 160))
                                            .build()
                                    }
                                    AsyncImage(
                                        model = req,
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SpotifyDynamicHomeSectionRow(
    sectionKey: String,
    section: SpotifyHomeSection,
    activeSong: Song?,
    spotifyGreen: Color,
    onOpenPlaylist: (SpotifyPlaylist) -> Unit,
    onOpenAlbum: (SpotifyAlbum) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayTracks: (List<SpotifyTrack>, Int, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sectionTracks = remember(section.items) {
        section.items.filterIsInstance<SpotifyHomeItem.TrackItem>().map { it.track }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        HomeShelfSectionHeader(title = section.title)
        if (section.subtitle.isNotBlank()) {
            Text(
                text = section.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                section.items,
                key = { itemIdx, item -> "sph_${sectionKey}_${itemIdx}_${item.stableId}" }
            ) { _, item ->
                when (item) {
                    is SpotifyHomeItem.PlaylistItem -> {
                        SpotifyHomePlaylistCard(
                            playlist = item.playlist,
                            spotifyGreen = spotifyGreen,
                            onClick = { onOpenPlaylist(item.playlist) }
                        )
                    }

                    is SpotifyHomeItem.AlbumItem -> {
                        val alb = item.album
                        val mapped = ArtistAlbum(
                            browseId = alb.id,
                            title = alb.title,
                            yearOrType = alb.year,
                            thumbnailUrl = alb.thumbnailUrl,
                            artistName = alb.artistName
                        )
                        AlbumCard(
                            album = mapped,
                            showArtistName = true,
                            onClick = { onOpenAlbum(alb) },
                            modifier = Modifier.width(140.dp)
                        )
                    }

                    is SpotifyHomeItem.ArtistItem -> {
                        val art = item.artist
                        Column(
                            modifier = Modifier
                                .width(100.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenArtist(art.name) }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ArtistAvatar(
                                name = art.name,
                                thumbnailUrl = art.thumbnailUrl,
                                sizeDp = 92.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = art.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is SpotifyHomeItem.TrackItem -> {
                        val track = item.track
                        val isActive = isSpotifyTrackPlaying(track, activeSong)
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val startIdx = sectionTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    val queue = if (sectionTracks.isNotEmpty()) sectionTracks else listOf(track)
                                    onPlayTracks(queue, startIdx, false, false)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceElevated)
                                    .then(
                                        if (isActive) {
                                            Modifier.border(2.dp, spotifyGreen, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_spotify),
                                    contentDescription = null,
                                    tint = spotifyGreen,
                                    modifier = Modifier.size(32.dp)
                                )
                                if (track.thumbnailUrl.isNotBlank()) {
                                    val req = remember(track.thumbnailUrl) {
                                        ImageRequest.Builder(context)
                                            .data(track.thumbnailUrl)
                                            .size(Size(280, 280))
                                            .build()
                                    }
                                    AsyncImage(
                                        model = req,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) spotifyGreen else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyHomePlaylistCard(
    playlist: SpotifyPlaylist,
    spotifyGreen: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_spotify),
                contentDescription = null,
                tint = spotifyGreen,
                modifier = Modifier.size(32.dp)
            )
            if (playlist.thumbnailUrl.isNotBlank()) {
                val req = remember(playlist.thumbnailUrl) {
                    ImageRequest.Builder(context)
                        .data(playlist.thumbnailUrl)
                        .size(Size(280, 280))
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val meta = when {
            playlist.description.isNotBlank() -> playlist.description
            playlist.ownerName.isNotBlank() -> playlist.ownerName
            playlist.trackCount > 0 -> "${playlist.trackCount} lagu"
            else -> "Playlist Spotify"
        }
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeviceAudioPermissionCard(
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, AccentCoral.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = AccentCoral,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Akses Folder Audio Perangkat",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Text(
                text = "Izinkan akses audio perangkat agar ZukaTune dapat menampilkan folder musik lokal Anda.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Button(
                onClick = onGrant,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCoral)
            ) {
                Text("Izinkan Akses Audio")
            }
        }
    }
}

@Composable
private fun DeviceFolderCardRow(
    folder: DeviceAudioFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val coverSong = folder.songs.firstOrNull { it.thumbnailUrl.isNotBlank() }
            if (coverSong != null) {
                CoverArt(song = coverSong, decodeSizePx = 200, displaySize = 52.dp, cornerRadius = 8.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = AccentCoral,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.relativePath} · ${folder.songs.size} lagu",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LocalPlaylistCardRow(
    item: PlaylistWithSongs,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
    onSync: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm && onDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Playlist?",
            message = "Hapus playlist \"${item.playlist.name}\" (${item.songs.size} lagu)? Tindakan ini tidak dapat dibatalkan.",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val coverSong = item.songs.firstOrNull()?.toSong()
            if (coverSong != null) {
                CoverArt(song = coverSong, decodeSizePx = 200, displaySize = 52.dp, cornerRadius = 8.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_library_music),
                        contentDescription = null,
                        tint = AccentCoral
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.playlist.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.songs.size} lagu",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (onSync != null) {
                IconButton(onClick = onSync) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Sinkronkan playlist",
                        tint = TextSecondary
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.playlist.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favoritkan playlist",
                    tint = if (item.playlist.isFavorite) AccentCoral else TextSecondary
                )
            }
            if (onDelete != null) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus playlist", tint = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun MeTabContent(
    selectedSource: AccountSource,
    onSelectSource: (AccountSource) -> Unit,
    ytSession: com.zukatune.app.data.auth.AuthSession?,
    isYtSyncing: Boolean,
    ytStatusMessage: String?,
    ytExpired: Boolean,
    onConnectYtMusic: () -> Unit,
    onSyncYtMusic: () -> Unit,
    onLogoutYtMusic: () -> Unit,
    spotifyLoggedIn: Boolean,
    spotifyDisplayName: String?,
    spotifyEmailOrHandle: String?,
    spotifyAvatarUrl: String?,
    isSpotifySyncing: Boolean,
    spotifyStatusMessage: String?,
    onConnectSpotify: () -> Unit,
    onSyncSpotify: () -> Unit,
    onLogoutSpotify: () -> Unit,
    localFavCount: Int,
    localPlaylistCount: Int,
    deviceFolderCount: Int = 0,
    deviceAudioCount: Int = 0,
    offlineSongs: List<Song>,
    localPlaylists: List<PlaylistWithSongs>,
    deviceAudioState: com.zukatune.app.ui.DeviceAudioUiState,
    usageBytes: Long,
    limitMb: Int,
    adaptiveCacheEnabled: Boolean,
    activeVideoId: String?,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onOpenRecap: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRefreshDeviceFolders: () -> Unit,
    onOpenDeviceFolder: (DeviceAudioFolder) -> Unit,
    onCreateLocalPlaylist: () -> Unit,
    onSelectLocalPlaylist: (Long) -> Unit,
    onToggleFavoriteLocalPlaylist: (Long, Boolean) -> Unit,
    onDeleteLocalPlaylist: (Long) -> Unit,
    onSyncLocalPlaylist: (PlaylistWithSongs) -> Unit = {},
    onPlayAllOffline: (List<Song>) -> Unit,
    onPlayOfflineSong: (List<Song>, Int) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp + LocalFloatingBottomInset.current)
    ) {
        item(key = "me_account_slider") {
            AccountCardSliderSection(
                selectedSource = selectedSource,
                onSelectSource = onSelectSource,
                ytSession = ytSession,
                isYtSyncing = isYtSyncing,
                ytStatusMessage = ytStatusMessage,
                ytExpired = ytExpired,
                onConnectYtMusic = onConnectYtMusic,
                onSyncYtMusic = onSyncYtMusic,
                onLogoutYtMusic = onLogoutYtMusic,
                spotifyLoggedIn = spotifyLoggedIn,
                spotifyDisplayName = spotifyDisplayName,
                spotifyEmailOrHandle = spotifyEmailOrHandle,
                spotifyAvatarUrl = spotifyAvatarUrl,
                isSpotifySyncing = isSpotifySyncing,
                spotifyStatusMessage = spotifyStatusMessage,
                onConnectSpotify = onConnectSpotify,
                onSyncSpotify = onSyncSpotify,
                onLogoutSpotify = onLogoutSpotify,
                localFavCount = localFavCount,
                localPlaylistCount = localPlaylistCount,
                offlineSongCount = offlineSongs.size,
                deviceFolderCount = deviceFolderCount,
                deviceAudioCount = deviceAudioCount
            )
            Spacer(Modifier.height(10.dp))
        }

        item(key = "me_recap_banner") {
            RecapBannerCard(onClick = onOpenRecap)
            Spacer(Modifier.height(10.dp))
        }

        item(key = "me_local_menu_header") {
            HorizontalDivider(color = DividerSubtle, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Text(
                text = "Menu Lokal",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AccentCoral,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        item(key = "me_dev_folders_hdr") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Folder Perangkat (${deviceAudioState.folders.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (deviceAudioState.hasPermission) {
                    IconButton(
                        onClick = onRefreshDeviceFolders,
                        enabled = !deviceAudioState.isScanning,
                        modifier = Modifier.size(34.dp)
                    ) {
                        if (deviceAudioState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AccentCoral
                            )
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Pindai ulang folder",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!deviceAudioState.hasPermission) {
            item(key = "me_dev_perm_card") {
                DeviceAudioPermissionCard(
                    onGrant = onRequestAudioPermission,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        } else if (deviceAudioState.isScanning && deviceAudioState.folders.isEmpty()) {
            item(key = "me_dev_scanning") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentCoral, modifier = Modifier.size(24.dp))
                }
            }
        } else if (deviceAudioState.folders.isEmpty()) {
            item(key = "me_dev_empty") {
                Text(
                    text = "Tidak ada folder audio ditemukan di penyimpanan perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        } else {
            items(deviceAudioState.folders, key = { "me_devfold_${it.id}" }) { folder ->
                DeviceFolderCardRow(
                    folder = folder,
                    onClick = { onOpenDeviceFolder(folder) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        item(key = "me_local_pl_header") {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playlist Buatan Lokal (${localPlaylists.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                TextButton(onClick = onCreateLocalPlaylist) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Baru", color = AccentCoral)
                }
            }
        }

        if (localPlaylists.isEmpty()) {
            item(key = "me_local_pl_empty") {
                Text(
                    text = "Belum ada playlist buatan lokal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        } else {
            items(localPlaylists, key = { "me_lpl_${it.playlist.id}" }) { item ->
                LocalPlaylistCardRow(
                    item = item,
                    onClick = { onSelectLocalPlaylist(item.playlist.id) },
                    onToggleFavorite = {
                        onToggleFavoriteLocalPlaylist(item.playlist.id, item.playlist.isFavorite)
                    },
                    onDelete = { onDeleteLocalPlaylist(item.playlist.id) },
                    onSync = if (item.songs.isNotEmpty()) ({ onSyncLocalPlaylist(item) }) else null,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        item(key = "me_offline_spacer") {
            Spacer(Modifier.height(6.dp))
        }

        offlineSongsSection(
            songs = offlineSongs,
            usageBytes = usageBytes,
            limitMb = limitMb,
            adaptiveCacheEnabled = adaptiveCacheEnabled,
            activeVideoId = activeVideoId,
            likedIds = likedIds,
            downloadingIds = downloadingIds,
            removableQueueIds = removableQueueIds,
            onPlayAll = onPlayAllOffline,
            onPlaySong = onPlayOfflineSong,
            onPlayAfterThis = onPlayAfterThis,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onRemoveFromQueue = onRemoveFromQueue,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onRemoveDownload = onRemoveDownload,
            onOpenArtist = onOpenArtist
        )
    }
}

@Composable
private fun RecapBannerCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            AccentCoral.copy(alpha = 0.28f),
                            SurfaceElevated
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentCoral.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_auto_awesome),
                        contentDescription = null,
                        tint = AccentCoral,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Recap Musikmu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Lihat artis teratas, lagu terfavorit & total jam putar →",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

private fun LazyListScope.offlineSongsSection(
    songs: List<Song>,
    usageBytes: Long,
    limitMb: Int,
    adaptiveCacheEnabled: Boolean,
    activeVideoId: String?,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onPlayAll: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit
) {
    val limitLabel = when {
        limitMb <= 0 -> "0 MB"
        limitMb % 1000 == 0 -> "${limitMb / 1000} GB"
        limitMb >= 1000 -> String.format(java.util.Locale.US, "%.1f GB", limitMb / 1000.0)
        else -> "$limitMb MB"
    }
    item(key = "offline_header") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lagu Offline (${songs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (songs.isNotEmpty()) {
                    Button(
                        onClick = { onPlayAll(songs) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Putar")
                    }
                }
            }
            Text(
                text = when {
                    limitMb <= 0 -> "Cache nonaktif (0 MB). Naikkan batas cache di Pengaturan untuk menyimpan lagu."
                    adaptiveCacheEnabled -> "Cache terpakai ${formatBytes(usageBytes)} dari batas adaptif $limitLabel. Atur di Pengaturan."
                    else -> "Cache terpakai ${formatBytes(usageBytes)} dari $limitLabel. Atur batas & hapus cache di Pengaturan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (limitMb <= 0) AccentCoral else TextSecondary
            )
        }
    }
    if (songs.isEmpty()) {
        item(key = "offline_empty") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada lagu tersimpan. Tekan ikon unduh pada lagu atau putar lagu sampai selesai agar bisa diputar offline.",
                    color = TextSecondary
                )
            }
        }
    } else {
        itemsIndexed(songs, key = { _, s -> "offline_${s.videoId}" }) { idx, song ->
            SongRow(
                song = song,
                isPlaying = song.videoId == activeVideoId,
                isLiked = song.videoId in likedIds,
                onClick = { onPlaySong(songs, idx) },
                onPlayAfterThis = { onPlayAfterThis(song) },
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
                isInQueue = song.videoId in removableQueueIds,
                onRemoveFromQueue = { onRemoveFromQueue(song) },
                onToggleLike = { onToggleLike(song) },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onOpenArtist = { onOpenArtist(song) },
                isDownloaded = true,
                isDownloading = song.videoId in downloadingIds,
                onRemoveDownload = { onRemoveDownload(song) }
            )
        }
    }
}

@Composable
private fun RemotePlaylistRow(
    playlist: RemotePlaylist,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_library_music),
                    contentDescription = null,
                    tint = AccentCoral
                )
                if (playlist.thumbnailUrl.isNotBlank()) {
                    val req = remember(playlist.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(playlist.thumbnailUrl)
                            .size(Size(200, 200))
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (playlist.subtitle.isNotBlank()) {
                    Text(
                        text = playlist.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isFavorite != null && onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favoritkan playlist",
                        tint = if (isFavorite) AccentCoral else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun RemotePlaylistDetailContent(
    playlist: RemotePlaylist,
    songs: List<Song>,
    isLoading: Boolean,
    isFavorite: Boolean,
    isReordered: Boolean,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayCollectionAfterThis: () -> Unit,
    onAddCollectionToQueue: () -> Unit,
    onDownloadAll: () -> Unit,
    onReorderSongs: (Int, Int) -> Unit,
    onResetOrder: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        val fromIdx = songs.indexOfFirst { "rpl_${it.queueEntryId.ifBlank { it.videoId }}" == fromKey }
        val toIdx = songs.indexOfFirst { "rpl_${it.queueEntryId.ifBlank { it.videoId }}" == toKey }
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            onReorderSongs(fromIdx, toIdx)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isLoading) "Memuat lagu..." else "${songs.size} lagu · YT Music",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit",
                    tint = if (isFavorite) AccentCoral else TextSecondary
                )
            }
            if (songs.isNotEmpty()) {
                OutlinedButton(
                    onClick = onDownloadAll,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Unduh")
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Putar")
                }
            }
        }

        if (songs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onPlayCollectionAfterThis)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_queue_play_next), null, tint = AccentCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Putar Setelah Ini", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onAddCollectionToQueue)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_playlist_add), null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah ke Antrean", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                if (isReordered) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AccentCoral.copy(alpha = 0.20f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onResetOrder)
                    ) {
                        Text(
                            text = "Reset Urutan",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentCoral,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            if (songs.size > 1) {
                Text(
                    text = "Tahan & geser lagu untuk urutan sesi pemutaran ini",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentCoral)
                }
            }
            songs.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Playlist YT Music kosong atau tidak dapat dimuat.", color = TextSecondary)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = LocalFloatingBottomInset.current)
                ) {
                    itemsIndexed(
                        songs,
                        key = { _, s -> "rpl_${s.queueEntryId.ifBlank { s.videoId }}" }
                    ) { idx, song ->
                        val itemKey = "rpl_${song.queueEntryId.ifBlank { song.videoId }}"
                        ReorderableItem(reorderableState, key = itemKey) { isDragging ->
                            SongRow(
                                song = song,
                                isPlaying = song.videoId == activeVideoId,
                                isLiked = song.videoId in likedIds,
                                onClick = { onPlaySong(songs, idx) },
                                onPlayAfterThis = { onPlayAfterThis(song) },
                                onPlayNext = { onPlayNext(song) },
                                onAddToQueue = { onAddToQueue(song) },
                                isInQueue = song.videoId in removableQueueIds,
                                onRemoveFromQueue = { onRemoveFromQueue(song) },
                                onToggleLike = { onToggleLike(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                onOpenArtist = { onOpenArtist(song) },
                                isDownloaded = song.videoId in cachedIds,
                                isDownloading = song.videoId in downloadingIds,
                                onDownload = { onDownloadSong(song) },
                                onRemoveDownload = { onRemoveDownload(song) },
                                trailingDragModifier = with(this) { Modifier.draggableHandle() },
                                modifier = with(this) {
                                    Modifier
                                        .longPressDraggableHandle()
                                        .background(if (isDragging) SurfaceElevated else Color.Transparent)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    playlist: PlaylistWithSongs,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onPlayCollectionAfterThis: (List<Song>) -> Unit,
    onAddCollectionToQueue: (List<Song>) -> Unit,
    onDownloadAll: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit,
    onRemoveSong: (String) -> Unit,
    onReorderPersisted: (List<String>) -> Unit,
    onSyncPlaylist: (() -> Unit)? = null
) {
    val persistedSongs = remember(playlist) { playlist.songs.map { it.toSong() } }
    var workingSongs by remember(playlist.playlist.id, persistedSongs) { mutableStateOf(persistedSongs) }

    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        val fromIdx = workingSongs.indexOfFirst { "pl_${playlist.playlist.id}_${it.videoId}" == fromKey }
        val toIdx = workingSongs.indexOfFirst { "pl_${playlist.playlist.id}_${it.videoId}" == toKey }
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            val mutable = workingSongs.toMutableList()
            val moved = mutable.removeAt(fromIdx)
            mutable.add(toIdx, moved)
            workingSongs = mutable
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("${workingSongs.size} lagu", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (playlist.playlist.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (playlist.playlist.isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit",
                    tint = if (playlist.playlist.isFavorite) AccentCoral else TextSecondary
                )
            }
            if (workingSongs.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onDownloadAll(workingSongs) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Unduh")
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { onPlayAll(workingSongs) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Putar")
                }
            }
        }

        if (workingSongs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPlayCollectionAfterThis(workingSongs) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_queue_play_next), null, tint = AccentCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Putar Setelah Ini", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onAddCollectionToQueue(workingSongs) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_playlist_add), null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah ke Antrean", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                if (onSyncPlaylist != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceElevated,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onSyncPlaylist)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Refresh, null, tint = AccentCoral, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sinkronkan", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }
            if (workingSongs.size > 1) {
                Text(
                    text = "Tahan & geser lagu untuk simpan urutan permanen",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        if (workingSongs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Playlist kosong. Tambahkan lagu lewat menu titik tiga.", color = TextSecondary)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalFloatingBottomInset.current)
            ) {
                itemsIndexed(workingSongs, key = { _, s -> "pl_${playlist.playlist.id}_${s.videoId}" }) { idx, song ->
                    val itemKey = "pl_${playlist.playlist.id}_${song.videoId}"
                    ReorderableItem(reorderableState, key = itemKey) { isDragging ->
                        val persistDrag = {
                            onReorderPersisted(workingSongs.map { it.videoId })
                        }
                        SongRow(
                            song = song,
                            isPlaying = song.videoId == activeVideoId,
                            isLiked = song.videoId in likedIds,
                            onClick = { onPlaySong(workingSongs, idx) },
                            onPlayAfterThis = { onPlayAfterThis(song) },
                            onPlayNext = { onPlayNext(song) },
                            onAddToQueue = { onAddToQueue(song) },
                            isInQueue = song.videoId in removableQueueIds,
                            onRemoveFromQueue = { onRemoveFromQueue(song) },
                            onRemoveFromPlaylist = { onRemoveSong(song.videoId) },
                            onToggleLike = { onToggleLike(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                            onOpenArtist = { onOpenArtist(song) },
                            isDownloaded = song.videoId in cachedIds,
                            isDownloading = song.videoId in downloadingIds,
                            onDownload = { onDownloadSong(song) },
                            onRemoveDownload = { onRemoveDownload(song) },
                            trailingDragModifier = with(this) {
                                Modifier.draggableHandle(onDragStopped = persistDrag)
                            },
                            modifier = with(this) {
                                Modifier
                                    .longPressDraggableHandle(onDragStopped = persistDrag)
                                    .background(if (isDragging) SurfaceElevated else Color.Transparent)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun isSpotifyTrackPlaying(track: SpotifyTrack, activeSong: Song?): Boolean {
    if (activeSong == null) return false
    if (!activeSong.sourceTrackId.isNullOrBlank()) {
        return activeSong.sourceTrackId == track.id
    }
    val normTrackTitle = track.title.trim().lowercase()
    val normActiveTitle = activeSong.title.trim().lowercase()
    if (normTrackTitle.isBlank() || normTrackTitle != normActiveTitle) return false
    val normTrackArtist = track.artists.firstOrNull().orEmpty().ifBlank { track.artist }.trim().lowercase()
    val normActiveArtist = activeSong.artist.trim().lowercase()
    return normTrackArtist.isBlank() ||
        normTrackArtist in normActiveArtist ||
        normActiveArtist in normTrackArtist
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpotifyTrackRow(
    track: SpotifyTrack,
    isResolving: Boolean,
    isPlaying: Boolean = false,
    objectTypeBadge: String? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    onClick: () -> Unit,
    onPlayAfterThis: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val extraActions = LocalTrackExtraActions.current
    val spotifyGreen = Color(0xFF1DB954)
    var actionSheetOpen by remember { mutableStateOf(false) }
    val durationText = remember(track.durationMs) {
        val sec = (track.durationMs / 1000).coerceAtLeast(0)
        if (sec > 0) "%d:%02d".format(sec / 60, sec % 60) else ""
    }
    val previewSong = remember(track) {
        Song(
            videoId = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationSeconds = (track.durationMs / 1000).coerceAtLeast(0),
            thumbnailUrl = track.thumbnailUrl,
            sourceTrackId = track.id
        )
    }
    val effectiveShowInfo = onShowInfo ?: extraActions.onShowSongInfo?.let { cb -> { cb(previewSong) } }

    if (actionSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionSheetOpen = false },
            sheetState = sheetState,
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            tint = spotifyGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        if (track.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                                model = track.thumbnailUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = DividerSubtle, modifier = Modifier.padding(vertical = 6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            actionSheetOpen = false
                            onClick()
                        }
                        .padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PlayArrow, null, tint = spotifyGreen, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(16.dp))
                    Text("Putar Sekarang", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                }
                if (onStartRadio != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                onStartRadio()
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_auto_awesome), null, tint = AccentCoral, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Mulai Radio", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                            Text("Putar lagu acak dengan nuansa serupa", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                if (onPlayAfterThis != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                onPlayAfterThis()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_queue_play_next), null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Putar Setelah Ini", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
                if (onAddToQueue != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                onAddToQueue()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_playlist_add), null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Tambah ke Antrean", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
                if (onAddToPlaylist != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                onAddToPlaylist()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Tambah ke Playlist", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
                if (onDownload != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                onDownload()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_download), null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Unduh Lagu", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
                if (effectiveShowInfo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                actionSheetOpen = false
                                effectiveShowInfo()
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text("Info Lagu", style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isResolving, onClick = onClick),
        color = if (isPlaying) spotifyGreen.copy(alpha = 0.16f) else SurfaceDark,
        border = if (isPlaying) BorderStroke(1.dp, spotifyGreen.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_spotify),
                    contentDescription = null,
                    tint = spotifyGreen,
                    modifier = Modifier.size(22.dp)
                )
                if (track.thumbnailUrl.isNotBlank()) {
                    val req = remember(track.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(track.thumbnailUrl)
                            .size(Size(180, 180))
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPlaying) {
                        Icon(
                            painter = painterResource(R.drawable.ic_volume_up),
                            contentDescription = "Sedang diputar",
                            tint = spotifyGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isPlaying) spotifyGreen else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val sub = listOfNotNull(
                    track.artist.takeIf { it.isNotBlank() },
                    durationText.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!objectTypeBadge.isNullOrBlank()) {
                        FavoriteTypeBadge(label = objectTypeBadge, tint = spotifyGreen)
                    }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = spotifyGreen
                )
            } else {
                IconButton(
                    onClick = { actionSheetOpen = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opsi lagu",
                        tint = if (isPlaying) spotifyGreen else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyPlaylistRow(
    playlist: SpotifyPlaylist,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceDark
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_spotify),
                    contentDescription = null,
                    tint = Color(0xFF1DB954),
                    modifier = Modifier.size(24.dp)
                )
                if (playlist.thumbnailUrl.isNotBlank()) {
                    val req = remember(playlist.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(playlist.thumbnailUrl)
                            .size(Size(200, 200))
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    if (playlist.ownerName.isNotBlank()) append(playlist.ownerName)
                    if (playlist.trackCount > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("${playlist.trackCount} lagu")
                    }
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyCollectionDetailContent(
    title: String,
    subtitle: String,
    artworkUrl: String,
    tracks: List<SpotifyTrack>,
    isLoading: Boolean,
    resolvingTrackId: String?,
    activeSong: Song?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPlayTrackAfterThis: (SpotifyTrack) -> Unit,
    onAddTrackToQueue: (SpotifyTrack) -> Unit,
    onStartTrackRadio: (SpotifyTrack) -> Unit,
    onAddTrackToPlaylist: (SpotifyTrack) -> Unit,
    onDownloadTrack: (SpotifyTrack) -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            if (artworkUrl.isNotBlank()) {
                val req = remember(artworkUrl) {
                    ImageRequest.Builder(context).data(artworkUrl).size(Size(180, 180)).build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (tracks.isNotEmpty()) {
                OutlinedButton(
                    onClick = onShuffleAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Acak", color = Color(0xFF1DB954))
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onPlayAll,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Black)
                    Spacer(Modifier.width(4.dp))
                    Text("Putar", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF1DB954))
                }
            }
            tracks.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Tidak ada lagu di koleksi Spotify ini.", color = TextSecondary)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp + LocalFloatingBottomInset.current)
                ) {
                    itemsIndexed(tracks, key = { idx, t -> "spcol_${idx}_${t.id}" }) { idx, track ->
                        SpotifyTrackRow(
                            track = track,
                            isResolving = resolvingTrackId == track.id,
                            isPlaying = isSpotifyTrackPlaying(track, activeSong),
                            onClick = { onPlayTrack(idx) },
                            onPlayAfterThis = { onPlayTrackAfterThis(track) },
                            onAddToQueue = { onAddTrackToQueue(track) },
                            onStartRadio = { onStartTrackRadio(track) },
                            onAddToPlaylist = { onAddTrackToPlaylist(track) },
                            onDownload = { onDownloadTrack(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceFolderDetailContent(
    folder: DeviceAudioFolder,
    songs: List<Song>,
    isReordered: Boolean,
    activeVideoId: String?,
    likedIds: Set<String>,
    removableQueueIds: Set<String>,
    onBack: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onPlayCollectionAfterThis: (List<Song>) -> Unit,
    onAddCollectionToQueue: (List<Song>) -> Unit,
    onReorderSongs: (Int, Int) -> Unit,
    onResetOrder: () -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayAfterThis: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveFromQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenArtist: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        onReorderSongs(from.index, to.index)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${songs.size} lagu · Perangkat",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (songs.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onShuffleAll(songs) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Acak", color = AccentCoral)
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { onPlayAll(songs) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Putar")
                }
            }
        }

        if (songs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPlayCollectionAfterThis(songs) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_queue_play_next), null, tint = AccentCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Putar Setelah Ini", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onAddCollectionToQueue(songs) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_playlist_add), null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah ke Antrean", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                if (isReordered) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AccentCoral.copy(alpha = 0.20f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onResetOrder)
                    ) {
                        Text(
                            text = "Reset Urutan",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentCoral,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            if (songs.size > 1) {
                Text(
                    text = "Tahan & geser lagu untuk urutan sesi pemutaran ini",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Folder kosong atau tidak memiliki file audio.", color = TextSecondary)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalFloatingBottomInset.current)
            ) {
                itemsIndexed(songs, key = { _, s -> "devfold_${folder.id}_${s.videoId}" }) { idx, song ->
                    val itemKey = "devfold_${folder.id}_${song.videoId}"
                    ReorderableItem(reorderableState, key = itemKey) { isDragging ->
                        SongRow(
                            song = song,
                            isPlaying = song.videoId == activeVideoId,
                            isLiked = song.videoId in likedIds,
                            onClick = { onPlaySong(songs, idx) },
                            onPlayAfterThis = { onPlayAfterThis(song) },
                            onPlayNext = { onPlayNext(song) },
                            onAddToQueue = { onAddToQueue(song) },
                            isInQueue = song.videoId in removableQueueIds,
                            onRemoveFromQueue = { onRemoveFromQueue(song) },
                            onToggleLike = { onToggleLike(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                            onOpenArtist = { onOpenArtist(song) },
                            trailingDragModifier = with(this) { Modifier.draggableHandle() },
                            modifier = with(this) {
                                Modifier
                                    .longPressDraggableHandle()
                                    .background(if (isDragging) SurfaceElevated else Color.Transparent)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncLocalPlaylistDialog(
    playlist: PlaylistWithSongs,
    syncState: PlaylistSyncUiState,
    ytConnected: Boolean,
    ytAccountName: String?,
    spotifyConnected: Boolean,
    spotifyAccountName: String?,
    linkedYtmId: String?,
    linkedSpotifyId: String?,
    onSyncToTarget: (target: PlaylistSyncTarget, createNew: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!syncState.isSyncing) onDismiss() },
        containerColor = SurfaceDark,
        title = {
            Column {
                Text(
                    text = "Sinkronkan Playlist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${playlist.playlist.name} · ${playlist.songs.size} lagu",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (syncState.isSyncing) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AccentCoral
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = syncState.progressText.ifBlank { "Menyinkronkan..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }

                syncState.resultMessage?.takeIf { !syncState.isSyncing }?.let { msg ->
                    val bannerColor = if (syncState.isError) {
                        Color(0xFFB71C1C).copy(alpha = 0.25f)
                    } else {
                        Color(0xFF1B5E20).copy(alpha = 0.28f)
                    }
                    val textColor = if (syncState.isError) Color(0xFFFF8A80) else Color(0xFFA5D6A7)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bannerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                SyncTargetOptionCard(
                    title = PlaylistSyncTarget.YOUTUBE_MUSIC.label,
                    accentColor = AccentCoral,
                    isConnected = ytConnected,
                    accountLabel = ytAccountName?.takeIf { it.isNotBlank() } ?: "Akun YouTube Music terhubung",
                    linkedRemoteId = linkedYtmId,
                    isBusy = syncState.isSyncing,
                    onSync = { createNew -> onSyncToTarget(PlaylistSyncTarget.YOUTUBE_MUSIC, createNew) }
                )

                SyncTargetOptionCard(
                    title = PlaylistSyncTarget.SPOTIFY.label,
                    accentColor = Color(0xFF1DB954),
                    isConnected = spotifyConnected,
                    accountLabel = spotifyAccountName?.takeIf { it.isNotBlank() } ?: "Akun Spotify terhubung",
                    linkedRemoteId = linkedSpotifyId,
                    isBusy = syncState.isSyncing,
                    onSync = { createNew -> onSyncToTarget(PlaylistSyncTarget.SPOTIFY, createNew) }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !syncState.isSyncing
            ) {
                Text("Tutup", color = if (syncState.isSyncing) TextSecondary else AccentCoral)
            }
        }
    )
}

@Composable
private fun SyncTargetOptionCard(
    title: String,
    accentColor: Color,
    isConnected: Boolean,
    accountLabel: String,
    linkedRemoteId: String?,
    isBusy: Boolean,
    onSync: (createNew: Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) accentColor.copy(alpha = 0.35f) else DividerSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !isBusy) { onSync(false) }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
                if (linkedRemoteId != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Sudah terhubung",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (isConnected) accountLabel else "Belum terhubung",
                style = MaterialTheme.typography.bodySmall,
                color = if (isConnected) Color.White else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (linkedRemoteId != null && isConnected) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ketuk kartu untuk perbarui",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSync(true) },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Buat baru", style = MaterialTheme.typography.labelMedium, color = accentColor)
                    }
                }
            }
        }
    }
}
