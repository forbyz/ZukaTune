package com.zukatune.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.zukatune.app.R
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.AudioQuality
import com.zukatune.app.model.Song
import com.zukatune.app.ui.LyricsUiState
import com.zukatune.app.ui.MainViewModel
import com.zukatune.app.ui.components.AddToPlaylistDialog
import com.zukatune.app.ui.components.ArtistPickerSheet
import com.zukatune.app.ui.components.CoverArt
import com.zukatune.app.ui.components.QueueRemovalUndoBanner
import com.zukatune.app.ui.components.SongActionSheet
import com.zukatune.app.ui.components.SongInfoDialog
import com.zukatune.app.ui.components.dispatchArtistNavigation
import com.zukatune.app.ui.components.formatDurationMs
import com.zukatune.app.ui.components.formatDurationSec
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AmoledBlack
import com.zukatune.app.ui.theme.BlurredArtworkBackdrop
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.LocalThemeSpec
import com.zukatune.app.ui.theme.PlayerLayout
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import com.zukatune.app.ui.theme.liquidGlassSurface
import com.zukatune.app.ui.theme.oledOutlineBorder
import com.zukatune.app.ui.theme.pressBounce
import com.zukatune.app.ui.theme.rememberCoverAmbientPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (name: String, browseId: String?) -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val cachedIds by viewModel.cachedVideoIds.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingVideoIds.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val playerStyleConfig by viewModel.playerStyleConfig.collectAsStateWithLifecycle()
    val themeSpec = LocalThemeSpec.current
    val effectiveDynamicBackdrop = playerStyleConfig.dynamicBackdrop && themeSpec.allowDynamicBackdrop
    val effectiveCoverScaleAnimation = playerStyleConfig.coverScaleAnimation && themeSpec.allowCoverScaleAnimation
    val effectivePlayerStyleConfig = playerStyleConfig.copy(
        dynamicBackdrop = effectiveDynamicBackdrop,
        coverScaleAnimation = effectiveCoverScaleAnimation
    )
    val lastRemovedQueueItem by viewModel.lastRemovedQueueItem.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val lyricsEnhancement by viewModel.lyricsEnhancement.collectAsStateWithLifecycle()
    val lyricsDisplayPrefs by viewModel.lyricsDisplayPrefs.collectAsStateWithLifecycle()
    val lyricsOffsets by viewModel.lyricsOffsets.collectAsStateWithLifecycle()

    var showQualityDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showPlayerMenuSheet by remember { mutableStateOf(false) }
    var showSongInfoDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var queueActionTarget by remember { mutableStateOf<Pair<Int, Song>?>(null) }
    var showRemoveDownloadDialog by remember { mutableStateOf(false) }
    var artistPickerCandidates by remember { mutableStateOf<List<ArtistRef>?>(null) }
    val context = LocalContext.current

    LaunchedEffect(lastRemovedQueueItem) {
        if (lastRemovedQueueItem != null) {
            delay(4_500L)
            viewModel.dismissUndoRemoval()
        }
    }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    val song = playbackState.currentSong

    val shouldLoadInlineLyrics = playerStyleConfig.layout == PlayerLayout.APPLE_MUSIC &&
        effectivePlayerStyleConfig.showInlineLyrics &&
        song != null
    LaunchedEffect(song?.videoId, shouldLoadInlineLyrics) {
        if (shouldLoadInlineLyrics) {
            viewModel.loadLyricsForCurrentSong(forceRefresh = false)
        }
    }

    val openArtistForSong: (Song) -> Unit = { targetSong ->
        dispatchArtistNavigation(
            song = targetSong,
            onNavigate = onOpenArtist,
            onPickMultiple = { artistPickerCandidates = it }
        )
    }

    if (showQualityDialog) {
        AudioQualityDialog(
            current = audioQuality,
            onDismiss = { showQualityDialog = false },
            onSelect = {
                viewModel.setAudioQuality(it)
                showQualityDialog = false
            }
        )
    }

    val playlistTarget = songForPlaylistDialog ?: if (showPlaylistDialog) song else null
    if (playlistTarget != null) {
        AddToPlaylistDialog(
            song = playlistTarget,
            playlists = playlists,
            onDismiss = {
                showPlaylistDialog = false
                songForPlaylistDialog = null
            },
            onSelectPlaylist = { viewModel.addSongToPlaylist(it, playlistTarget) },
            onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, initialSong = playlistTarget) }
        )
    }

    if (showSaveQueueDialog) {
        SaveQueueToPlaylistDialog(
            queueSongs = playbackState.queue,
            onDismiss = { showSaveQueueDialog = false },
            onConfirm = { name, songsToSave ->
                viewModel.createPlaylistFromSongs(name, songsToSave)
                Toast.makeText(
                    context,
                    "Playlist \"$name\" dibuat (${songsToSave.size} lagu)",
                    Toast.LENGTH_SHORT
                ).show()
                showSaveQueueDialog = false
            }
        )
    }

    queueActionTarget?.let { (qIdx, qSong) ->
        val isCur = qIdx == playbackState.currentIndex
        val qDownloaded = qSong.videoId in cachedIds
        val qDownloading = qSong.videoId in downloadingIds
        SongActionSheet(
            song = qSong,
            isLiked = qSong.videoId in likedIds,
            isInQueue = !isCur,
            canMoveToNext = !isCur && playbackState.queue.size > 1,
            isDownloaded = qDownloaded,
            isDownloading = qDownloading,
            onDismiss = { queueActionTarget = null },
            onPlayAfterThis = { viewModel.playAfterThis(qSong) },
            onPlayNext = { viewModel.playNext(qSong) },
            onAddToQueue = { viewModel.addToQueue(qSong) },
            onMoveToNextInQueue = { viewModel.moveQueueItemToNext(qIdx) },
            onRemoveFromQueue = { viewModel.removeFromQueue(qIdx) },
            onToggleLike = { viewModel.toggleLike(qSong) },
            onAddToPlaylist = { songForPlaylistDialog = qSong },
            onOpenArtist = {
                showQueueSheet = false
                openArtistForSong(qSong)
            },
            onDownload = if (qSong.isLocalFile) null else { { viewModel.downloadSong(qSong) } },
            onRemoveDownload = if (qSong.isLocalFile) null else { { viewModel.removeDownloadedSong(qSong.videoId) } }
        )
    }

    if (showPlayerMenuSheet && song != null) {
        val songIsLiked = song.videoId in likedIds
        val songIsDownloaded = song.videoId in cachedIds
        val songIsDownloading = song.videoId in downloadingIds
        ModalBottomSheet(
            onDismissRequest = { showPlayerMenuSheet = false },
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
                    CoverArt(song = song, decodeSizePx = 200, displaySize = 48.dp, cornerRadius = 8.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = DividerSubtle, modifier = Modifier.padding(vertical = 6.dp))

                if (!song.isLocalFile) {
                    PlayerMenuSheetItem(
                        iconRes = R.drawable.ic_auto_awesome,
                        label = "Mulai Radio",
                        tint = AccentCoral,
                        onClick = {
                            viewModel.startSongRadio(song)
                            showPlayerMenuSheet = false
                        }
                    )
                }
                PlayerMenuSheetItem(
                    iconVector = Icons.Default.Add,
                    label = "Tambah ke Playlist",
                    onClick = {
                        showPlayerMenuSheet = false
                        showPlaylistDialog = true
                    }
                )
                if (playbackState.queue.isNotEmpty()) {
                    PlayerMenuSheetItem(
                        iconRes = R.drawable.ic_playlist_add,
                        label = "Simpan Antrean ke Playlist Baru",
                        onClick = {
                            showPlayerMenuSheet = false
                            showSaveQueueDialog = true
                        }
                    )
                }
                PlayerMenuSheetItem(
                    iconVector = if (songIsLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = if (songIsLiked) "Hapus dari Favorit" else "Tambah ke Favorit",
                    tint = if (songIsLiked) AccentCoral else Color.White,
                    onClick = {
                        viewModel.toggleLike(song)
                        showPlayerMenuSheet = false
                    }
                )
                PlayerMenuSheetItem(
                    iconVector = Icons.Default.Info,
                    label = "Info Lagu",
                    onClick = {
                        showPlayerMenuSheet = false
                        showSongInfoDialog = true
                    }
                )
                PlayerMenuSheetItem(
                    iconRes = R.drawable.ic_share,
                    label = "Bagikan",
                    onClick = {
                        showPlayerMenuSheet = false
                        shareSong(context, song)
                    }
                )
                val nextLayout = if (playerStyleConfig.layout == PlayerLayout.NATIVE) {
                    PlayerLayout.APPLE_MUSIC
                } else {
                    PlayerLayout.NATIVE
                }
                PlayerMenuSheetItem(
                    iconRes = R.drawable.ic_settings,
                    label = "Ganti Tampilan: ${nextLayout.label}",
                    onClick = {
                        viewModel.updatePlayerStyleConfig { it.copy(layout = nextLayout) }
                        showPlayerMenuSheet = false
                    }
                )
                if (!song.isLocalFile) {
                    when {
                        songIsDownloaded -> {
                            PlayerMenuSheetItem(
                                iconRes = R.drawable.ic_download_done,
                                label = "Hapus Unduhan Offline",
                                tint = AccentCoral,
                                onClick = {
                                    showPlayerMenuSheet = false
                                    showRemoveDownloadDialog = true
                                }
                            )
                        }
                        songIsDownloading -> {
                            PlayerMenuSheetItem(
                                iconRes = R.drawable.ic_download,
                                label = "Sedang Mengunduh...",
                                tint = AccentCoral,
                                onClick = { showPlayerMenuSheet = false }
                            )
                        }
                        else -> {
                            PlayerMenuSheetItem(
                                iconRes = R.drawable.ic_download,
                                label = "Unduh Lagu",
                                onClick = {
                                    viewModel.downloadSong(song)
                                    showPlayerMenuSheet = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSongInfoDialog && song != null) {
        val songIsLiked = song.videoId in likedIds
        val songIsDownloaded = song.videoId in cachedIds
        val fullPlayCount = viewModel.getFullPlayCount(song.videoId)
        SongInfoDialog(
            song = song,
            audioQuality = audioQuality,
            isLiked = songIsLiked,
            isCached = songIsDownloaded,
            fullPlayCount = fullPlayCount,
            onDismiss = { showSongInfoDialog = false }
        )
    }

    if (showRemoveDownloadDialog && song != null) {
        AlertDialog(
            onDismissRequest = { showRemoveDownloadDialog = false },
            title = { Text("Hapus Unduhan") },
            text = { Text("Hapus \"${song.title}\" dari cache offline?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeDownloadedSong(song.videoId)
                        showRemoveDownloadDialog = false
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDownloadDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    artistPickerCandidates?.let { refs ->
        ArtistPickerSheet(
            artists = refs,
            onDismiss = { artistPickerCandidates = null },
            onSelectArtist = { ref -> onOpenArtist(ref.name, ref.browseId) }
        )
    }

    if (showQueueSheet) {
        val currentIdx = playbackState.currentIndex
        val orderedEntries = remember(playbackState.queue, playbackState.playbackOrder) {
            val q = playbackState.queue
            val order = playbackState.playbackOrder
                .filter { it in q.indices }
                .ifEmpty { q.indices.toList() }
            order.map { idx -> idx to q[idx] }
        }
        val currentPos = remember(orderedEntries, currentIdx) {
            orderedEntries.indexOfFirst { it.first == currentIdx }
        }
        val playedEntries = remember(orderedEntries, currentPos) {
            if (currentPos > 0) orderedEntries.subList(0, currentPos) else emptyList()
        }
        val currentEntry = orderedEntries.getOrNull(currentPos)
        val upcomingAll = remember(orderedEntries, currentPos) {
            if (currentPos >= 0) orderedEntries.drop(currentPos + 1) else orderedEntries
        }
        val upcomingManual = remember(upcomingAll) {
            upcomingAll.filter { !it.second.isAutoRadio }
        }
        val upcomingRadio = remember(upcomingAll) {
            upcomingAll.filter { it.second.isAutoRadio }
        }

        fun upcomingItemKey(idx: Int, s: Song): String =
            "q_up_${s.queueEntryId.ifBlank { "${idx}_${s.videoId}" }}"

        val queueListState = rememberLazyListState()
        LaunchedEffect(showQueueSheet) {
            if (showQueueSheet && currentPos > 0) {
                queueListState.scrollToItem(currentPos)
            }
        }
        val reorderableQueueState = rememberReorderableLazyListState(queueListState) { from, to ->
            val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
            val toKey = to.key as? String ?: return@rememberReorderableLazyListState
            val fromEntry = upcomingAll.firstOrNull { upcomingItemKey(it.first, it.second) == fromKey }
                ?: return@rememberReorderableLazyListState
            val toEntry = upcomingAll.firstOrNull { upcomingItemKey(it.first, it.second) == toKey }
                ?: return@rememberReorderableLazyListState
            if (fromEntry.first != toEntry.first) {
                viewModel.moveQueueItem(fromEntry.first, toEntry.first)
            }
        }

        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { !reorderableQueueState.isAnyItemDragging }
        )

        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Antrean Putar (${playbackState.queue.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (upcomingAll.size > 1) {
                            Text(
                                text = "Tahan & geser lagu untuk ubah urutan",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setAutoplayEnabled(!autoplayEnabled) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Putar Otomatis",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (autoplayEnabled) Color.White else TextSecondary
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = autoplayEnabled,
                            onCheckedChange = viewModel::setAutoplayEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccentCoral
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shuffleActive = playbackState.shuffleEnabled
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (shuffleActive) AccentCoral.copy(alpha = 0.22f) else SurfaceElevated,
                        border = if (shuffleActive) BorderStroke(1.dp, AccentCoral.copy(alpha = 0.7f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = viewModel::toggleShuffle)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shuffle),
                                contentDescription = "Acak",
                                tint = if (shuffleActive) AccentCoral else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Acak",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (shuffleActive) Color.White else TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                    val repeatIconRes = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                        R.drawable.ic_repeat_one
                    } else {
                        R.drawable.ic_repeat
                    }
                    val repeatLabel = when (playbackState.repeatMode) {
                        Player.REPEAT_MODE_ALL -> "Ulangi Semua"
                        Player.REPEAT_MODE_ONE -> "Ulangi 1"
                        else -> "Ulangi"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (repeatActive) AccentCoral.copy(alpha = 0.22f) else SurfaceElevated,
                        border = if (repeatActive) BorderStroke(1.dp, AccentCoral.copy(alpha = 0.7f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = viewModel::cycleRepeatMode)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                painter = painterResource(repeatIconRes),
                                contentDescription = "Ulangi",
                                tint = if (repeatActive) AccentCoral else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = repeatLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (repeatActive) Color.White else TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (playbackState.queue.isNotEmpty()) {
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showSaveQueueDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_playlist_add),
                                contentDescription = null,
                                tint = AccentCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Simpan Antrean ke Playlist Baru",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                lastRemovedQueueItem?.let { removed ->
                    QueueRemovalUndoBanner(
                        removedTitle = removed.song.title,
                        onUndo = viewModel::undoRemoveFromQueue,
                        onDismiss = viewModel::dismissUndoRemoval
                    )
                }

                LazyColumn(
                    state = queueListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    if (playedEntries.isNotEmpty()) {
                        items(
                            playedEntries,
                            key = { "q_played_${it.second.queueEntryId.ifBlank { "${it.first}_${it.second.videoId}" }}" }
                        ) { entry ->
                            val (idx, item) = entry
                            QueueItemRow(
                                item = item,
                                isCurrent = false,
                                onJump = {
                                    viewModel.jumpToQueueIndex(idx)
                                    showQueueSheet = false
                                },
                                onOpenActions = { queueActionTarget = entry },
                                onOpenArtist = {
                                    showQueueSheet = false
                                    openArtistForSong(item)
                                },
                                modifier = Modifier.alpha(0.62f)
                            )
                        }
                    }

                    if (currentEntry != null) {
                        item(key = "q_cur_${currentEntry.second.queueEntryId.ifBlank { "${currentEntry.first}_${currentEntry.second.videoId}" }}") {
                            QueueItemRow(
                                item = currentEntry.second,
                                isCurrent = true,
                                onJump = {
                                    viewModel.jumpToQueueIndex(currentEntry.first)
                                    showQueueSheet = false
                                },
                                onOpenActions = { queueActionTarget = currentEntry },
                                onOpenArtist = {
                                    showQueueSheet = false
                                    openArtistForSong(currentEntry.second)
                                },
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentCoral.copy(alpha = 0.14f))
                            )
                        }
                    }

                    if (upcomingManual.isNotEmpty()) {
                        items(upcomingManual, key = { upcomingItemKey(it.first, it.second) }) { entry ->
                            val (idx, item) = entry
                            val itemKey = upcomingItemKey(idx, item)
                            ReorderableItem(reorderableQueueState, key = itemKey) { isDragging ->
                                QueueItemRow(
                                    item = item,
                                    isCurrent = false,
                                    onJump = {
                                        viewModel.jumpToQueueIndex(idx)
                                        showQueueSheet = false
                                    },
                                    onOpenActions = { queueActionTarget = entry },
                                    onOpenArtist = {
                                        showQueueSheet = false
                                        openArtistForSong(item)
                                    },
                                    dragHandleModifier = with(this) { Modifier.draggableHandle() },
                                    modifier = with(this) {
                                        Modifier
                                            .longPressDraggableHandle()
                                            .background(if (isDragging) SurfaceElevated else Color.Transparent)
                                    }
                                )
                            }
                        }
                    }

                    if (upcomingRadio.isNotEmpty()) {
                        item(key = "q_hdr_radio") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Putar Otomatis",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentCoral
                                )
                                Text(
                                    text = "Lagu sejenis setelah antrean berakhir",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        items(upcomingRadio, key = { upcomingItemKey(it.first, it.second) }) { entry ->
                            val (idx, item) = entry
                            val itemKey = upcomingItemKey(idx, item)
                            ReorderableItem(reorderableQueueState, key = itemKey) { isDragging ->
                                QueueItemRow(
                                    item = item,
                                    isCurrent = false,
                                    onJump = {
                                        viewModel.jumpToQueueIndex(idx)
                                        showQueueSheet = false
                                    },
                                    onOpenActions = { queueActionTarget = entry },
                                    onOpenArtist = {
                                        showQueueSheet = false
                                        openArtistForSong(item)
                                    },
                                    dragHandleModifier = with(this) { Modifier.draggableHandle() },
                                    modifier = with(this) {
                                        Modifier
                                            .longPressDraggableHandle()
                                            .background(if (isDragging) SurfaceElevated else Color.Transparent)
                                    }
                                )
                            }
                        }
                    } else if (upcomingManual.isEmpty() && !autoplayEnabled) {
                        item(key = "q_footer_end") {
                            Text(
                                text = "Akhir antrean · Aktifkan Putar Otomatis untuk lanjut lagu sejenis",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val ambientPalette = rememberCoverAmbientPalette(
        song = song,
        enabled = effectiveDynamicBackdrop
    )
    val isAppleImmersiveMode = playerStyleConfig.layout == PlayerLayout.APPLE_MUSIC &&
        effectiveDynamicBackdrop &&
        !themeSpec.trueOledBlack &&
        song != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        if (!isAppleImmersiveMode && effectiveDynamicBackdrop && song != null) {
            if (themeSpec.enableBlur) {
                BlurredArtworkBackdrop(
                    song = song,
                    ambientPalette = ambientPalette,
                    enableBlur = true,
                    scrimAlpha = 0.52f,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to ambientPalette.primary,
                                    0.50f to ambientPalette.secondary,
                                    1.0f to ambientPalette.base
                                )
                            )
                        )
                )
            }
        }
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            if (song == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Tidak ada lagu yang diputar", color = TextSecondary)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onBack) { Text("Kembali") }
                    }
                }
                return@Scaffold
            }

            val isLiked = song.videoId in likedIds
            val durationMs = playbackState.durationMs.coerceAtLeast(1L)
            val liveFraction = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val displayFraction = if (isSeeking) seekFraction else liveFraction
            val displayPosMs = if (isSeeking) (seekFraction * durationMs).toLong() else playbackState.positionMs

            if (playerStyleConfig.layout == PlayerLayout.APPLE_MUSIC) {
                val effectiveOffsetMs = lyricsOffsets[song.videoId]
                    ?: ((lyricsState as? LyricsUiState.Loaded)?.result?.takeIf { it.videoId == song.videoId }?.offsetMs ?: 0L)
                val inlineLyric = remember(
                    effectivePlayerStyleConfig.showInlineLyrics,
                    song.videoId,
                    lyricsState,
                    lyricsEnhancement,
                    lyricsDisplayPrefs,
                    displayPosMs,
                    effectiveOffsetMs
                ) {
                    if (!effectivePlayerStyleConfig.showInlineLyrics) {
                        null
                    } else {
                        resolveInlineLyricFrame(
                            songVideoId = song.videoId,
                            lyricsState = lyricsState,
                            enhancement = lyricsEnhancement,
                            displayPrefs = lyricsDisplayPrefs,
                            positionMs = displayPosMs,
                            offsetMs = effectiveOffsetMs
                        )
                    }
                }
                AppleMusicPlayerLayout(
                    song = song,
                    playbackState = playbackState,
                    audioQuality = audioQuality,
                    isLiked = isLiked,
                    styleConfig = effectivePlayerStyleConfig,
                    displayFraction = displayFraction,
                    displayPosMs = displayPosMs,
                    durationMs = playbackState.durationMs,
                    inlineLyric = inlineLyric,
                    onSeekPreview = {
                        isSeeking = true
                        seekFraction = it
                    },
                    onSeekCommit = { committedFraction ->
                        viewModel.seekTo((committedFraction * durationMs).toLong())
                        isSeeking = false
                    },
                    onSeekCancel = { isSeeking = false },
                    onBack = onBack,
                    onOpenMenu = { showPlayerMenuSheet = true },
                    onOpenArtist = { openArtistForSong(song) },
                    onToggleLike = { viewModel.toggleLike(song) },
                    onRetry = viewModel::retryCurrentTrack,
                    onSkipPrevious = viewModel::skipPrevious,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onOpenQuality = { showQualityDialog = true },
                    onOpenLyrics = onOpenLyrics,
                    onOpenQueue = { showQueueSheet = true },
                    onOpenSongInfo = { showSongInfoDialog = true },
                    ambientPalette = ambientPalette,
                    contentPadding = innerPadding,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val swipeState = rememberPlayerSwipeDismissState(
                    enabled = playerStyleConfig.swipeToDismiss,
                    onDismiss = onBack
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .graphicsLayer { translationY = swipeState.offsetY }
                ) {
                    val isLandscapeCompact = maxWidth > maxHeight && maxHeight < 560.dp
                    val isCompactPortrait = !isLandscapeCompact && maxHeight < 640.dp
                    val isNarrowWidth = maxWidth < 360.dp

                    when {
                        isLandscapeCompact -> {
                            val landscapeArtSize = ((maxHeight - 72.dp).coerceIn(104.dp, 240.dp))
                                .coerceAtMost(maxWidth * 0.36f)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                PlayerTopBar(
                                    onBack = onBack,
                                    onOpenMenu = { showPlayerMenuSheet = true },
                                    compact = true,
                                    modifier = swipeState.gestureModifier
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxHeight(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ScaledPlayerCoverArt(
                                            song = song,
                                            isPlaying = playbackState.isPlaying,
                                            scaleAnimationEnabled = effectiveCoverScaleAnimation,
                                            cornerRadius = 14.dp,
                                            modifier = Modifier.size(landscapeArtSize)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        PlayerMetadataRow(
                                            song = song,
                                            isLiked = isLiked,
                                            onOpenArtist = { openArtistForSong(song) },
                                            onToggleLike = { viewModel.toggleLike(song) },
                                            compact = true
                                        )
                                        PlayerErrorBanner(
                                            errorMessage = playbackState.errorMessage,
                                            onRetry = viewModel::retryCurrentTrack
                                        )
                                        PlayerSeekbar(
                                            displayFraction = displayFraction,
                                            displayPosMs = displayPosMs,
                                            durationMs = playbackState.durationMs,
                                            showRemainingTime = playerStyleConfig.showRemainingTime,
                                            onSeekPreview = {
                                                isSeeking = true
                                                seekFraction = it
                                            },
                                            onSeekCommit = {
                                                viewModel.seekTo((seekFraction * durationMs).toLong())
                                                isSeeking = false
                                            }
                                        )
                                        PlayerTransportControls(
                                            isPlaying = playbackState.isPlaying,
                                            isBuffering = playbackState.isBuffering,
                                            shuffleEnabled = playbackState.shuffleEnabled,
                                            repeatMode = playbackState.repeatMode,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onSkipPrevious = viewModel::skipPrevious,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onSkipNext = viewModel::skipNext,
                                            onCycleRepeatMode = viewModel::cycleRepeatMode,
                                            compact = true
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        PlayerUtilityBar(
                                            audioQuality = audioQuality,
                                            onOpenQuality = { showQualityDialog = true },
                                            onOpenLyrics = onOpenLyrics,
                                            onOpenQueue = { showQueueSheet = true },
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }

                        isCompactPortrait -> {
                            val artSize = (maxHeight * 0.26f)
                                .coerceIn(96.dp, 260.dp)
                                .coerceAtMost((maxWidth - 48.dp).coerceAtLeast(96.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PlayerTopBar(
                                    onBack = onBack,
                                    onOpenMenu = { showPlayerMenuSheet = true },
                                    compact = true,
                                    modifier = swipeState.gestureModifier
                                )
                                Spacer(Modifier.height(8.dp))
                                ScaledPlayerCoverArt(
                                    song = song,
                                    isPlaying = playbackState.isPlaying,
                                    scaleAnimationEnabled = effectiveCoverScaleAnimation,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.size(artSize)
                                )
                                Spacer(Modifier.height(12.dp))
                                PlayerMetadataRow(
                                    song = song,
                                    isLiked = isLiked,
                                    onOpenArtist = { openArtistForSong(song) },
                                    onToggleLike = { viewModel.toggleLike(song) },
                                    compact = true
                                )
                                PlayerErrorBanner(
                                    errorMessage = playbackState.errorMessage,
                                    onRetry = viewModel::retryCurrentTrack
                                )
                                Spacer(Modifier.height(8.dp))
                                PlayerSeekbar(
                                    displayFraction = displayFraction,
                                    displayPosMs = displayPosMs,
                                    durationMs = playbackState.durationMs,
                                    showRemainingTime = playerStyleConfig.showRemainingTime,
                                    onSeekPreview = {
                                        isSeeking = true
                                        seekFraction = it
                                    },
                                    onSeekCommit = {
                                        viewModel.seekTo((seekFraction * durationMs).toLong())
                                        isSeeking = false
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                                PlayerTransportControls(
                                    isPlaying = playbackState.isPlaying,
                                    isBuffering = playbackState.isBuffering,
                                    shuffleEnabled = playbackState.shuffleEnabled,
                                    repeatMode = playbackState.repeatMode,
                                    onToggleShuffle = viewModel::toggleShuffle,
                                    onSkipPrevious = viewModel::skipPrevious,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                                    compact = true
                                )
                                Spacer(Modifier.height(12.dp))
                                PlayerUtilityBar(
                                    audioQuality = audioQuality,
                                    onOpenQuality = { showQualityDialog = true },
                                    onOpenLyrics = onOpenLyrics,
                                    onOpenQueue = { showQueueSheet = true },
                                    compact = isNarrowWidth
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeState.gestureModifier)
                                    .padding(horizontal = 24.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PlayerTopBar(
                                    onBack = onBack,
                                    onOpenMenu = { showPlayerMenuSheet = true },
                                    compact = false
                                )

                                Spacer(Modifier.weight(0.4f))

                                ScaledPlayerCoverArt(
                                    song = song,
                                    isPlaying = playbackState.isPlaying,
                                    scaleAnimationEnabled = effectiveCoverScaleAnimation,
                                    cornerRadius = 18.dp,
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .sizeIn(maxWidth = 288.dp, maxHeight = 288.dp)
                                        .aspectRatio(1f)
                                )

                                Spacer(Modifier.height(20.dp))

                                PlayerMetadataRow(
                                    song = song,
                                    isLiked = isLiked,
                                    onOpenArtist = { openArtistForSong(song) },
                                    onToggleLike = { viewModel.toggleLike(song) },
                                    compact = false
                                )

                                PlayerErrorBanner(
                                    errorMessage = playbackState.errorMessage,
                                    onRetry = viewModel::retryCurrentTrack
                                )

                                Spacer(Modifier.height(16.dp))

                                PlayerSeekbar(
                                    displayFraction = displayFraction,
                                    displayPosMs = displayPosMs,
                                    durationMs = playbackState.durationMs,
                                    showRemainingTime = playerStyleConfig.showRemainingTime,
                                    onSeekPreview = {
                                        isSeeking = true
                                        seekFraction = it
                                    },
                                    onSeekCommit = {
                                        viewModel.seekTo((seekFraction * durationMs).toLong())
                                        isSeeking = false
                                    }
                                )

                                Spacer(Modifier.height(14.dp))

                                PlayerTransportControls(
                                    isPlaying = playbackState.isPlaying,
                                    isBuffering = playbackState.isBuffering,
                                    shuffleEnabled = playbackState.shuffleEnabled,
                                    repeatMode = playbackState.repeatMode,
                                    onToggleShuffle = viewModel::toggleShuffle,
                                    onSkipPrevious = viewModel::skipPrevious,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onCycleRepeatMode = viewModel::cycleRepeatMode,
                                    compact = false
                                )

                                Spacer(Modifier.weight(1f))

                                PlayerUtilityBar(
                                    audioQuality = audioQuality,
                                    onOpenQuality = { showQualityDialog = true },
                                    onOpenLyrics = onOpenLyrics,
                                    onOpenQueue = { showQueueSheet = true },
                                    compact = isNarrowWidth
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
private fun PlayerTopBar(
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = if (compact) Modifier.size(40.dp) else Modifier
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
        }
        Text(
            text = "Sedang Diputar",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        IconButton(
            onClick = onOpenMenu,
            modifier = if (compact) Modifier.size(40.dp) else Modifier
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "Menu lagu", tint = Color.White)
        }
    }
}

@Composable
private fun PlayerMetadataRow(
    song: Song,
    isLiked: Boolean,
    onOpenArtist: () -> Unit,
    onToggleLike: () -> Unit,
    compact: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Text(
                text = song.artist,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenArtist)
                    .padding(vertical = 2.dp)
            )
        }
        IconButton(
            onClick = onToggleLike,
            modifier = if (compact) Modifier.size(40.dp) else Modifier
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorit",
                tint = if (isLiked) AccentCoral else TextSecondary,
                modifier = Modifier.size(if (compact) 24.dp else 28.dp)
            )
        }
    }
}

@Composable
internal fun PlayerErrorBanner(
    errorMessage: String?,
    onRetry: () -> Unit
) {
    if (errorMessage == null) return
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) {
            Text("Coba Lagi")
        }
    }
}

@Composable
private fun PlayerSeekbar(
    displayFraction: Float,
    displayPosMs: Long,
    durationMs: Long,
    showRemainingTime: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: () -> Unit
) {
    Slider(
        value = displayFraction,
        onValueChange = onSeekPreview,
        onValueChangeFinished = onSeekCommit,
        colors = SliderDefaults.colors(
            thumbColor = AccentCoral,
            activeTrackColor = AccentCoral,
            inactiveTrackColor = SurfaceElevated
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(formatDurationMs(displayPosMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        val rightTime = if (showRemainingTime) {
            "-${formatDurationMs((durationMs - displayPosMs).coerceAtLeast(0L))}"
        } else {
            formatDurationMs(durationMs)
        }
        Text(rightTime, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun PlayerTransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    compact: Boolean
) {
    val themeSpec = LocalThemeSpec.current
    val playBtnSize = if (compact) 56.dp else 68.dp
    val skipBtnSize = if (compact) 42.dp else 48.dp
    val skipIconSize = if (compact) 28.dp else 34.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                painter = painterResource(R.drawable.ic_shuffle),
                contentDescription = "Acak",
                tint = if (shuffleEnabled) AccentCoral else TextSecondary
            )
        }
        IconButton(onClick = onSkipPrevious, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous),
                contentDescription = "Sebelumnya",
                tint = Color.White,
                modifier = Modifier.size(skipIconSize)
            )
        }
        Box(
            modifier = Modifier
                .size(playBtnSize)
                .pressBounce(themeSpec.allowPressBounce)
                .clip(CircleShape)
                .background(AccentCoral)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering && !isPlaying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(if (compact) 24.dp else 28.dp),
                    strokeWidth = 3.dp,
                    color = Color.White
                )
            } else if (isPlaying) {
                Icon(
                    painter = painterResource(R.drawable.ic_pause),
                    contentDescription = "Jeda",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 28.dp else 34.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Putar",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                )
            }
        }
        IconButton(onClick = onSkipNext, modifier = Modifier.size(skipBtnSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next),
                contentDescription = "Berikutnya",
                tint = Color.White,
                modifier = Modifier.size(skipIconSize)
            )
        }
        IconButton(onClick = onCycleRepeatMode) {
            val iconRes = if (repeatMode == Player.REPEAT_MODE_ONE) {
                R.drawable.ic_repeat_one
            } else {
                R.drawable.ic_repeat
            }
            val active = repeatMode != Player.REPEAT_MODE_OFF
            Icon(
                painter = painterResource(iconRes),
                contentDescription = "Ulangi",
                tint = if (active) AccentCoral else TextSecondary
            )
        }
    }
}

@Composable
private fun PlayerUtilityBar(
    audioQuality: AudioQuality,
    onOpenQuality: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    compact: Boolean
) {
    val themeSpec = LocalThemeSpec.current
    val chipPadH = if (compact) 10.dp else 14.dp
    val lyricsPadH = if (compact) 12.dp else 16.dp
    val chipPadV = if (compact) 7.dp else 9.dp
    val chipShape = RoundedCornerShape(20.dp)
    val chipColor = if (themeSpec.isLiquidGlass) Color.Transparent else SurfaceElevated

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(bottom = if (compact) 4.dp else 12.dp),
        horizontalArrangement = if (compact) Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = chipShape,
            color = chipColor,
            modifier = Modifier
                .pressBounce(themeSpec.allowPressBounce)
                .liquidGlassSurface(chipShape, SurfaceElevated, enabled = themeSpec.isLiquidGlass)
                .oledOutlineBorder(chipShape, DividerSubtle, enabled = themeSpec.trueOledBlack)
                .clip(chipShape)
                .clickable(onClick = onOpenQuality)
        ) {
            Text(
                text = "Audio: ${audioQuality.label}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = chipPadH, vertical = chipPadV)
            )
        }

        Surface(
            shape = chipShape,
            color = chipColor,
            modifier = Modifier
                .pressBounce(themeSpec.allowPressBounce)
                .liquidGlassSurface(chipShape, SurfaceElevated, enabled = themeSpec.isLiquidGlass)
                .oledOutlineBorder(chipShape, DividerSubtle, enabled = themeSpec.trueOledBlack)
                .clip(chipShape)
                .clickable(onClick = onOpenLyrics)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = lyricsPadH, vertical = chipPadV),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lyrics),
                    contentDescription = null,
                    tint = AccentCoral,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Lirik", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
            }
        }

        Surface(
            shape = chipShape,
            color = chipColor,
            modifier = Modifier
                .pressBounce(themeSpec.allowPressBounce)
                .liquidGlassSurface(chipShape, SurfaceElevated, enabled = themeSpec.isLiquidGlass)
                .oledOutlineBorder(chipShape, DividerSubtle, enabled = themeSpec.trueOledBlack)
                .clip(chipShape)
                .clickable(onClick = onOpenQueue)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = chipPadH, vertical = chipPadV),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_queue_music),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Antrean", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QueueItemRow(
    item: Song,
    isCurrent: Boolean,
    onJump: () -> Unit,
    onOpenActions: () -> Unit,
    onOpenArtist: () -> Unit,
    dragHandleModifier: Modifier? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onJump)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(song = item, decodeSizePx = 200, displaySize = 44.dp, cornerRadius = 6.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = if (isCurrent) AccentCoral else Color.White,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.artist,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onOpenArtist)
            )
        }
        if (dragHandleModifier != null) {
            Box(
                modifier = dragHandleModifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = "Geser urutan",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        IconButton(onClick = onOpenActions, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "Opsi lagu", tint = TextSecondary)
        }
    }
}

@Composable
private fun PlayerMenuSheetItem(
    label: String,
    iconRes: Int? = null,
    iconVector: ImageVector? = null,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        } else if (iconVector != null) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun shareSong(context: Context, song: Song) {
    val shareText = when {
        song.isLocalFile -> "${song.title} — ${song.artist}"
        !song.sourceTrackId.isNullOrBlank() ->
            "${song.title} — ${song.artist}\nhttps://open.spotify.com/track/${song.sourceTrackId}"
        else ->
            "${song.title} — ${song.artist}\nhttps://music.youtube.com/watch?v=${song.videoId}"
    }
    val localUri = song.resolvedLocalUri()?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val baseIntent = if (localUri != null && song.isLocalFile) {
        Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, localUri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            putExtra(Intent.EXTRA_SUBJECT, song.title)
        }
    }
    val fallbackTextIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
        putExtra(Intent.EXTRA_SUBJECT, song.title)
    }
    runCatching {
        context.startActivity(Intent.createChooser(baseIntent, "Bagikan Lagu"))
    }.onFailure {
        runCatching {
            context.startActivity(Intent.createChooser(fallbackTextIntent, "Bagikan Lagu"))
        }
    }
}

@Composable
private fun AudioQualityDialog(
    current: AudioQuality,
    onDismiss: () -> Unit,
    onSelect: (AudioQuality) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kualitas Audio") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                AudioQuality.entries.forEach { q ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(q) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = q == current, onClick = { onSelect(q) })
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(q.label, fontWeight = FontWeight.SemiBold)
                            Text(q.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun SaveQueueToPlaylistDialog(
    queueSongs: List<Song>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, songsToSave: List<Song>) -> Unit
) {
    val uniqueQueue = remember(queueSongs) {
        queueSongs.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
    }
    val manualSongs = remember(uniqueQueue) { uniqueQueue.filter { !it.isAutoRadio } }
    val autoRadioCount = remember(uniqueQueue) { uniqueQueue.count { it.isAutoRadio } }

    var name by remember { mutableStateOf("") }
    var includeAutoRadio by remember { mutableStateOf(true) }
    val songsToSave = if (includeAutoRadio || manualSongs.isEmpty()) uniqueQueue else manualSongs

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Simpan Antrean ke Playlist Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${songsToSave.size} lagu dari daftar putar saat ini akan disimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (autoRadioCount > 0 && manualSongs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { includeAutoRadio = !includeAutoRadio }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeAutoRadio,
                            onCheckedChange = { includeAutoRadio = it },
                            colors = CheckboxDefaults.colors(checkedColor = AccentCoral)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Sertakan lagu Putar Otomatis ($autoRadioCount)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && songsToSave.isNotEmpty(),
                onClick = { onConfirm(name.trim(), songsToSave) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
