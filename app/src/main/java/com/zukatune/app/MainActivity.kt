package com.zukatune.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zukatune.app.auth.LoginActivity
import com.zukatune.app.auth.SpotifyLoginActivity
import com.zukatune.app.model.Song
import com.zukatune.app.ui.MainViewModel
import com.zukatune.app.ui.components.AddToPlaylistDialog
import com.zukatune.app.ui.components.LocalTrackExtraActions
import com.zukatune.app.ui.components.SongInfoDialog
import com.zukatune.app.ui.components.TrackExtraActions
import com.zukatune.app.ui.screens.ArtistScreen
import com.zukatune.app.ui.screens.HomeScreen
import com.zukatune.app.ui.screens.LyricsScreen
import com.zukatune.app.ui.screens.PlayerScreen
import com.zukatune.app.ui.screens.RecapScreen
import com.zukatune.app.ui.theme.AccentColorMode
import com.zukatune.app.ui.theme.LocalThemeSpec
import com.zukatune.app.ui.theme.ZukaTuneTheme
import com.zukatune.app.ui.theme.rememberCoverAmbientPalette

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as ZukaTuneApp).container

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(appContainer)
    }

    private var openLyricsSignal by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* playback still works even if notification permission is declined */ }

    private val ytMusicLoginLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val cookie = data?.getStringExtra(LoginActivity.EXTRA_COOKIE).orEmpty()
            val dataSyncId = data?.getStringExtra(LoginActivity.EXTRA_DATA_SYNC_ID)
            val visitorData = data?.getStringExtra(LoginActivity.EXTRA_VISITOR_DATA)
            if (cookie.isNotBlank()) {
                mainViewModel.completeAccountLogin(cookie, dataSyncId, visitorData)
            }
        }
    }

    private val spotifyLoginLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val spDc = data?.getStringExtra(SpotifyLoginActivity.EXTRA_SP_DC).orEmpty()
            val spKey = data?.getStringExtra(SpotifyLoginActivity.EXTRA_SP_KEY).orEmpty()
            if (spDc.isNotBlank()) {
                mainViewModel.completeSpotifyLogin(spDc, spKey)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0A0A0D")),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0A0A0D"))
        )

        requestNotificationPermissionIfNeeded()
        appContainer.playerController.connect()
        handleDeepLinkIntent(intent)

        setContent {
            val themeConfig by mainViewModel.themeConfig.collectAsStateWithLifecycle()
            val playbackState by mainViewModel.playbackState.collectAsStateWithLifecycle()
            val extractCoverAccent = themeConfig.accentMode == AccentColorMode.DYNAMIC_COVER &&
                !themeConfig.isBatterySaver
            val coverAmbient = rememberCoverAmbientPalette(
                song = playbackState.currentSong,
                enabled = extractCoverAccent
            )

            ZukaTuneTheme(
                themeConfig = themeConfig,
                dynamicCoverAccent = if (extractCoverAccent) coverAmbient.accent else null
            ) {
                val themeSpec = LocalThemeSpec.current
                LaunchedEffect(themeSpec.preset, themeSpec.trueOledBlack) {
                    val barStyle = when {
                        themeSpec.trueOledBlack -> SystemBarStyle.dark(android.graphics.Color.BLACK)
                        themeSpec.isMinimalInstant -> SystemBarStyle.dark(android.graphics.Color.parseColor("#0A0A0D"))
                        else -> SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                }

                val navController = rememberNavController()

                fun navigateToArtist(name: String, browseId: String?) {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) return
                    val route = buildString {
                        append("artist?name=").append(Uri.encode(cleanName))
                        val cleanBrowse = browseId?.trim()?.takeIf { it.isNotEmpty() }
                        if (cleanBrowse != null) {
                            append("&browseId=").append(Uri.encode(cleanBrowse))
                        }
                    }
                    navController.navigate(route) {
                        launchSingleTop = false
                    }
                }

                LaunchedEffect(openLyricsSignal) {
                    if (openLyricsSignal) {
                        openLyricsSignal = false
                        navController.navigate(ROUTE_LYRICS) {
                            launchSingleTop = true
                        }
                    }
                }

                val likedIds by mainViewModel.likedVideoIds.collectAsStateWithLifecycle()
                val cachedIds by mainViewModel.cachedVideoIds.collectAsStateWithLifecycle()
                val audioQuality by mainViewModel.audioQuality.collectAsStateWithLifecycle()
                val playlists by mainViewModel.playlists.collectAsStateWithLifecycle()
                var songForInfoDialog by remember { mutableStateOf<Song?>(null) }
                var songForPlaylistDialogGlobal by remember { mutableStateOf<Song?>(null) }

                songForInfoDialog?.let { infoSong ->
                    SongInfoDialog(
                        song = infoSong,
                        audioQuality = audioQuality,
                        isLiked = infoSong.videoId in likedIds,
                        isCached = infoSong.videoId in cachedIds,
                        fullPlayCount = mainViewModel.getFullPlayCount(infoSong.videoId),
                        onDismiss = { songForInfoDialog = null }
                    )
                }

                songForPlaylistDialogGlobal?.let { plSong ->
                    AddToPlaylistDialog(
                        song = plSong,
                        playlists = playlists,
                        onDismiss = { songForPlaylistDialogGlobal = null },
                        onSelectPlaylist = { playlistId -> mainViewModel.addSongToPlaylist(playlistId, plSong) },
                        onCreateNewPlaylist = { name -> mainViewModel.createPlaylist(name, initialSong = plSong) }
                    )
                }

                CompositionLocalProvider(
                    LocalTrackExtraActions provides TrackExtraActions(
                        onStartRadio = mainViewModel::startSongRadio,
                        onShowSongInfo = { songForInfoDialog = it },
                        onDownloadSong = mainViewModel::downloadSong,
                        onAddToPlaylist = { songForPlaylistDialogGlobal = it }
                    )
                ) {
                    val transitionMs = themeSpec.navTransitionDurationMs
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        enterTransition = {
                            if (themeSpec.enableAnimations) fadeIn(tween(transitionMs)) else EnterTransition.None
                        },
                        exitTransition = {
                            if (themeSpec.enableAnimations) fadeOut(tween(200)) else ExitTransition.None
                        },
                        popEnterTransition = {
                            if (themeSpec.enableAnimations) fadeIn(tween(transitionMs)) else EnterTransition.None
                        },
                        popExitTransition = {
                            if (themeSpec.enableAnimations) fadeOut(tween(200)) else ExitTransition.None
                        }
                    ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            viewModel = mainViewModel,
                            onOpenPlayer = {
                                navController.navigate(ROUTE_PLAYER) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenArtist = ::navigateToArtist,
                            onLaunchYtMusicLogin = { clearCookies ->
                                ytMusicLoginLauncher.launch(
                                    LoginActivity.createIntent(this@MainActivity, clearCookies)
                                )
                            },
                            onRequestNotificationPermission = {
                                requestNotificationPermissionIfNeeded()
                            },
                            onLaunchSpotifyLogin = {
                                spotifyLoginLauncher.launch(
                                    SpotifyLoginActivity.createIntent(this@MainActivity, clearExistingCookies = true)
                                )
                            },
                            onOpenRecap = {
                                navController.navigate(ROUTE_RECAP) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(
                        route = ROUTE_PLAYER,
                        enterTransition = {
                            if (themeSpec.enableAnimations) {
                                slideIntoContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Up,
                                    animationSpec = tween(280)
                                ) + fadeIn(tween(220))
                            } else {
                                EnterTransition.None
                            }
                        },
                        popExitTransition = {
                            if (themeSpec.enableAnimations) {
                                slideOutOfContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Down,
                                    animationSpec = tween(260)
                                ) + fadeOut(tween(200))
                            } else {
                                ExitTransition.None
                            }
                        }
                    ) {
                        PlayerScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenLyrics = {
                                navController.navigate(ROUTE_LYRICS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenArtist = ::navigateToArtist
                        )
                    }
                    composable(ROUTE_LYRICS) {
                        LyricsScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenArtist = ::navigateToArtist,
                            onRequestNotificationPermission = {
                                requestNotificationPermissionIfNeeded()
                            }
                        )
                    }
                    composable(ROUTE_RECAP) {
                        RecapScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = ROUTE_ARTIST,
                        arguments = listOf(
                            navArgument("name") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("browseId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val artistName = backStackEntry.arguments?.getString("name").orEmpty()
                        val artistBrowseId = backStackEntry.arguments?.getString("browseId")
                        ArtistScreen(
                            artistName = artistName,
                            artistBrowseId = artistBrowseId,
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = {
                                navController.navigate(ROUTE_PLAYER) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenArtist = ::navigateToArtist
                        )
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        appContainer.playerController.connect()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_LYRICS, false) == true) {
            intent.removeExtra(EXTRA_OPEN_LYRICS)
            openLyricsSignal = true
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_LYRICS = "extra_open_lyrics"
        private const val ROUTE_HOME = "home"
        private const val ROUTE_PLAYER = "player"
        private const val ROUTE_LYRICS = "lyrics"
        private const val ROUTE_RECAP = "recap"
        private const val ROUTE_ARTIST = "artist?name={name}&browseId={browseId}"
    }
}
