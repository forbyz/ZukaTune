package com.zukatune.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.R
import com.zukatune.app.data.db.LocalArtistRow
import com.zukatune.app.data.db.PlaylistWithSongs
import com.zukatune.app.model.AccountSource
import com.zukatune.app.model.AccountSourceHierarchy
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.CommunityPlaylistItem
import com.zukatune.app.model.FavoriteCategoryTab
import com.zukatune.app.model.HomeFeedData
import com.zukatune.app.model.HomeFeedTab
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.SearchFilter
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyAlbum
import com.zukatune.app.model.SpotifyPlaylist
import com.zukatune.app.model.SpotifyTrack
import com.zukatune.app.model.UnifiedSearchResult
import com.zukatune.app.ui.ArtistSearchUiState
import com.zukatune.app.ui.MainViewModel
import com.zukatune.app.ui.components.AccountAvatar
import androidx.compose.material3.OutlinedButton
import com.zukatune.app.ui.components.AccountCardSliderSection
import com.zukatune.app.ui.components.AccountSettingsSheet
import com.zukatune.app.ui.components.AccountSourceSlider
import com.zukatune.app.ui.components.AddAccountPromptCard
import com.zukatune.app.ui.components.formatBytes
import com.zukatune.app.ui.components.AddToPlaylistDialog
import com.zukatune.app.ui.components.AlbumCard
import com.zukatune.app.ui.components.AlbumTracksBottomSheet
import com.zukatune.app.ui.components.ArtistAvatar
import com.zukatune.app.ui.components.ArtistPickerSheet
import com.zukatune.app.ui.components.CoverArt
import com.zukatune.app.ui.components.CreatePlaylistDialog
import com.zukatune.app.ui.components.MiniPlayerBar
import com.zukatune.app.ui.components.QueueRemovalUndoBanner
import com.zukatune.app.ui.components.SongDownloadAction
import com.zukatune.app.ui.components.SongRow
import com.zukatune.app.ui.components.dispatchArtistNavigation
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AmoledBlack
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val artistSearchState by viewModel.artistSearchState.collectAsStateWithLifecycle()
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
    val favoritSource by viewModel.favoritSource.collectAsStateWithLifecycle()
    val playlistSource by viewModel.playlistSource.collectAsStateWithLifecycle()
    val meAccountSource by viewModel.meAccountSource.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val authSessionExpired by viewModel.authSessionExpired.collectAsStateWithLifecycle()
    val ytHistorySyncEnabled by viewModel.ytHistorySyncEnabled.collectAsStateWithLifecycle()
    val notificationLyricsEnabled by viewModel.notificationLyricsEnabled.collectAsStateWithLifecycle()
    val preferOfficialAudio by viewModel.preferOfficialAudio.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val cachedSongs by viewModel.cachedSongs.collectAsStateWithLifecycle()
    val cachedIds by viewModel.cachedVideoIds.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingVideoIds.collectAsStateWithLifecycle()
    val cacheLimitMb by viewModel.audioCacheLimitMb.collectAsStateWithLifecycle()
    val cacheUsageBytes by viewModel.audioCacheUsageBytes.collectAsStateWithLifecycle()
    val cacheMessage by viewModel.cacheMessage.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val activeAlbumState by viewModel.activeArtistAlbumState.collectAsStateWithLifecycle()
    val removableQueueIds by viewModel.removableQueueVideoIds.collectAsStateWithLifecycle()
    val lastRemovedQueueItem by viewModel.lastRemovedQueueItem.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var artistPickerCandidates by remember { mutableStateOf<List<ArtistRef>?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val activeVideoId = playbackState.currentSong?.videoId
    val isLoggedIn = authSession?.isLoggedIn == true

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
        if (showAccountSheet || selectedTab == 3) viewModel.refreshCacheInfo()
        if (!showAccountSheet) viewModel.consumeCacheMessage()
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
            onToggleYtHistorySync = viewModel::setYtHistorySyncEnabled,
            onToggleNotificationLyrics = { enabled ->
                if (enabled) onRequestNotificationPermission()
                viewModel.setNotificationLyricsEnabled(enabled)
            },
            onSelectAudioQuality = viewModel::setAudioQuality,
            cacheLimitMb = cacheLimitMb,
            cacheUsageBytes = cacheUsageBytes,
            cacheLimitOptionsMb = viewModel.cacheLimitOptionsMb,
            cacheMessage = cacheMessage,
            onSelectCacheLimit = viewModel::setAudioCacheLimitMb,
            onClearAudioCache = viewModel::clearAudioCache,
            onClearLyricsCache = viewModel::clearLyricsCache,
            spotifyLoggedIn = spotifyLoggedIn,
            spotifyDisplayName = spotifySession?.account?.displayName,
            onConnectSpotify = onLaunchSpotifyLogin,
            onLogoutSpotify = viewModel::logoutSpotify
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

    fun selectNavTab(index: Int) {
        val reselected = selectedTab == index
        selectedTab = index
        if (index != 2 && index != 1) {
            selectedPlaylistId = null
        } else if (reselected) {
            selectedPlaylistId = null
        }
        viewModel.closeRemotePlaylist()
        viewModel.closeSpotifyPlaylist()
        viewModel.closeSpotifyAlbum()
        clearTopSearch()
        if (index != 0 && artistSearchState.query.isNotEmpty()) {
            viewModel.onArtistSearchQueryChanged("")
        } else if (index == 0 && reselected && artistSearchState.query.isNotEmpty()) {
            viewModel.onArtistSearchQueryChanged("")
        }
    }

    val navTabTitles = remember { listOf("Beranda", "Favorit", "Playlist", "Saya") }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideWindow = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 540.dp
        val railCompactLabels = maxHeight < 460.dp

        Scaffold(
            containerColor = AmoledBlack,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            bottomBar = {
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
                            onSkipNext = viewModel::skipNext
                        )
                        NavigationBar(
                            containerColor = SurfaceDark,
                            tonalElevation = 0.dp,
                            windowInsets = NavigationBarDefaults.windowInsets
                        ) {
                            navTabTitles.forEachIndexed { idx, title ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectNavTab(idx) },
                                    icon = { HomeNavTabIcon(index = idx, contentDescription = title) },
                                    label = { Text(title) }
                                )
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
                            Surface(color = SurfaceDark) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenPlayer = onOpenPlayer,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                if (isWideWindow) {
                    NavigationRail(
                        containerColor = SurfaceDark,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        navTabTitles.forEachIndexed { idx, title ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectNavTab(idx) },
                                icon = { HomeNavTabIcon(index = idx, contentDescription = title) },
                                label = { Text(title) },
                                alwaysShowLabel = !railCompactLabels
                            )
                        }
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
                                if (
                                    selectedTab == 2 &&
                                    playlistSource == AccountSource.LOCAL &&
                                    selectedPlaylistId == null &&
                                    accountState.activeRemotePlaylist == null &&
                                    homeState.searchQuery.isBlank()
                                ) {
                                    TextButton(onClick = { showCreatePlaylistDialog = true }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Baru")
                                    }
                                }

                                // Connected account quick indicator (tap opens Settings)
                                if (isLoggedIn) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = SurfaceElevated,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { selectedTab = 3 }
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
                            value = homeState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChanged,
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
                                    keyboardController?.hide()
                                    viewModel.triggerImmediateSearch()
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceElevated,
                                unfocusedContainerColor = SurfaceDark,
                                focusedBorderColor = AccentCoral,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = AccentCoral
                            ),
                            modifier = Modifier.fillMaxWidth()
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
            if (homeState.searchQuery.isNotBlank()) {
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
                            onBack = viewModel::closeSpotifyPlaylist,
                            onPlayAll = {
                                viewModel.playSpotifyTracks(spotifyState.activeSpotifyPlaylistTracks, 0)
                            },
                            onPlayTrack = { idx ->
                                viewModel.playSpotifyTracks(spotifyState.activeSpotifyPlaylistTracks, idx)
                            }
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
                            onBack = viewModel::closeSpotifyAlbum,
                            onPlayAll = {
                                viewModel.playSpotifyTracks(spotifyState.activeSpotifyAlbumTracks, 0)
                            },
                            onPlayTrack = { idx ->
                                viewModel.playSpotifyTracks(spotifyState.activeSpotifyAlbumTracks, idx)
                            }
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
                                viewModel.playPlaylist(accountState.activeRemotePlaylistSongs, 0)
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
                            onPlaySong = { list, idx -> viewModel.playPlaylist(list, idx) },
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
                            }
                        )
                    }

                    else -> {
                        when (selectedTab) {
                            0 -> HomeMiniTabSliderHost(
                                selectedHomeTab = homeState.selectedHomeTab,
                                onSelectHomeTab = viewModel::selectHomeTab,
                                historySongs = historySongs,
                                showYtHistoryTag = isLoggedIn && accountState.ytHistorySongs.isNotEmpty(),
                                homeFeed = homeState.homeFeed,
                                quickPicksFallback = homeState.quickPicks,
                                isLoadingHome = homeState.isLoadingHome,
                                homeError = homeState.homeError,
                                frequentArtists = frequentArtists,
                                likedArtists = likedArtists,
                                artistSearchState = artistSearchState,
                                favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                cachedIds = cachedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onPlaySong = { song -> viewModel.playSongNonPlaylist(song) },
                                onPlayAfterThis = viewModel::playAfterThis,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = { songForPlaylistDialog = it },
                                onDownloadSong = viewModel::downloadSong,
                                onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                                onOpenArtist = openSongArtist,
                                onArtistSearchQueryChanged = viewModel::onArtistSearchQueryChanged,
                                onTriggerArtistSearch = {
                                    keyboardController?.hide()
                                    viewModel.triggerImmediateArtistSearch()
                                },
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
                                onRefreshHome = viewModel::loadHomeQuickPicks
                            )

                            1 -> FavoritesTabContent(
                                selectedSource = favoritSource,
                                ytLoggedIn = isLoggedIn,
                                spotifyLoggedIn = spotifyLoggedIn,
                                isYtSyncing = accountState.isSyncing,
                                isSpotifySyncing = spotifyState.isSyncing,
                                localLikedSongs = likedSongs,
                                ytLikedSongs = accountState.ytLikedSongs,
                                spotifyLikedTracks = spotifyState.likedTracks,
                                localFavoriteAlbums = favoriteAlbums,
                                ytLikedAlbums = accountState.ytLikedAlbums,
                                spotifySavedAlbums = spotifyState.savedAlbums,
                                localFavoritePlaylists = favoriteLocalPlaylists,
                                remoteFavoritePlaylists = favoriteRemotePlaylists,
                                ytPlaylists = accountState.ytPlaylists,
                                spotifyPlaylists = spotifyState.playlists,
                                favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
                                resolvingSpotifyTrackId = spotifyState.resolvingTrackId,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                cachedIds = cachedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onSelectSource = viewModel::setFavoritSource,
                                onConnectYtMusic = { onLaunchYtMusicLogin(false) },
                                onConnectSpotify = onLaunchSpotifyLogin,
                                onSyncYtMusic = { viewModel.syncYouTubeLibrary(silent = false) },
                                onSyncSpotify = { viewModel.syncSpotifyLibrary(silent = false) },
                                onPlayAllSongs = { list -> viewModel.playPlaylist(list, 0) },
                                onDownloadAllSongs = viewModel::downloadSongs,
                                onPlaySong = { list, idx -> viewModel.playPlaylist(list, idx) },
                                onPlaySpotifyTracks = viewModel::playSpotifyTracks,
                                onPlayAfterThis = viewModel::playAfterThis,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onRemoveFromQueue = { viewModel.removeFromQueueByVideoId(it.videoId) },
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = { songForPlaylistDialog = it },
                                onDownloadSong = viewModel::downloadSong,
                                onRemoveDownload = { viewModel.removeDownloadedSong(it.videoId) },
                                onOpenArtist = openSongArtist,
                                onOpenAlbum = viewModel::openArtistAlbum,
                                onOpenSpotifyAlbum = viewModel::openSpotifyAlbum,
                                onSelectLocalPlaylist = { selectedPlaylistId = it },
                                onToggleFavoriteLocalPlaylist = viewModel::toggleFavoriteLocalPlaylist,
                                onOpenRemotePlaylist = viewModel::openRemotePlaylist,
                                onOpenSpotifyPlaylist = viewModel::openSpotifyPlaylist,
                                onToggleFavoriteRemotePlaylist = { rp ->
                                    viewModel.toggleFavoriteRemotePlaylist(rp, "YT_MUSIC")
                                }
                            )

                            2 -> PlaylistsTabContent(
                                selectedSource = playlistSource,
                                ytLoggedIn = isLoggedIn,
                                spotifyLoggedIn = spotifyLoggedIn,
                                isYtSyncing = accountState.isSyncing,
                                isSpotifySyncing = spotifyState.isSyncing,
                                localPlaylists = playlists,
                                ytPlaylists = accountState.ytPlaylists,
                                spotifyPlaylists = spotifyState.playlists,
                                favoriteRemotePlaylistIds = favoriteRemotePlaylistIds,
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
                                onSyncYtPlaylists = { viewModel.syncYouTubeLibrary(silent = false) },
                                onSyncSpotifyPlaylists = { viewModel.syncSpotifyLibrary(silent = false) }
                            )

                            3 -> MeTabContent(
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
                                offlineSongs = cachedSongs,
                                usageBytes = cacheUsageBytes,
                                limitMb = cacheLimitMb,
                                activeVideoId = activeVideoId,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                removableQueueIds = removableQueueIds,
                                onOpenRecap = onOpenRecap,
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
        1 -> Icon(Icons.Default.Favorite, contentDescription = contentDescription)
        2 -> Icon(
            painter = painterResource(R.drawable.ic_library_music),
            contentDescription = contentDescription
        )
        else -> Icon(Icons.Default.Person, contentDescription = contentDescription)
    }
}

@Composable
private fun ArtistsTabContent(
    frequentArtists: List<LocalArtistRow>,
    likedArtists: List<LocalArtistRow>,
    homeArtists: List<ArtistSummary> = emptyList(),
    searchState: ArtistSearchUiState,
    onSearchQueryChanged: (String) -> Unit,
    onTriggerSearch: () -> Unit,
    onOpenArtist: (name: String, browseId: String?) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchState.query,
            onValueChange = onSearchQueryChanged,
            placeholder = { Text("Cari artis (Tulus, YOASOBI, The Weeknd...)", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = AccentCoral) },
            trailingIcon = {
                if (searchState.query.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onTriggerSearch() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceElevated,
                unfocusedContainerColor = SurfaceDark,
                focusedBorderColor = AccentCoral,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = AccentCoral
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (searchState.query.isNotBlank()) {
            when {
                searchState.isSearching && searchState.results.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentCoral)
                    }
                }
                searchState.error != null && searchState.results.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(searchState.error, color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = onTriggerSearch) { Text("Coba Lagi") }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(searchState.results, key = { "asr_${it.browseId ?: it.name}" }) { artist ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenArtist(artist.name, artist.browseId) },
                                color = SurfaceDark
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtistAvatar(name = artist.name, thumbnailUrl = artist.thumbnailUrl, sizeDp = 48.dp)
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
                                        if (artist.subtitle.isNotBlank()) {
                                            Text(
                                                text = artist.subtitle,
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
            return
        }

        if (frequentArtists.isEmpty() && likedArtists.isEmpty() && homeArtists.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Putar lagu atau cari nama artis di atas untuk melihat daftar artis.",
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (homeArtists.isNotEmpty()) {
                item(key = "home_artists_header") {
                    Text(
                        text = "Artis Rekomendasi YT Music",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentCoral,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(homeArtists, key = { "hart_${it.browseId ?: it.name}" }) { artist ->
                    SearchArtistCard(
                        artist = artist,
                        onClick = { onOpenArtist(artist.name, artist.browseId) }
                    )
                }
            }

            if (frequentArtists.isNotEmpty()) {
                item(key = "freq_artists_header") {
                    Text(
                        text = "Artis Sering Diputar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(frequentArtists, key = { "freq_${it.artist}" }) { row ->
                    LocalArtistItemRow(
                        row = row,
                        subtitle = "${row.totalPlays}x diputar • ${row.songCount} lagu",
                        onClick = { onOpenArtist(row.artist, row.artistBrowseId) }
                    )
                }
            }

            if (likedArtists.isNotEmpty()) {
                item(key = "liked_artists_header") {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Artis Favorit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentCoral,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(likedArtists, key = { "lka_${it.artist}" }) { row ->
                    LocalArtistItemRow(
                        row = row,
                        subtitle = "${row.likedCount} lagu favorit",
                        onClick = { onOpenArtist(row.artist, row.artistBrowseId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalArtistItemRow(
    row: LocalArtistRow,
    subtitle: String,
    onClick: () -> Unit
) {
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
            ArtistAvatar(name = row.artist, thumbnailUrl = row.thumbnailUrl, sizeDp = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.artist,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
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

                                    if (unifiedResult.songs.isNotEmpty()) {
                                        item(key = "sr_songs_header") {
                                            SearchSectionHeader(
                                                title = "Lagu",
                                                showSeeAll = false,
                                                onSeeAll = {}
                                            )
                                        }
                                        itemsIndexed(
                                            unifiedResult.songs,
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
                                }
                            }
                        }

                        SearchFilter.SONGS -> {
                            if (unifiedResult.songs.isEmpty()) {
                                SearchFilterEmptyState("Tidak ada lagu ditemukan untuk \"$trimmedQuery\"")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 16.dp)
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
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
private fun HomeMiniTabSliderHost(
    selectedHomeTab: HomeFeedTab,
    onSelectHomeTab: (HomeFeedTab) -> Unit,
    historySongs: List<Song>,
    showYtHistoryTag: Boolean,
    homeFeed: HomeFeedData,
    quickPicksFallback: List<Song>,
    isLoadingHome: Boolean,
    homeError: String?,
    frequentArtists: List<LocalArtistRow>,
    likedArtists: List<LocalArtistRow>,
    artistSearchState: ArtistSearchUiState,
    favoriteRemotePlaylistIds: Set<String>,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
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
    onArtistSearchQueryChanged: (String) -> Unit,
    onTriggerArtistSearch: () -> Unit,
    onOpenArtistById: (String, String?) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onOpenCommunityPlaylist: (CommunityPlaylistItem) -> Unit,
    onToggleFavoriteRemotePlaylist: (RemotePlaylist) -> Unit,
    onRefreshHome: () -> Unit
) {
    val tabs = remember { HomeFeedTab.entries }
    val pagerState = rememberPagerState(initialPage = selectedHomeTab.ordinal, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedHomeTab) {
        if (pagerState.currentPage != selectedHomeTab.ordinal) {
            pagerState.animateScrollToPage(selectedHomeTab.ordinal)
        }
    }
    LaunchedEffect(pagerState.settledPage) {
        val currentTab = tabs[pagerState.settledPage]
        if (currentTab != selectedHomeTab) {
            onSelectHomeTab(currentTab)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = pagerState.currentPage == idx
                FilterChip(
                    selected = selected,
                    onClick = {
                        onSelectHomeTab(tab)
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    },
                    label = {
                        Text(
                            text = tab.label,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCoral,
                        selectedLabelColor = Color.White,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (tabs[page]) {
                HomeFeedTab.OVERVIEW -> HomeFeedContent(
                    historySongs = historySongs,
                    showYtHistoryTag = showYtHistoryTag,
                    quickPicks = homeFeed.quickPicks.ifEmpty { quickPicksFallback },
                    todayRecommendations = homeFeed.todayRecommendations,
                    isLoadingHome = isLoadingHome,
                    homeError = homeError,
                    activeVideoId = activeVideoId,
                    likedIds = likedIds,
                    cachedIds = cachedIds,
                    downloadingIds = downloadingIds,
                    removableQueueIds = removableQueueIds,
                    onPlaySong = onPlaySong,
                    onPlayAfterThis = onPlayAfterThis,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onRemoveFromQueue = onRemoveFromQueue,
                    onToggleLike = onToggleLike,
                    onAddToPlaylist = onAddToPlaylist,
                    onDownloadSong = onDownloadSong,
                    onRemoveDownload = onRemoveDownload,
                    onOpenArtist = onOpenArtist,
                    onRefreshHome = onRefreshHome
                )

                HomeFeedTab.ARTISTS -> ArtistsTabContent(
                    frequentArtists = frequentArtists,
                    likedArtists = likedArtists,
                    homeArtists = homeFeed.artists,
                    searchState = artistSearchState,
                    onSearchQueryChanged = onArtistSearchQueryChanged,
                    onTriggerSearch = onTriggerArtistSearch,
                    onOpenArtist = onOpenArtistById
                )

                HomeFeedTab.ALBUMS -> HomeReleaseGridTabPage(
                    releases = homeFeed.albums,
                    emptyTitle = "Belum ada album di beranda",
                    isLoading = isLoadingHome,
                    keyPrefix = "home_album",
                    onOpenAlbum = onOpenAlbum,
                    onRefresh = onRefreshHome
                )

                HomeFeedTab.EPS -> HomeReleaseGridTabPage(
                    releases = homeFeed.eps,
                    emptyTitle = "Belum ada EP atau single di beranda",
                    isLoading = isLoadingHome,
                    keyPrefix = "home_ep",
                    onOpenAlbum = onOpenAlbum,
                    onRefresh = onRefreshHome
                )

                HomeFeedTab.COMMUNITY_PLAYLISTS -> CommunityPlaylistsTabPage(
                    playlists = homeFeed.communityPlaylists,
                    favoriteIds = favoriteRemotePlaylistIds,
                    isLoading = isLoadingHome,
                    onOpenPlaylist = onOpenCommunityPlaylist,
                    onToggleFavorite = onToggleFavoriteRemotePlaylist,
                    onRefresh = onRefreshHome
                )
            }
        }
    }
}

@Composable
private fun HomeReleaseGridTabPage(
    releases: List<ArtistAlbum>,
    emptyTitle: String,
    isLoading: Boolean,
    keyPrefix: String,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onRefresh: () -> Unit
) {
    when {
        isLoading && releases.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentCoral)
            }
        }
        releases.isEmpty() -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(emptyTitle, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefresh) { Text("Muat Ulang", color = AccentCoral) }
                }
            }
        }
        else -> {
            SearchReleaseGrid(
                releases = releases,
                keyPrefix = keyPrefix,
                onOpenAlbum = onOpenAlbum
            )
        }
    }
}

@Composable
private fun CommunityPlaylistsTabPage(
    playlists: List<CommunityPlaylistItem>,
    favoriteIds: Set<String>,
    isLoading: Boolean,
    onOpenPlaylist: (CommunityPlaylistItem) -> Unit,
    onToggleFavorite: (RemotePlaylist) -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    when {
        isLoading && playlists.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentCoral)
            }
        }
        playlists.isEmpty() -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Belum ada playlist komunitas di beranda", color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefresh) { Text("Muat Ulang", color = AccentCoral) }
                }
            }
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "cpl_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Playlist Komunitas YouTube Music",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Muat ulang", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                items(playlists, key = { "cpl_${it.browseId}" }) { item ->
                    val isFav = item.browseId in favoriteIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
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
}

@Composable
private fun HomeFeedContent(
    historySongs: List<Song>,
    showYtHistoryTag: Boolean,
    quickPicks: List<Song>,
    todayRecommendations: List<Song>,
    isLoadingHome: Boolean,
    homeError: String?,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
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
    onRefreshHome: () -> Unit
) {
    val quickPickIds = remember(quickPicks) { quickPicks.mapTo(HashSet()) { it.videoId } }
    val distinctTodayRecs = remember(todayRecommendations, quickPickIds) {
        todayRecommendations.filterNot { it.videoId in quickPickIds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (historySongs.isNotEmpty()) {
            item(key = "history_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terakhir Diputar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (showYtHistoryTag) {
                        Text(
                            text = "YT Music",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCoral,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            item(key = "history_carousel") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(historySongs.take(20), key = { _, s -> "hist_${s.videoId}" }) { _, song ->
                        Column(
                            modifier = Modifier
                                .width(116.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPlaySong(song) }
                        ) {
                            CoverArt(
                                song = song,
                                decodeSizePx = 200,
                                displaySize = 116.dp,
                                cornerRadius = 10.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (song.videoId == activeVideoId) AccentCoral else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onOpenArtist(song) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        item(key = "quick_picks_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Picks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onRefreshHome) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Muat ulang",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (isLoadingHome && quickPicks.isEmpty() && distinctTodayRecs.isEmpty()) {
            item(key = "home_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentCoral)
                }
            }
        } else if (homeError != null && quickPicks.isEmpty() && distinctTodayRecs.isEmpty()) {
            item(key = "home_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(homeError, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefreshHome) { Text("Coba Lagi") }
                }
            }
        } else {
            itemsIndexed(quickPicks, key = { idx, s -> "qp_${idx}_${s.videoId}" }) { _, song ->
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

            if (distinctTodayRecs.isNotEmpty()) {
                item(key = "today_recs_header") {
                    Text(
                        text = "Rekomendasi Hari Ini",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                itemsIndexed(distinctTodayRecs, key = { idx, s -> "trec_${idx}_${s.videoId}" }) { _, song ->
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
}

@Composable
private fun FavoritesTabContent(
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
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onSelectSource: (AccountSource) -> Unit,
    onConnectYtMusic: () -> Unit,
    onConnectSpotify: () -> Unit,
    onSyncYtMusic: () -> Unit,
    onSyncSpotify: () -> Unit,
    onPlayAllSongs: (List<Song>) -> Unit,
    onDownloadAllSongs: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlaySpotifyTracks: (List<SpotifyTrack>, Int) -> Unit,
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
    var selectedCategory by rememberSaveable { mutableStateOf(FavoriteCategoryTab.SONGS) }
    val missingTarget = remember(ytLoggedIn, spotifyLoggedIn) {
        AccountSourceHierarchy.resolveSlides(ytLoggedIn, spotifyLoggedIn)
            .firstOrNull { it.source == AccountSource.ADD_ACCOUNT }
            ?.missingTarget
    }

    Column(Modifier.fillMaxSize()) {
        AccountSourceSlider(
            selectedSource = selectedSource,
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            onSelectSource = onSelectSource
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FavoriteCategoryTab.entries.forEach { cat ->
                val isSelected = selectedCategory == cat
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCoral,
                        selectedLabelColor = Color.White,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            if (selectedSource == AccountSource.YT_MUSIC && ytLoggedIn) {
                IconButton(onClick = onSyncYtMusic, enabled = !isYtSyncing) {
                    if (isYtSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentCoral)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan YT Music", tint = TextSecondary)
                    }
                }
            } else if (selectedSource == AccountSource.SPOTIFY && spotifyLoggedIn) {
                IconButton(onClick = onSyncSpotify, enabled = !isSpotifySyncing) {
                    if (isSpotifySyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF1DB954))
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Sinkronkan Spotify", tint = TextSecondary)
                    }
                }
            }
        }

        when (selectedCategory) {
            FavoriteCategoryTab.SONGS -> {
                if (selectedSource == AccountSource.SPOTIFY) {
                    when {
                        isSpotifySyncing && spotifyLikedTracks.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color(0xFF1DB954))
                            }
                        }
                        spotifyLikedTracks.isEmpty() -> {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada lagu disukai di Spotify atau ketuk muat ulang.", color = TextSecondary)
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                item(key = "sp_liked_hdr") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Disukai di Spotify (${spotifyLikedTracks.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Button(
                                            onClick = { onPlaySpotifyTracks(spotifyLikedTracks, 0) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954)),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Black)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Putar", color = Color.Black, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                itemsIndexed(spotifyLikedTracks, key = { idx, t -> "spfav_${idx}_${t.id}" }) { idx, track ->
                                    SpotifyTrackRow(
                                        track = track,
                                        isResolving = resolvingSpotifyTrackId == track.id,
                                        onClick = { onPlaySpotifyTracks(spotifyLikedTracks, idx) }
                                    )
                                }
                            }
                        }
                    }
                    return
                }

                val activeList = when (selectedSource) {
                    AccountSource.YT_MUSIC -> ytLikedSongs
                    AccountSource.LOCAL -> localLikedSongs
                    AccountSource.SPOTIFY, AccountSource.ADD_ACCOUNT -> emptyList()
                }
                if (activeList.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = when (selectedSource) {
                                AccountSource.YT_MUSIC -> "Belum ada lagu disukai di akun YouTube Music."
                                AccountSource.LOCAL -> "Belum ada lagu favorit lokal."
                                else -> ""
                            },
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        item(key = "liked_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedSource == AccountSource.YT_MUSIC) {
                                        "Disukai di YT Music (${activeList.size})"
                                    } else {
                                        "Lagu Favorit (${activeList.size})"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onDownloadAllSongs(activeList) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text("Unduh") }
                                    Button(
                                        onClick = { onPlayAllSongs(activeList) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Putar")
                                    }
                                }
                            }
                        }
                        itemsIndexed(activeList, key = { idx, s -> "fav_${selectedSource.name}_${idx}_${s.videoId}" }) { idx, song ->
                            SongRow(
                                song = song,
                                isPlaying = song.videoId == activeVideoId,
                                isLiked = song.videoId in likedIds || selectedSource == AccountSource.YT_MUSIC,
                                onClick = { onPlaySong(activeList, idx) },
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

            FavoriteCategoryTab.ALBUMS -> {
                if (selectedSource == AccountSource.SPOTIFY) {
                    if (spotifySavedAlbums.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("Belum ada album tersimpan di Spotify.", color = TextSecondary)
                        }
                    } else {
                        val spMap = remember(spotifySavedAlbums) { spotifySavedAlbums.associateBy { it.id } }
                        val mappedAlbums = remember(spotifySavedAlbums) {
                            spotifySavedAlbums.map { alb ->
                                ArtistAlbum(
                                    browseId = alb.id,
                                    title = alb.title,
                                    yearOrType = alb.year,
                                    thumbnailUrl = alb.thumbnailUrl,
                                    artistName = alb.artistName
                                )
                            }
                        }
                        SearchReleaseGrid(
                            releases = mappedAlbums,
                            keyPrefix = "fav_alb_sp",
                            onOpenAlbum = { mapped -> spMap[mapped.browseId]?.let(onOpenSpotifyAlbum) }
                        )
                    }
                    return
                }
                val activeAlbums = when (selectedSource) {
                    AccountSource.YT_MUSIC -> ytLikedAlbums
                    AccountSource.LOCAL -> localFavoriteAlbums
                    AccountSource.SPOTIFY, AccountSource.ADD_ACCOUNT -> emptyList()
                }
                if (activeAlbums.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = when (selectedSource) {
                                AccountSource.YT_MUSIC -> "Belum ada album favorit di akun YouTube Music."
                                AccountSource.LOCAL -> "Belum ada album favorit. Ketuk ikon hati pada halaman album untuk menambahkannya."
                                else -> ""
                            },
                            color = TextSecondary
                        )
                    }
                } else {
                    SearchReleaseGrid(
                        releases = activeAlbums,
                        keyPrefix = "fav_alb_${selectedSource.name}",
                        onOpenAlbum = onOpenAlbum
                    )
                }
            }

            FavoriteCategoryTab.PLAYLISTS -> {
                when (selectedSource) {
                    AccountSource.YT_MUSIC -> {
                        if (ytPlaylists.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada playlist tersimpan di akun YouTube Music.", color = TextSecondary)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ytPlaylists, key = { "fav_ytpl_${it.browseId}" }) { rp ->
                                    RemotePlaylistRow(
                                        playlist = rp,
                                        isFavorite = rp.browseId in favoriteRemotePlaylistIds,
                                        onToggleFavorite = { onToggleFavoriteRemotePlaylist(rp) },
                                        onClick = { onOpenRemotePlaylist(rp) }
                                    )
                                }
                            }
                        }
                    }
                    AccountSource.SPOTIFY -> {
                        if (spotifyPlaylists.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada playlist di akun Spotify.", color = TextSecondary)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(spotifyPlaylists, key = { "fav_sppl_${it.id}" }) { sp ->
                                    SpotifyPlaylistRow(
                                        playlist = sp,
                                        onClick = { onOpenSpotifyPlaylist(sp) }
                                    )
                                }
                            }
                        }
                    }
                    AccountSource.ADD_ACCOUNT -> Unit
                    AccountSource.LOCAL -> {
                        if (localFavoritePlaylists.isEmpty() && remoteFavoritePlaylists.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Belum ada playlist favorit. Ketuk ikon hati pada playlist untuk menambahkannya ke sini.",
                                    color = TextSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (localFavoritePlaylists.isNotEmpty()) {
                                    item(key = "fav_locpl_hdr") {
                                        Text(
                                            text = "Playlist Lokal Favorit (${localFavoritePlaylists.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AccentCoral
                                        )
                                    }
                                    items(localFavoritePlaylists, key = { "fav_lpl_${it.playlist.id}" }) { item ->
                                        LocalPlaylistCardRow(
                                            item = item,
                                            onClick = { onSelectLocalPlaylist(item.playlist.id) },
                                            onToggleFavorite = {
                                                onToggleFavoriteLocalPlaylist(item.playlist.id, item.playlist.isFavorite)
                                            },
                                            onDelete = null
                                        )
                                    }
                                }
                                if (remoteFavoritePlaylists.isNotEmpty()) {
                                    item(key = "fav_rempl_hdr") {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Playlist Online Favorit (${remoteFavoritePlaylists.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextSecondary
                                        )
                                    }
                                    items(remoteFavoritePlaylists, key = { "fav_rpl_${it.browseId}" }) { rp ->
                                        RemotePlaylistRow(
                                            playlist = rp,
                                            isFavorite = true,
                                            onToggleFavorite = { onToggleFavoriteRemotePlaylist(rp) },
                                            onClick = { onOpenRemotePlaylist(rp) }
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
    favoriteRemotePlaylistIds: Set<String>,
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
    onSyncYtPlaylists: () -> Unit,
    onSyncSpotifyPlaylists: () -> Unit
) {
    val missingTarget = remember(ytLoggedIn, spotifyLoggedIn) {
        AccountSourceHierarchy.resolveSlides(ytLoggedIn, spotifyLoggedIn)
            .firstOrNull { it.source == AccountSource.ADD_ACCOUNT }
            ?.missingTarget
    }

    Column(Modifier.fillMaxSize()) {
        AccountSourceSlider(
            selectedSource = selectedSource,
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            onSelectSource = onSelectSource
        )

        when (selectedSource) {
            AccountSource.ADD_ACCOUNT -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AddAccountPromptCard(
                        missingTarget = missingTarget,
                        ytLoggedIn = ytLoggedIn,
                        spotifyLoggedIn = spotifyLoggedIn,
                        onConnectYtMusic = onConnectYtMusic,
                        onConnectSpotify = onConnectSpotify
                    )
                }
            }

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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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

            AccountSource.LOCAL -> {
                if (localPlaylists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Belum ada playlist lokal.", color = TextSecondary)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onCreateLocalPlaylist,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCoral)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Buat Playlist Lokal")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "local_pl_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Playlist Lokal (${localPlaylists.size})",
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
                        items(localPlaylists, key = { it.playlist.id }) { item ->
                            LocalPlaylistCardRow(
                                item = item,
                                onClick = { onSelectLocalPlaylist(item.playlist.id) },
                                onToggleFavorite = {
                                    onToggleFavoriteLocalPlaylist(item.playlist.id, item.playlist.isFavorite)
                                },
                                onDelete = { onDeleteLocalPlaylist(item.playlist.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalPlaylistCardRow(
    item: PlaylistWithSongs,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?
) {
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
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.playlist.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favoritkan playlist",
                    tint = if (item.playlist.isFavorite) AccentCoral else TextSecondary
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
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
    offlineSongs: List<Song>,
    usageBytes: Long,
    limitMb: Int,
    activeVideoId: String?,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    removableQueueIds: Set<String>,
    onOpenRecap: () -> Unit,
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
        contentPadding = PaddingValues(bottom = 16.dp)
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
                offlineSongCount = offlineSongs.size
            )
            Spacer(Modifier.height(10.dp))
        }

        item(key = "me_recap_banner") {
            RecapBannerCard(onClick = onOpenRecap)
            Spacer(Modifier.height(10.dp))
        }

        offlineSongsSection(
            songs = offlineSongs,
            usageBytes = usageBytes,
            limitMb = limitMb,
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
    val limitLabel = if (limitMb >= 1024) "${limitMb / 1024} GB" else "$limitMb MB"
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
                text = "Cache terpakai ${formatBytes(usageBytes)} dari $limitLabel. Atur batas & hapus cache di Pengaturan.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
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
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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
    onReorderPersisted: (List<String>) -> Unit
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
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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

@Composable
private fun SpotifyTrackRow(
    track: SpotifyTrack,
    isResolving: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val durationText = remember(track.durationMs) {
        val sec = (track.durationMs / 1000).coerceAtLeast(0)
        if (sec > 0) "%d:%02d".format(sec / 60, sec % 60) else ""
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isResolving, onClick = onClick),
        color = SurfaceDark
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
                    tint = Color(0xFF1DB954),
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
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOfNotNull(
                    track.artist.takeIf { it.isNotBlank() },
                    durationText.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF1DB954)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Putar",
                    tint = Color(0xFF1DB954)
                )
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
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit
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
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(tracks, key = { idx, t -> "spcol_${idx}_${t.id}" }) { idx, track ->
                        SpotifyTrackRow(
                            track = track,
                            isResolving = resolvingTrackId == track.id,
                            onClick = { onPlayTrack(idx) }
                        )
                    }
                }
            }
        }
    }
}
