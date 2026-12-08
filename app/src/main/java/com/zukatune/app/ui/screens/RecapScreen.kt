package com.zukatune.app.ui.screens

import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.R
import com.zukatune.app.model.RecapPeriod
import com.zukatune.app.model.RecapRankItem
import com.zukatune.app.model.RecapSnapshot
import com.zukatune.app.ui.MainViewModel
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AmoledBlack
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun RecapScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recapState by viewModel.recapState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val wasMainPlaying = remember { playbackState.isPlaying }

    var isMuted by rememberSaveable { mutableStateOf(false) }
    var shareStatusMessage by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val soundtrackPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    LaunchedEffect(Unit) {
        if (wasMainPlaying) {
            viewModel.setMainPlaybackPlaying(false)
        }
        viewModel.loadRecap(recapState.selectedPeriod)
    }

    val soundtrackVideoId = recapState.snapshot?.topSongVideoId
    LaunchedEffect(soundtrackVideoId) {
        if (soundtrackVideoId.isNullOrBlank()) {
            soundtrackPlayer.stop()
            soundtrackPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        val resolved = viewModel.resolveRecapSoundtrackUrl(soundtrackVideoId) ?: return@LaunchedEffect
        val (streamUrl, userAgent) = resolved
        val httpFactory = DefaultHttpDataSource.Factory().setUserAgent(userAgent)
        val sourceFactory = DefaultMediaSourceFactory(httpFactory)
        val mediaSource = sourceFactory.createMediaSource(MediaItem.fromUri(streamUrl))
        soundtrackPlayer.setMediaSource(mediaSource)
        soundtrackPlayer.volume = if (isMuted) 0f else 0.55f
        soundtrackPlayer.prepare()
        soundtrackPlayer.playWhenReady = true
    }

    LaunchedEffect(isMuted) {
        soundtrackPlayer.volume = if (isMuted) 0f else 0.55f
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                soundtrackPlayer.stop()
                soundtrackPlayer.release()
            }
            if (wasMainPlaying) {
                viewModel.setMainPlaybackPlaying(true)
            }
        }
    }

    val slideCount = 5
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { slideCount })

    fun triggerSavePng(snapshot: RecapSnapshot) {
        if (isExporting) return
        scope.launch {
            isExporting = true
            val res = RecapShareExporter.saveToGallery(context, snapshot)
            isExporting = false
            shareStatusMessage = res.fold(
                onSuccess = { it },
                onFailure = { "Gagal menyimpan gambar: ${it.message}" }
            )
        }
    }

    fun triggerSharePng(snapshot: RecapSnapshot) {
        if (isExporting) return
        scope.launch {
            isExporting = true
            val res = RecapShareExporter.exportShareUri(context, snapshot)
            isExporting = false
            res.onSuccess { uri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "Recap Musikku di ZukaTune (${snapshot.period.label})")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Recap Musik"))
            }.onFailure {
                shareStatusMessage = "Gagal membagikan gambar: ${it.message}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A0D14), AmoledBlack, Color(0xFF0C1219))
                )
            )
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // Segmented Story Progress Bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (idx in 0 until slideCount) {
                val active = idx <= pagerState.currentPage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) AccentCoral else Color.White.copy(alpha = 0.22f))
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                )
            }
        }

        // Top Bar: Title + Sound Mute + Share + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.Close, contentDescription = "Tutup Recap", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Recap Musikmu",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                recapState.snapshot?.let { snap ->
                    Text(
                        text = "${snap.period.label} · ${snap.sourceLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentCoral
                    )
                }
            }
            if (!soundtrackVideoId.isNullOrBlank()) {
                IconButton(onClick = { isMuted = !isMuted }) {
                    Icon(
                        painter = painterResource(
                            if (isMuted) R.drawable.ic_volume_off else R.drawable.ic_volume_up
                        ),
                        contentDescription = if (isMuted) "Bunyikan" else "Bisukan",
                        tint = Color.White
                    )
                }
            }
            recapState.snapshot?.let { snap ->
                IconButton(onClick = { triggerSharePng(snap) }, enabled = !isExporting) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = "Bagikan Recap",
                        tint = Color.White
                    )
                }
            }
        }

        // Period Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecapPeriod.entries.forEach { period ->
                val selected = period == recapState.selectedPeriod
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.loadRecap(period) },
                    label = { Text(period.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCoral,
                        selectedLabelColor = Color.White,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        shareStatusMessage?.let { msg ->
            Surface(
                color = AccentCoral.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
                    TextButton(onClick = { shareStatusMessage = null }) {
                        Text("Tutup", color = AccentCoral)
                    }
                }
            }
        }

        val snapshot = recapState.snapshot
        when {
            recapState.isLoading && snapshot == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentCoral)
                }
            }
            snapshot == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Belum ada data Recap untuk periode ini.", color = TextSecondary)
                }
            }
            else -> {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { slide ->
                    when (slide) {
                        0 -> RecapOverviewSlide(snapshot)
                        1 -> RecapArtistsSlide(snapshot)
                        2 -> RecapSongsSlide(snapshot)
                        3 -> RecapAlbumsSlide(snapshot)
                        else -> RecapShareSlide(
                            snapshot = snapshot,
                            isExporting = isExporting,
                            onSavePng = { triggerSavePng(snapshot) },
                            onSharePng = { triggerSharePng(snapshot) }
                        )
                    }
                }

                // Story Navigation Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
                        },
                        enabled = pagerState.currentPage > 0
                    ) {
                        Text("Sebelumnya")
                    }
                    Text(
                        text = "${pagerState.currentPage + 1} / $slideCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            if (pagerState.currentPage < slideCount - 1) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else {
                                triggerSharePng(snapshot)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral)
                    ) {
                        Text(if (pagerState.currentPage < slideCount - 1) "Berikutnya" else "Bagikan")
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapOverviewSlide(snapshot: RecapSnapshot) {
    val totalMins = (snapshot.totalMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMins / 60L
    val mins = totalMins % 60L
    val timeFormatted = if (hours > 0) "$hours jam $mins menit" else "$mins menit"
    val peakText = snapshot.peakHour?.let { "%02d:00".format(it) } ?: "Belum tercatat"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "RINGKASAN MENDENGARKAN",
            style = MaterialTheme.typography.labelLarge,
            color = AccentCoral,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = timeFormatted,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Text(
            text = "total waktu putar pada ${snapshot.period.label.lowercase()}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RecapMetricCard(
                label = "Total Putar",
                value = "${snapshot.totalPlays}",
                modifier = Modifier.weight(1f)
            )
            RecapMetricCard(
                label = "Lagu Unik",
                value = "${snapshot.uniqueTracks}",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        RecapMetricCard(
            label = "Jam Favorit Mendengarkan",
            value = peakText,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RecapMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = SurfaceElevated.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun RecapArtistsSlide(snapshot: RecapSnapshot) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "art_hdr") {
            Text(
                text = "Artis Teratas",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (snapshot.topArtists.isEmpty() && snapshot.spotifyTopArtists.isEmpty()) {
            item(key = "art_empty") {
                Text(
                    text = "Belum ada artis yang sering diputar (>= 10 detik per lagu).",
                    color = TextSecondary
                )
            }
        }
        itemsIndexed(snapshot.topArtists, key = { idx, a -> "ra_${idx}_${a.id}" }) { idx, item ->
            RecapRankCard(rank = idx + 1, item = item, accent = AccentCoral)
        }
        if (snapshot.spotifyTopArtists.isNotEmpty()) {
            item(key = "sp_art_hdr") {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spotify),
                        contentDescription = null,
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Top Artis Spotify",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1DB954)
                    )
                }
            }
            itemsIndexed(snapshot.spotifyTopArtists.take(5), key = { idx, a -> "rsa_${idx}_${a.id}" }) { idx, artist ->
                RecapRankCard(
                    rank = idx + 1,
                    item = RecapRankItem(
                        id = artist.id,
                        title = artist.name,
                        subtitle = artist.genres.take(2).joinToString(" · "),
                        artworkUrl = artist.thumbnailUrl
                    ),
                    accent = Color(0xFF1DB954),
                    showStats = false
                )
            }
        }
    }
}

@Composable
private fun RecapSongsSlide(snapshot: RecapSnapshot) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "song_hdr") {
            Text(
                text = "Lagu Teratas",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (snapshot.topSongs.isEmpty() && snapshot.spotifyTopTracks.isEmpty()) {
            item(key = "song_empty") {
                Text(
                    text = "Putar lagu minimal 10 detik untuk melihat peringkat lagu favoritmu.",
                    color = TextSecondary
                )
            }
        }
        itemsIndexed(snapshot.topSongs, key = { idx, s -> "rs_${idx}_${s.id}" }) { idx, item ->
            RecapRankCard(rank = idx + 1, item = item, accent = AccentCoral)
        }
        if (snapshot.spotifyTopTracks.isNotEmpty()) {
            item(key = "sp_song_hdr") {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spotify),
                        contentDescription = null,
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Top Lagu Spotify",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1DB954)
                    )
                }
            }
            itemsIndexed(snapshot.spotifyTopTracks.take(5), key = { idx, t -> "rss_${idx}_${t.id}" }) { idx, track ->
                RecapRankCard(
                    rank = idx + 1,
                    item = RecapRankItem(
                        id = track.id,
                        title = track.title,
                        subtitle = track.artist,
                        artworkUrl = track.thumbnailUrl
                    ),
                    accent = Color(0xFF1DB954),
                    showStats = false
                )
            }
        }
    }
}

@Composable
private fun RecapAlbumsSlide(snapshot: RecapSnapshot) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "alb_hdr") {
            Text(
                text = "Album Teratas",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (snapshot.topAlbums.isEmpty()) {
            item(key = "alb_empty") {
                Text(
                    text = "Putar lagu dari album untuk melihat album yang paling sering kamu dengar.",
                    color = TextSecondary
                )
            }
        } else {
            itemsIndexed(snapshot.topAlbums, key = { idx, a -> "ralb_${idx}_${a.id}" }) { idx, item ->
                RecapRankCard(rank = idx + 1, item = item, accent = AccentCoral)
            }
        }
    }
}

@Composable
private fun RecapShareSlide(
    snapshot: RecapSnapshot,
    isExporting: Boolean,
    onSavePng: () -> Unit,
    onSharePng: () -> Unit
) {
    val totalMins = (snapshot.totalMs / 60_000L).coerceAtLeast(0L)
    val timeLabel = if (totalMins >= 60) "${totalMins / 60} jam ${totalMins % 60} mnt" else "$totalMins menit"
    val topArtist = snapshot.topArtists.firstOrNull()?.title
        ?: snapshot.spotifyTopArtists.firstOrNull()?.name
        ?: "Belum ada data"
    val topSongs = if (snapshot.topSongs.isNotEmpty()) {
        snapshot.topSongs.take(5).map { it.title to it.subtitle }
    } else {
        snapshot.spotifyTopTracks.take(5).map { it.title to it.artist }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = SurfaceElevated.copy(alpha = 0.92f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = "ZukaTune Recap · ${snapshot.period.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentCoral,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$timeLabel · ${snapshot.totalPlays} putar",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Artis #1: $topArtist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                if (topSongs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Lagu Teratas:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    topSongs.forEachIndexed { idx, (title, artist) ->
                        Text(
                            text = "${idx + 1}. $title — $artist",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onSharePng,
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isExporting) "Memproses PNG..." else "Bagikan Kartu Recap (PNG)")
            }
            OutlinedButton(
                onClick = onSavePng,
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan ke Galeri")
            }
        }
    }
}

@Composable
private fun RecapRankCard(
    rank: Int,
    item: RecapRankItem,
    accent: Color,
    showStats: Boolean = true
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceDark.copy(alpha = 0.92f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                if (item.artworkUrl.isNotBlank()) {
                    val req = remember(item.artworkUrl) {
                        ImageRequest.Builder(context)
                            .data(item.artworkUrl)
                            .size(Size(180, 180))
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
                val metaParts = buildList {
                    if (item.subtitle.isNotBlank()) add(item.subtitle)
                    if (showStats && item.playCount > 0) {
                        val mins = (item.totalMs / 60_000L).coerceAtLeast(0L)
                        add("${item.playCount}x · $mins mnt")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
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
