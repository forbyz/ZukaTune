package com.zukatune.app.playback

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.zukatune.app.AppContainer
import com.zukatune.app.QueueRemoval
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.QueueMode
import com.zukatune.app.model.Song
import java.util.UUID
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val playbackOrder: List<Int> = emptyList(),
    val currentIndex: Int = -1,
    val queueMode: QueueMode = QueueMode.NON_PLAYLIST_RADIO,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val errorMessage: String? = null
)

/**
 * Lightweight StateFlow bridge between Compose UI and Media3 MediaController.
 */
class PlayerController(
    private val context: Context,
    private val container: AppContainer
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private val pendingActions = ArrayDeque<(MediaController) -> Unit>()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _lastRemovedQueueItem = MutableStateFlow<QueueRemoval?>(null)
    val lastRemovedQueueItem: StateFlow<QueueRemoval?> = _lastRemovedQueueItem.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromPlayer()
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            val rawMessage = error.cause?.localizedMessage ?: error.localizedMessage ?: "Gagal memutar audio"
            val currentTitle = _state.value.currentSong?.title?.takeIf { it.isNotBlank() }
            val displayMessage = if (
                currentTitle != null &&
                (rawMessage.startsWith("Gagal memuat stream audio untuk ") ||
                    rawMessage.startsWith("Audio tidak tersedia untuk "))
            ) {
                "Gagal memuat stream audio untuk \"$currentTitle\""
            } else {
                rawMessage
            }
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = displayMessage
                )
            }
        }
    }

    fun connect() {
        val existing = mediaController
        if (existing != null && existing.isConnected) return
        if (controllerFuture != null && !controllerFuture!!.isDone) return

        val appCtx = context.applicationContext
        val sessionToken = SessionToken(
            appCtx,
            ComponentName(appCtx, PlaybackService::class.java)
        )
        val future = MediaController.Builder(appCtx, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                while (pendingActions.isNotEmpty()) {
                    val action = pendingActions.removeFirst()
                    action(controller)
                }
                syncFromPlayer()
                if (controller.isPlaying) startPositionTicker()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect MediaController", e)
                controllerFuture = null
                mediaController = null
            }
        }, ContextCompat.getMainExecutor(appCtx))
    }

    private fun withController(action: (MediaController) -> Unit) {
        val c = mediaController?.takeIf { it.isConnected }
        if (c != null) {
            action(c)
        } else {
            mediaController = null
            controllerFuture = null
            pendingActions.addLast(action)
            connect()
        }
    }

    fun playSong(
        song: Song,
        queue: List<Song> = listOf(song),
        startIndex: Int = 0,
        mode: QueueMode = QueueMode.NON_PLAYLIST_RADIO,
        shuffle: Boolean = false,
        albumPlaylistId: String? = null,
        sourcePlaylistId: String? = null,
        sourceArtistName: String? = null,
        sourceArtistBrowseId: String? = null,
        hasPendingExternalTracks: Boolean = false,
        forceRadio: Boolean = false
    ) {
        val safeQueue: List<Song>
        val safeIndex: Int
        if (mode == QueueMode.NON_PLAYLIST_RADIO) {
            safeQueue = listOf(
                song.copy(
                    isAutoRadio = false,
                    isPriorityNext = false,
                    queueEntryId = UUID.randomUUID().toString()
                )
            )
            safeIndex = 0
        } else {
            val base = if (queue.isEmpty()) listOf(song) else queue
            safeQueue = base.map {
                it.copy(
                    isAutoRadio = false,
                    isPriorityNext = false,
                    queueEntryId = UUID.randomUUID().toString()
                )
            }
            safeIndex = startIndex.coerceIn(0, safeQueue.lastIndex)
        }

        val seedSong = safeQueue[safeIndex]
        val resolvedArtistName = sourceArtistName?.takeIf { it.isNotBlank() }
            ?: seedSong.resolvedArtists().firstOrNull()?.name
            ?: seedSong.artist.takeUnless { it.equals("Unknown Artist", ignoreCase = true) }
        val resolvedArtistBrowse = sourceArtistBrowseId?.takeIf { it.isNotBlank() }
            ?: seedSong.artistBrowseId
            ?: seedSong.artists.firstNotNullOfOrNull { it.browseId }

        _lastRemovedQueueItem.value = null
        container.startQueueSession(
            mode = mode,
            seedSong = seedSong,
            albumPlaylistId = albumPlaylistId,
            sourcePlaylistId = sourcePlaylistId,
            sourceArtistName = resolvedArtistName,
            sourceArtistBrowseId = resolvedArtistBrowse,
            hasPendingExternalTracks = hasPendingExternalTracks,
            forceRadio = forceRadio
        )

        _state.update {
            it.copy(
                currentSong = seedSong,
                queue = safeQueue,
                playbackOrder = safeQueue.indices.toList(),
                currentIndex = safeIndex,
                queueMode = mode,
                isBuffering = true,
                positionMs = 0L,
                durationMs = seedSong.durationSeconds * 1000L,
                errorMessage = null
            )
        }

        withController { controller ->
            controller.shuffleModeEnabled = shuffle
            val items = safeQueue.map(MediaItemMapper::toMediaItem)
            controller.setMediaItems(items, safeIndex, 0L)
            controller.prepare()
            controller.play()
        }
    }

    fun playAlbum(
        album: ArtistAlbum,
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false
    ) {
        if (songs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        playSong(
            song = songs[safeIdx],
            queue = songs,
            startIndex = safeIdx,
            mode = QueueMode.ALBUM,
            shuffle = shuffle,
            albumPlaylistId = album.playlistId,
            sourceArtistName = album.artistName
        )
    }

    fun playAfterThis(song: Song) {
        val manualSong = song.copy(
            isAutoRadio = false,
            isPriorityNext = true,
            queueEntryId = UUID.randomUUID().toString()
        )
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playSong(manualSong, mode = QueueMode.NON_PLAYLIST_RADIO)
            } else {
                val bridge = container.playbackQueueBridge
                if (bridge != null) {
                    bridge.insertAfterCurrent(listOf(manualSong))
                } else {
                    val insertIdx = RadioQueueEngine.findAfterCurrentInsertIndex(
                        readControllerQueue(controller),
                        controller.currentMediaItemIndex
                    )
                    controller.addMediaItem(insertIdx, MediaItemMapper.toMediaItem(manualSong))
                }
                syncFromPlayer()
            }
        }
    }

    fun addToQueue(song: Song) {
        val manualSong = song.copy(
            isAutoRadio = false,
            isPriorityNext = false,
            queueEntryId = UUID.randomUUID().toString()
        )
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playSong(manualSong, mode = QueueMode.NON_PLAYLIST_RADIO)
            } else {
                val bridge = container.playbackQueueBridge
                if (bridge != null) {
                    bridge.appendManual(listOf(manualSong))
                } else {
                    val currentQueue = readControllerQueue(controller)
                    val insertIdx = RadioQueueEngine.findManualInsertIndex(
                        queue = currentQueue,
                        currentIndex = controller.currentMediaItemIndex
                    ).coerceIn(0, controller.mediaItemCount)
                    controller.addMediaItem(insertIdx, MediaItemMapper.toMediaItem(manualSong))
                }
                syncFromPlayer()
            }
        }
    }

    fun playNext(song: Song) {
        val manualSong = song.copy(
            isAutoRadio = false,
            isPriorityNext = true,
            queueEntryId = UUID.randomUUID().toString()
        )
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playSong(manualSong, mode = QueueMode.NON_PLAYLIST_RADIO)
            } else {
                val bridge = container.playbackQueueBridge
                if (bridge != null) {
                    bridge.insertPriorityNext(listOf(manualSong))
                } else {
                    val insertIdx = RadioQueueEngine.findPriorityNextInsertIndex(
                        readControllerQueue(controller),
                        controller.currentMediaItemIndex
                    )
                    controller.addMediaItem(insertIdx, MediaItemMapper.toMediaItem(manualSong))
                }
                syncFromPlayer()
            }
        }
    }

    fun playCollectionAfterThis(
        songs: List<Song>,
        modeIfEmpty: QueueMode = QueueMode.PLAYLIST,
        albumPlaylistId: String? = null,
        sourceArtistName: String? = null
    ) {
        if (songs.isEmpty()) return
        val prepared = songs.map {
            it.copy(
                isAutoRadio = false,
                isPriorityNext = true,
                queueEntryId = UUID.randomUUID().toString()
            )
        }
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playSong(
                    song = prepared.first(),
                    queue = prepared,
                    startIndex = 0,
                    mode = modeIfEmpty,
                    albumPlaylistId = albumPlaylistId,
                    sourceArtistName = sourceArtistName
                )
            } else {
                val bridge = container.playbackQueueBridge
                if (bridge != null) {
                    bridge.insertAfterCurrent(prepared)
                } else {
                    val insertIdx = RadioQueueEngine.findAfterCurrentInsertIndex(
                        readControllerQueue(controller),
                        controller.currentMediaItemIndex
                    )
                    controller.addMediaItems(insertIdx, prepared.map(MediaItemMapper::toMediaItem))
                }
                syncFromPlayer()
            }
        }
    }

    fun addCollectionToQueue(
        songs: List<Song>,
        modeIfEmpty: QueueMode = QueueMode.PLAYLIST,
        albumPlaylistId: String? = null,
        sourceArtistName: String? = null
    ) {
        if (songs.isEmpty()) return
        val prepared = songs.map {
            it.copy(
                isAutoRadio = false,
                isPriorityNext = false,
                queueEntryId = UUID.randomUUID().toString()
            )
        }
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playSong(
                    song = prepared.first(),
                    queue = prepared,
                    startIndex = 0,
                    mode = modeIfEmpty,
                    albumPlaylistId = albumPlaylistId,
                    sourceArtistName = sourceArtistName
                )
            } else {
                val bridge = container.playbackQueueBridge
                if (bridge != null) {
                    bridge.appendManual(prepared)
                } else {
                    val insertIdx = RadioQueueEngine.findManualInsertIndex(
                        readControllerQueue(controller),
                        controller.currentMediaItemIndex
                    ).coerceIn(0, controller.mediaItemCount)
                    controller.addMediaItems(insertIdx, prepared.map(MediaItemMapper::toMediaItem))
                }
                syncFromPlayer()
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        withController { controller ->
            val currentIdx = controller.currentMediaItemIndex
            if (fromIndex !in 0 until controller.mediaItemCount ||
                toIndex !in 0 until controller.mediaItemCount ||
                fromIndex == toIndex ||
                fromIndex == currentIdx ||
                toIndex == currentIdx
            ) {
                return@withController
            }
            val bridge = container.playbackQueueBridge
            if (bridge != null) {
                bridge.moveItem(fromIndex, toIndex)
            } else {
                controller.moveMediaItem(fromIndex, toIndex)
            }
            syncFromPlayer()
        }
    }

    fun moveQueueItemToNext(fromIndex: Int) {
        withController { controller ->
            val currentIdx = controller.currentMediaItemIndex
            if (fromIndex !in 0 until controller.mediaItemCount || fromIndex == currentIdx) {
                return@withController
            }
            val bridge = container.playbackQueueBridge
            if (bridge != null) {
                bridge.moveItemToNext(fromIndex)
            } else {
                val dest = if (fromIndex < currentIdx) currentIdx else (currentIdx + 1).coerceAtMost(controller.mediaItemCount - 1)
                if (fromIndex != dest) controller.moveMediaItem(fromIndex, dest)
            }
            syncFromPlayer()
        }
    }

    fun jumpToQueueIndex(index: Int) {
        withController { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
                syncFromPlayer()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        withController { controller ->
            val currentIdx = controller.currentMediaItemIndex
            if (index in 0 until controller.mediaItemCount && index != currentIdx) {
                val bridge = container.playbackQueueBridge
                val removed = if (bridge != null) {
                    bridge.removeItemAt(index)
                } else {
                    val song = MediaItemMapper.toSong(controller.getMediaItemAt(index))
                    controller.removeMediaItem(index)
                    QueueRemoval(song = song, index = index)
                }
                if (removed != null) {
                    _lastRemovedQueueItem.value = removed
                }
                syncFromPlayer()
            }
        }
    }

    fun removeFromQueueByVideoId(videoId: String) {
        if (videoId.isBlank()) return
        withController { controller ->
            val currentIdx = controller.currentMediaItemIndex
            val queue = readControllerQueue(controller)
            // Prefer removing an upcoming match first; fall back to any non-current match
            val targetIdx = ((currentIdx + 1).coerceAtLeast(0) until queue.size)
                .firstOrNull { queue[it].videoId == videoId }
                ?: queue.indices.firstOrNull { it != currentIdx && queue[it].videoId == videoId }
                ?: return@withController
            removeFromQueue(targetIdx)
        }
    }

    fun undoRemoveFromQueue() {
        val removal = _lastRemovedQueueItem.value ?: return
        _lastRemovedQueueItem.value = null
        withController { controller ->
            val bridge = container.playbackQueueBridge
            if (bridge != null) {
                bridge.restoreRemovedItem(removal)
            } else {
                val targetIdx = removal.index.coerceIn(0, controller.mediaItemCount)
                controller.addMediaItem(targetIdx, MediaItemMapper.toMediaItem(removal.song))
            }
            syncFromPlayer()
        }
    }

    fun dismissUndoRemoval() {
        _lastRemovedQueueItem.value = null
    }

    fun togglePlayPause() {
        withController { controller ->
            if (controller.isPlaying) {
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_IDLE || controller.playbackState == Player.STATE_ENDED) {
                    controller.prepare()
                }
                controller.play()
            }
        }
    }

    fun setPlaying(play: Boolean) {
        withController { controller ->
            if (play) {
                if (controller.mediaItemCount == 0) return@withController
                if (controller.playbackState == Player.STATE_IDLE || controller.playbackState == Player.STATE_ENDED) {
                    controller.prepare()
                }
                controller.play()
            } else {
                controller.pause()
            }
        }
    }

    fun skipNext() {
        withController { controller ->
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            }
        }
    }

    fun skipPrevious() {
        withController { controller ->
            if (controller.currentPosition > 3_500L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
                controller.play()
            } else {
                controller.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _state.update { it.copy(positionMs = clamped) }
        withController { controller ->
            controller.seekTo(clamped)
        }
    }

    fun toggleShuffle() {
        withController { controller ->
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        withController { controller ->
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun retryCurrent() {
        _state.update { it.copy(errorMessage = null, isBuffering = true) }
        withController { controller ->
            if (controller.mediaItemCount > 0) {
                val idx = controller.currentMediaItemIndex.takeIf { it >= 0 } ?: 0
                val pos = controller.currentPosition.coerceAtLeast(0L)
                controller.seekTo(idx, pos)
                controller.prepare()
                controller.play()
            }
        }
    }

    private fun readPlaybackOrder(controller: MediaController): List<Int> {
        val timeline = controller.currentTimeline
        if (timeline.isEmpty) return emptyList()
        if (!controller.shuffleModeEnabled) {
            return (0 until timeline.windowCount).toList()
        }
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

    private fun readControllerQueue(controller: MediaController): List<Song> {
        val count = controller.mediaItemCount
        return buildList(count) {
            for (i in 0 until count) {
                add(MediaItemMapper.toSong(controller.getMediaItemAt(i)))
            }
        }
    }

    private fun syncFromPlayer() {
        val controller = mediaController ?: return
        val queue = readControllerQueue(controller)
        val playbackOrder = readPlaybackOrder(controller)
        val idx = controller.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val current = queue.getOrNull(idx)
        val rawDuration = controller.duration
        val effectiveDuration = when {
            rawDuration > 0L -> rawDuration
            current != null && current.durationSeconds > 0 -> current.durationSeconds * 1000L
            else -> 0L
        }

        _state.update { prev ->
            prev.copy(
                currentSong = current,
                queue = queue,
                playbackOrder = playbackOrder,
                currentIndex = idx,
                queueMode = container.queueSession.value.mode,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = effectiveDuration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                errorMessage = if (
                    controller.playbackState == Player.STATE_READY ||
                    controller.playbackState == Player.STATE_BUFFERING ||
                    controller.isPlaying
                ) {
                    null
                } else {
                    prev.errorMessage
                }
            )
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration
                    _state.update { prev ->
                        prev.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else prev.durationMs
                        )
                    }
                } else {
                    break
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        stopPositionTicker()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    companion object {
        private const val TAG = "PlayerController"
    }
}
