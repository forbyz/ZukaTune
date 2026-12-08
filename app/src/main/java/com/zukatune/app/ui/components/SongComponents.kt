package com.zukatune.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.R
import com.zukatune.app.data.db.PlaylistWithSongs
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.Song
import com.zukatune.app.playback.PlaybackUiState
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

fun formatDurationSec(seconds: Int): String {
    if (seconds <= 0) return ""
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%d:%02d".format(m, s)
}

fun dispatchArtistNavigation(
    song: Song,
    onNavigate: (name: String, browseId: String?) -> Unit,
    onPickMultiple: (List<ArtistRef>) -> Unit
) {
    val refs = song.resolvedArtists()
    when {
        refs.size > 1 -> onPickMultiple(refs)
        refs.size == 1 -> onNavigate(refs[0].name, refs[0].browseId ?: song.artistBrowseId)
        song.artist.isNotBlank() && !song.artist.equals("Unknown Artist", ignoreCase = true) ->
            onNavigate(song.artist, song.artistBrowseId)
    }
}

@Composable
fun CoverArt(
    song: Song,
    decodeSizePx: Int,
    displaySize: Dp? = null,
    cornerRadius: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val url = remember(song.videoId, song.thumbnailUrl, decodeSizePx) {
        song.thumbnailForSize(decodeSizePx)
    }
    val request = remember(url, decodeSizePx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(Size(decodeSizePx, decodeSizePx))
            .build()
    }

    val sizedModifier = if (displaySize != null) modifier.size(displaySize) else modifier
    Box(
        modifier = sizedModifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music_note),
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.4f),
            modifier = Modifier.size((displaySize ?: 120.dp) * 0.42f)
        )
        AsyncImage(
            model = request,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
fun ArtistAvatar(
    name: String,
    thumbnailUrl: String,
    sizeDp: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = name,
            tint = AccentCoral.copy(alpha = 0.8f),
            modifier = Modifier.size(sizeDp * 0.52f)
        )
        if (thumbnailUrl.isNotBlank()) {
            val req = remember(thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .size(Size(240, 240))
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPickerSheet(
    artists: List<ArtistRef>,
    onDismiss: () -> Unit,
    onSelectArtist: (ArtistRef) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Pilih Artis",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(10.dp))
            artists.forEach { ref ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onDismiss()
                            onSelectArtist(ref)
                        }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtistAvatar(name = ref.name, thumbnailUrl = "", sizeDp = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ref.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!ref.browseId.isNullOrBlank()) {
                            Text(
                                text = "Profil artis YouTube Music",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongDownloadAction(
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onDownload: (() -> Unit)?,
    onDownloadedClick: (() -> Unit)? = null
) {
    when {
        isDownloading -> {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = AccentCoral
                )
            }
        }
        isDownloaded -> {
            if (onDownloadedClick != null) {
                IconButton(onClick = onDownloadedClick, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download_done),
                        contentDescription = "Hapus unduhan",
                        tint = AccentCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download_done),
                        contentDescription = "Tersimpan offline",
                        tint = AccentCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        onDownload != null -> {
            IconButton(onClick = onDownload, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = "Unduh lagu",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenArtist: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownload: (() -> Unit)? = null,
    onRemoveDownload: (() -> Unit)? = null,
    onPlayAfterThis: (() -> Unit)? = null,
    isInQueue: Boolean = false,
    onRemoveFromQueue: (() -> Unit)? = null,
    onMoveToNextInQueue: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    trailingDragModifier: Modifier? = null,
    modifier: Modifier = Modifier
) {
    var actionSheetOpen by remember { mutableStateOf(false) }

    if (actionSheetOpen) {
        SongActionSheet(
            song = song,
            isLiked = isLiked,
            isInQueue = isInQueue,
            canMoveToNext = onMoveToNextInQueue != null,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDismiss = { actionSheetOpen = false },
            onPlayAfterThis = onPlayAfterThis,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onMoveToNextInQueue = onMoveToNextInQueue,
            onRemoveFromQueue = if (isInQueue) onRemoveFromQueue else null,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onToggleLike = onToggleLike,
            onAddToPlaylist = onAddToPlaylist,
            onOpenArtist = if (onOpenArtist != null && !song.artist.equals("Unknown Artist", ignoreCase = true)) {
                onOpenArtist
            } else {
                null
            },
            onDownload = onDownload,
            onRemoveDownload = onRemoveDownload
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(song = song, decodeSizePx = 200, displaySize = 50.dp, cornerRadius = 8.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                color = if (isPlaying) AccentCoral else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dur = formatDurationSec(song.durationSeconds)
                val artistModifier = if (onOpenArtist != null && !song.artist.equals("Unknown Artist", ignoreCase = true)) {
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onOpenArtist() }
                } else {
                    Modifier
                }
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = artistModifier.weight(1f, fill = false)
                )
                if (dur.isNotEmpty()) {
                    Text(
                        text = " • $dur",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                val categoryBadge = when (song.contentCategory) {
                    ContentCategory.MUSIC_VIDEO -> "MV"
                    ContentCategory.LIVE_PERFORMANCE -> "LIVE"
                    ContentCategory.OFFICIAL_TRACK, ContentCategory.GAME_ANIME_CLIP -> null
                }
                if (categoryBadge != null) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AccentCoral.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = categoryBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AccentCoral,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        SongDownloadAction(
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDownload = onDownload
        )

        if (trailingDragModifier != null) {
            Box(
                modifier = trailingDragModifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = "Geser urutan",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        IconButton(onClick = { actionSheetOpen = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Opsi lagu",
                tint = TextSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionSheet(
    song: Song,
    isLiked: Boolean,
    isInQueue: Boolean = false,
    canMoveToNext: Boolean = false,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDismiss: () -> Unit,
    onPlayAfterThis: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onMoveToNextInQueue: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onToggleLike: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onRemoveDownload: (() -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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

            if (onPlayAfterThis != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_queue_play_next,
                    label = "Putar Setelah Ini",
                    subtitle = "Sisipkan tepat setelah lagu yang sedang diputar",
                    onClick = {
                        onPlayAfterThis()
                        onDismiss()
                    }
                )
            }
            if (onPlayNext != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_queue_music,
                    label = "Putar Berikutnya",
                    onClick = {
                        onPlayNext()
                        onDismiss()
                    }
                )
            }
            if (onAddToQueue != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_playlist_add,
                    label = "Tambah ke Antrean",
                    onClick = {
                        onAddToQueue()
                        onDismiss()
                    }
                )
            }
            if (canMoveToNext && onMoveToNextInQueue != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_queue_play_next,
                    label = "Pindahkan ke Berikutnya",
                    onClick = {
                        onMoveToNextInQueue()
                        onDismiss()
                    }
                )
            }
            if (isInQueue && onRemoveFromQueue != null) {
                SongActionSheetItem(
                    iconVector = Icons.Default.Delete,
                    label = "Hapus dari Antrean",
                    tint = AccentCoral,
                    onClick = {
                        onRemoveFromQueue()
                        onDismiss()
                    }
                )
            }
            if (onRemoveFromPlaylist != null) {
                SongActionSheetItem(
                    iconVector = Icons.Default.Delete,
                    label = "Hapus dari Playlist Ini",
                    tint = AccentCoral,
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    }
                )
            }

            if (onToggleLike != null) {
                SongActionSheetItem(
                    iconVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = if (isLiked) "Hapus dari Favorit" else "Tambah ke Favorit",
                    tint = if (isLiked) AccentCoral else Color.White,
                    onClick = {
                        onToggleLike()
                        onDismiss()
                    }
                )
            }
            if (onAddToPlaylist != null) {
                SongActionSheetItem(
                    iconVector = Icons.Default.Add,
                    label = "Tambah ke Playlist",
                    onClick = {
                        onAddToPlaylist()
                        onDismiss()
                    }
                )
            }
            if (onOpenArtist != null && !song.artist.equals("Unknown Artist", ignoreCase = true)) {
                SongActionSheetItem(
                    iconVector = Icons.Default.Person,
                    label = "Buka Artis",
                    onClick = {
                        onOpenArtist()
                        onDismiss()
                    }
                )
            }
            if (isDownloaded && onRemoveDownload != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_download_done,
                    label = "Hapus Unduhan Offline",
                    tint = AccentCoral,
                    onClick = {
                        onRemoveDownload()
                        onDismiss()
                    }
                )
            } else if (!isDownloading && onDownload != null) {
                SongActionSheetItem(
                    iconRes = R.drawable.ic_download,
                    label = "Unduh Lagu",
                    onClick = {
                        onDownload()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun SongActionSheetItem(
    label: String,
    subtitle: String? = null,
    iconRes: Int? = null,
    iconVector: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            iconRes != null -> Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            iconVector != null -> Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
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
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenPlayer),
        color = SurfaceElevated,
        tonalElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(song = song, decodeSizePx = 200, displaySize = 44.dp, cornerRadius = 6.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (playbackState.isBuffering) "Memuat audio..." else song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (playbackState.isBuffering) AccentCoral else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlayPause) {
                    if (playbackState.isBuffering && !playbackState.isPlaying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = AccentCoral
                        )
                    } else if (playbackState.isPlaying) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pause),
                            contentDescription = "Jeda",
                            tint = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Putar",
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = "Berikutnya",
                        tint = Color.White
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = AccentCoral,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playlist Baru") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama playlist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name.trim())
                        onDismiss()
                    }
                }
            ) {
                Text("Buat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<PlaylistWithSongs>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNewPlaylist: (String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { newName ->
                onCreateNewPlaylist(newName)
                onDismiss()
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah ke Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                if (playlists.isEmpty()) {
                    Text(
                        text = "Belum ada playlist lokal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    playlists.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectPlaylist(item.playlist.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_library_music),
                                contentDescription = null,
                                tint = AccentCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${item.playlist.name} (${item.songs.size})",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showCreate = true }) {
                Text("+ Buat Baru")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

private val ALBUM_SUBTITLE_TYPE_TOKENS = setOf("album", "albums", "ep", "single", "singel", "singles")

private fun formatAlbumCardSubtitle(album: ArtistAlbum, showArtistName: Boolean): String {
    val cleanedParts = album.yearOrType.split("•", "·")
        .map { it.trim() }
        .filter { part ->
            part.isNotEmpty() &&
                part.lowercase() !in ALBUM_SUBTITLE_TYPE_TOKENS &&
                !(album.artistName.isNotBlank() && part.equals(album.artistName, ignoreCase = true))
        }
    return buildList {
        if (showArtistName && album.artistName.isNotBlank()) {
            add(album.artistName)
        }
        addAll(cleanedParts)
    }.joinToString(" • ")
}

@Composable
fun AlbumCard(
    album: ArtistAlbum,
    onClick: () -> Unit,
    showArtistName: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val subtitle = remember(album.artistName, album.yearOrType, showArtistName) {
        formatAlbumCardSubtitle(album, showArtistName)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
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
            if (album.thumbnailUrl.isNotBlank()) {
                val req = remember(album.thumbnailUrl) {
                    ImageRequest.Builder(context)
                        .data(album.thumbnailUrl)
                        .size(Size(300, 300))
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
            Surface(
                color = Color.Black.copy(alpha = 0.74f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = album.releaseType.badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentCoral,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumTracksBottomSheet(
    album: ArtistAlbum,
    songs: List<Song>,
    isLoading: Boolean,
    activeVideoId: String?,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    downloadingIds: Set<String>,
    onDismiss: () -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onPlaySong: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadAll: (List<Song>) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (Song) -> Unit,
    onOpenArtist: ((Song) -> Unit)? = null,
    isAlbumFavorite: Boolean = false,
    onToggleAlbumFavorite: (() -> Unit)? = null,
    isReordered: Boolean = false,
    onPlayAfterThis: ((Song) -> Unit)? = null,
    onPlayCollectionAfterThis: ((List<Song>) -> Unit)? = null,
    onAddCollectionToQueue: ((List<Song>) -> Unit)? = null,
    removableQueueIds: Set<String> = emptySet(),
    onRemoveFromQueue: ((Song) -> Unit)? = null,
    onReorderSongs: ((fromIndex: Int, toIndex: Int) -> Unit)? = null,
    onResetOrder: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val headerMeta = remember(album.artistName, album.yearOrType) {
        formatAlbumCardSubtitle(album, showArtistName = true)
    }
    val trackCountLabel = if (!isLoading && songs.isNotEmpty()) "${songs.size} lagu" else ""
    val headerSubtitle = remember(album.releaseType, headerMeta, trackCountLabel) {
        listOf(album.releaseType.badge, headerMeta, trackCountLabel)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        val fromIdx = songs.indexOfFirst { "alb_${it.queueEntryId.ifBlank { it.videoId }}" == fromKey }
        val toIdx = songs.indexOfFirst { "alb_${it.queueEntryId.ifBlank { it.videoId }}" == toKey }
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            onReorderSongs?.invoke(fromIdx, toIdx)
        }
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !reorderableState.isAnyItemDragging }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        tint = AccentCoral,
                        modifier = Modifier.size(28.dp)
                    )
                    if (album.thumbnailUrl.isNotBlank()) {
                        val req = remember(album.thumbnailUrl) {
                            ImageRequest.Builder(context)
                                .data(album.thumbnailUrl)
                                .size(Size(240, 240))
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = album.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (headerSubtitle.isNotBlank()) {
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onToggleAlbumFavorite != null) {
                    IconButton(onClick = onToggleAlbumFavorite) {
                        Icon(
                            imageVector = if (isAlbumFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isAlbumFavorite) "Hapus Album dari Favorit" else "Tambah Album ke Favorit",
                            tint = if (isAlbumFavorite) AccentCoral else TextSecondary
                        )
                    }
                }
            }

            if (songs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onPlayAll(songs)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Putar")
                    }
                    OutlinedButton(
                        onClick = {
                            onShuffleAll(songs)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Acak", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { onDownloadAll(songs) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Unduh", color = Color.White)
                    }
                }

                if (onPlayCollectionAfterThis != null || onAddCollectionToQueue != null || (isReordered && onResetOrder != null)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onPlayCollectionAfterThis != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onPlayCollectionAfterThis(songs)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_queue_play_next),
                                        contentDescription = null,
                                        tint = AccentCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Putar Setelah Ini", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                        if (onAddCollectionToQueue != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onAddCollectionToQueue(songs)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_playlist_add),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tambah ke Antrean", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                        if (isReordered && onResetOrder != null) {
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
                }

                if (onReorderSongs != null && songs.size > 1) {
                    Text(
                        text = "Tahan & geser untuk urutan sesi pemutaran ini",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AccentCoral)
                    }
                }
                songs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Daftar lagu tidak tersedia.", color = TextSecondary)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                    ) {
                        itemsIndexed(
                            songs,
                            key = { _, s -> "alb_${s.queueEntryId.ifBlank { s.videoId }}" }
                        ) { idx, song ->
                            val itemKey = "alb_${song.queueEntryId.ifBlank { song.videoId }}"
                            if (onReorderSongs != null) {
                                ReorderableItem(reorderableState, key = itemKey) { isDragging ->
                                    SongRow(
                                        song = song,
                                        isPlaying = song.videoId == activeVideoId,
                                        isLiked = song.videoId in likedIds,
                                        onClick = {
                                            onPlaySong(songs, idx)
                                            onDismiss()
                                        },
                                        onPlayNext = { onPlayNext(song) },
                                        onAddToQueue = { onAddToQueue(song) },
                                        onPlayAfterThis = onPlayAfterThis?.let { fn -> { fn(song) } },
                                        isInQueue = song.videoId in removableQueueIds,
                                        onRemoveFromQueue = onRemoveFromQueue?.let { fn -> { fn(song) } },
                                        onToggleLike = { onToggleLike(song) },
                                        onAddToPlaylist = { onAddToPlaylist(song) },
                                        onOpenArtist = onOpenArtist?.let { cb -> { cb(song) } },
                                        isDownloaded = song.videoId in cachedIds,
                                        isDownloading = song.videoId in downloadingIds,
                                        onDownload = { onDownloadSong(song) },
                                        onRemoveDownload = { onRemoveDownload(song) },
                                        trailingDragModifier = with(this) { Modifier.draggableHandle() },
                                        modifier = with(this) {
                                            Modifier
                                                .longPressDraggableHandle()
                                                .background(
                                                    if (isDragging) SurfaceElevated else Color.Transparent
                                                )
                                        }
                                    )
                                }
                            } else {
                                SongRow(
                                    song = song,
                                    isPlaying = song.videoId == activeVideoId,
                                    isLiked = song.videoId in likedIds,
                                    onClick = {
                                        onPlaySong(songs, idx)
                                        onDismiss()
                                    },
                                    onPlayNext = { onPlayNext(song) },
                                    onAddToQueue = { onAddToQueue(song) },
                                    onPlayAfterThis = onPlayAfterThis?.let { fn -> { fn(song) } },
                                    isInQueue = song.videoId in removableQueueIds,
                                    onRemoveFromQueue = onRemoveFromQueue?.let { fn -> { fn(song) } },
                                    onToggleLike = { onToggleLike(song) },
                                    onAddToPlaylist = { onAddToPlaylist(song) },
                                    onOpenArtist = onOpenArtist?.let { cb -> { cb(song) } },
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
        }
    }
}

@Composable
fun QueueRemovalUndoBanner(
    removedTitle: String,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dihapus dari antrean: $removedTitle",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onUndo,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("URUNGKAN", color = AccentCoral, fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Tutup", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}
