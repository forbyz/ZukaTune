package com.zukatune.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zukatune.app.R
import com.zukatune.app.data.auth.AuthSession
import com.zukatune.app.model.AccountSource
import com.zukatune.app.model.AccountSourceHierarchy
import com.zukatune.app.model.SourceTabSpec
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

val SpotifyGreen = Color(0xFF1DB954)

@Composable
fun AccountSourceSlider(
    selectedSource: AccountSource,
    ytLoggedIn: Boolean,
    spotifyLoggedIn: Boolean,
    onSelectSource: (AccountSource) -> Unit,
    includeLocal: Boolean = true,
    allowGuestYtMusic: Boolean = false,
    modifier: Modifier = Modifier
) {
    val slides = remember(ytLoggedIn, spotifyLoggedIn, includeLocal, allowGuestYtMusic) {
        AccountSourceHierarchy.resolveSlides(
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            includeLocal = includeLocal,
            allowGuestYtMusic = allowGuestYtMusic
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        slides.forEach { spec ->
            val selected = spec.source == selectedSource
            val activeContainerColor = when (spec.source) {
                AccountSource.YT_MUSIC -> AccentCoral
                AccountSource.SPOTIFY -> SpotifyGreen
                AccountSource.LOCAL -> SurfaceElevated
                AccountSource.ADD_ACCOUNT -> AccentCoral.copy(alpha = 0.24f)
            }
            val border = if (selected) {
                when (spec.source) {
                    AccountSource.LOCAL -> BorderStroke(1.dp, AccentCoral)
                    AccountSource.ADD_ACCOUNT -> BorderStroke(1.dp, AccentCoral)
                    else -> null
                }
            } else {
                BorderStroke(1.dp, DividerSubtle)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (selected) activeContainerColor else SurfaceDark,
                border = border,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectSource(spec.source) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (spec.source) {
                        AccountSource.SPOTIFY -> Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            tint = if (selected) Color.Black else SpotifyGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        AccountSource.YT_MUSIC -> Icon(
                            painter = painterResource(R.drawable.ic_library_music),
                            contentDescription = null,
                            tint = if (selected) Color.White else AccentCoral,
                            modifier = Modifier.size(15.dp)
                        )
                        AccountSource.LOCAL -> Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = if (selected) AccentCoral else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        AccountSource.ADD_ACCOUNT -> Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = AccentCoral,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    val textColor = when {
                        selected && spec.source == AccountSource.SPOTIFY -> Color.Black
                        selected -> Color.White
                        spec.source == AccountSource.ADD_ACCOUNT -> AccentCoral
                        else -> Color.White
                    }
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AddAccountPromptCard(
    missingTarget: AccountSource?,
    ytLoggedIn: Boolean,
    spotifyLoggedIn: Boolean,
    onConnectYtMusic: () -> Unit,
    onConnectSpotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, DividerSubtle),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val title = when (missingTarget) {
                AccountSource.SPOTIFY -> "Hubungkan Akun Spotify"
                AccountSource.YT_MUSIC -> "Hubungkan Akun YouTube Music"
                else -> "Tambahkan Akun Streaming"
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Sinkronkan Favorit, Album, Playlist, dan statistik Recap musikmu dalam 1 ketukan.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!ytLoggedIn && (missingTarget == null || missingTarget == AccountSource.YT_MUSIC)) {
                    Button(
                        onClick = onConnectYtMusic,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Login YouTube Music", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!spotifyLoggedIn && (missingTarget == null || missingTarget == AccountSource.SPOTIFY)) {
                    Button(
                        onClick = onConnectSpotify,
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Hubungkan Spotify (1-Ketuk)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AccountCardSliderSection(
    selectedSource: AccountSource,
    onSelectSource: (AccountSource) -> Unit,
    ytSession: AuthSession?,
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
    offlineSongCount: Int,
    deviceFolderCount: Int = 0,
    deviceAudioCount: Int = 0
) {
    val slides: List<SourceTabSpec> = remember(ytSession?.isLoggedIn, spotifyLoggedIn) {
        AccountSourceHierarchy.resolveSlides(ytSession?.isLoggedIn == true, spotifyLoggedIn)
    }
    val initialPage = slides.indexOfFirst { it.source == selectedSource }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { slides.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedSource, slides) {
        val idx = slides.indexOfFirst { it.source == selectedSource }
        if (idx >= 0 && pagerState.currentPage != idx) {
            pagerState.animateScrollToPage(idx)
        }
    }

    LaunchedEffect(pagerState.currentPage, slides) {
        slides.getOrNull(pagerState.currentPage)?.source?.let { pageSource ->
            if (pageSource != selectedSource) {
                onSelectSource(pageSource)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AccountSourceSlider(
            selectedSource = selectedSource,
            ytLoggedIn = ytSession?.isLoggedIn == true,
            spotifyLoggedIn = spotifyLoggedIn,
            onSelectSource = { target ->
                onSelectSource(target)
                val targetIdx = slides.indexOfFirst { it.source == target }
                if (targetIdx >= 0) {
                    coroutineScope.launch { pagerState.animateScrollToPage(targetIdx) }
                }
            }
        )

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) { pageIdx ->
            val spec = slides[pageIdx]
            when (spec.source) {
                AccountSource.YT_MUSIC -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, AccentCoral.copy(alpha = 0.40f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AccountAvatar(
                                    avatarUrl = ytSession?.account?.avatarUrl.orEmpty(),
                                    isLoggedIn = ytSession?.isLoggedIn == true,
                                    sizeDp = 44
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ytSession?.account?.name?.ifBlank { "Akun YouTube Music" } ?: "Akun YouTube Music",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ytSession?.account?.email?.ifBlank { ytSession.account?.handle.orEmpty() }
                                            ?.ifBlank { "YT Music • Sinkronisasi aktif" }
                                            ?: "YT Music • Sinkronisasi aktif",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isYtSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentCoral)
                                }
                            }
                            if (ytExpired) {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onConnectYtMusic,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Sesi Habis • Masuk Kembali")
                                }
                            } else {
                                if (!ytStatusMessage.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(ytStatusMessage, style = MaterialTheme.typography.labelSmall, color = AccentCoral, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = onSyncYtMusic,
                                        enabled = !isYtSyncing,
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sinkronkan")
                                    }
                                    OutlinedButton(onClick = onLogoutYtMusic, modifier = Modifier.weight(1f)) {
                                        Text("Logout")
                                    }
                                }
                            }
                        }
                    }
                }

                AccountSource.SPOTIFY -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SpotifyGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = SpotifyGreen.copy(alpha = 0.18f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_spotify),
                                            contentDescription = null,
                                            tint = SpotifyGreen,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        if (!spotifyAvatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = spotifyAvatarUrl,
                                                contentDescription = spotifyDisplayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .clip(CircleShape)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spotifyDisplayName?.ifBlank { "Akun Spotify" } ?: "Akun Spotify",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = spotifyEmailOrHandle?.ifBlank { "Spotify Web Player Terhubung" }
                                            ?: "Spotify Web Player Terhubung",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSpotifySyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SpotifyGreen)
                                }
                            }
                            if (!spotifyStatusMessage.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(spotifyStatusMessage, style = MaterialTheme.typography.labelSmall, color = SpotifyGreen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onSyncSpotify,
                                    enabled = !isSpotifySyncing,
                                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sinkronkan", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onLogoutSpotify, modifier = Modifier.weight(1f)) {
                                    Text("Logout")
                                }
                            }
                        }
                    }
                }

                AccountSource.LOCAL -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, DividerSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = AccentCoral.copy(alpha = 0.2f), modifier = Modifier.size(44.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = AccentCoral, modifier = Modifier.size(24.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Koleksi Perangkat (Lokal)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(
                                        text = if (deviceFolderCount > 0 || deviceAudioCount > 0) {
                                            "$deviceFolderCount folder • $deviceAudioCount lagu • $offlineSongCount cache offline"
                                        } else {
                                            "$localFavCount favorit • $localPlaylistCount playlist • $offlineSongCount cache"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (ytSession?.isLoggedIn != true || !spotifyLoggedIn) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Geser ke kanan untuk menghubungkan akun YouTube Music atau Spotify.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentCoral
                                )
                            }
                        }
                    }
                }

                AccountSource.ADD_ACCOUNT -> {
                    AddAccountPromptCard(
                        missingTarget = spec.missingTarget,
                        ytLoggedIn = ytSession?.isLoggedIn == true,
                        spotifyLoggedIn = spotifyLoggedIn,
                        onConnectYtMusic = onConnectYtMusic,
                        onConnectSpotify = onConnectSpotify,
                        modifier = Modifier.padding(horizontal = 0.dp, vertical = 0.dp)
                    )
                }
            }
        }
    }
}
