package com.zukatune.app.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import kotlinx.serialization.encodeToString
import java.util.UUID

object MediaItemMapper {
    const val STREAM_SCHEME = "zukatune"
    const val STREAM_HOST = "stream"
    private const val EXTRA_DURATION_SEC = "duration_sec"
    private const val EXTRA_THUMBNAIL_URL = "thumbnail_url"
    private const val EXTRA_ARTIST_BROWSE_ID = "artist_browse_id"
    private const val EXTRA_ARTISTS_JSON = "artists_json"
    private const val EXTRA_IS_AUTO_RADIO = "is_auto_radio"
    private const val EXTRA_IS_PRIORITY_NEXT = "is_priority_next"
    private const val EXTRA_QUEUE_ENTRY_ID = "queue_entry_id"
    private const val EXTRA_LOCAL_URI = "local_uri"
    private const val EXTRA_SOURCE_TRACK_ID = "source_track_id"
    private const val EXTRA_MUSIC_VIDEO_TYPE = "music_video_type"
    private const val EXTRA_CONTENT_CATEGORY = "content_category"
    private const val EXTRA_COUNTERPART_VIDEO_ID = "counterpart_video_id"

    fun resolveArtworkUrl(song: Song): String = song.thumbnailForSize(512)

    fun toMediaItem(song: Song): MediaItem {
        val entryId = song.queueEntryId.ifBlank { UUID.randomUUID().toString() }
        val extras = Bundle().apply {
            putInt(EXTRA_DURATION_SEC, song.durationSeconds)
            putString(EXTRA_THUMBNAIL_URL, song.thumbnailUrl)
            song.artistBrowseId?.let { putString(EXTRA_ARTIST_BROWSE_ID, it) }
            if (song.artists.isNotEmpty()) {
                putString(EXTRA_ARTISTS_JSON, NetworkClient.json.encodeToString(song.artists))
            }
            putBoolean(EXTRA_IS_AUTO_RADIO, song.isAutoRadio)
            putBoolean(EXTRA_IS_PRIORITY_NEXT, song.isPriorityNext)
            putString(EXTRA_QUEUE_ENTRY_ID, entryId)
            song.resolvedLocalUri()?.let { putString(EXTRA_LOCAL_URI, it) }
            song.sourceTrackId?.let { putString(EXTRA_SOURCE_TRACK_ID, it) }
            putString(EXTRA_MUSIC_VIDEO_TYPE, song.musicVideoType.name)
            putString(EXTRA_CONTENT_CATEGORY, song.contentCategory.name)
            song.counterpartVideoId?.let { putString(EXTRA_COUNTERPART_VIDEO_ID, it) }
        }
        val artworkUri = resolveArtworkUrl(song).takeIf { it.isNotBlank() }?.let(Uri::parse)
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setDisplayTitle(song.title)
            .setArtist(song.artist)
            .setSubtitle(song.artist)
            .setAlbumTitle(song.album.ifBlank { null })
            .setArtworkUri(artworkUri)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()

        val streamOrLocalUri = song.resolvedLocalUri() ?: "$STREAM_SCHEME://$STREAM_HOST/${song.videoId}"
        return MediaItem.Builder()
            .setMediaId(song.videoId)
            .setUri(streamOrLocalUri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun toSong(item: MediaItem): Song {
        val meta = item.mediaMetadata
        val extras = meta.extras
        val videoId = item.mediaId.ifBlank {
            item.localConfiguration?.uri?.lastPathSegment.orEmpty()
        }
        val thumb = extras?.getString(EXTRA_THUMBNAIL_URL)
            ?: meta.artworkUri?.toString().orEmpty()
        val artistsJson = extras?.getString(EXTRA_ARTISTS_JSON)
        val parsedArtists = if (!artistsJson.isNullOrBlank()) {
            runCatching { NetworkClient.json.decodeFromString<List<ArtistRef>>(artistsJson) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val mvType = extras?.getString(EXTRA_MUSIC_VIDEO_TYPE)?.let { raw ->
            runCatching { MusicVideoType.valueOf(raw) }.getOrNull()
        } ?: MusicVideoType.UNKNOWN
        val contentCategory = extras?.getString(EXTRA_CONTENT_CATEGORY)?.let { raw ->
            runCatching { ContentCategory.valueOf(raw) }.getOrNull()
        } ?: ContentCategory.OFFICIAL_TRACK
        val itemUri = item.localConfiguration?.uri
        val restoredLocalUri = extras?.getString(EXTRA_LOCAL_URI)
            ?: itemUri?.takeIf { it.scheme == "content" || it.scheme == "file" }?.toString()
        val restoredSourceTrackId = extras?.getString(EXTRA_SOURCE_TRACK_ID)
        return Song(
            videoId = videoId,
            title = meta.title?.toString().orEmpty().ifBlank { "Untitled" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = meta.albumTitle?.toString().orEmpty(),
            durationSeconds = extras?.getInt(EXTRA_DURATION_SEC, 0) ?: 0,
            thumbnailUrl = thumb,
            artistBrowseId = extras?.getString(EXTRA_ARTIST_BROWSE_ID),
            artists = parsedArtists,
            isAutoRadio = extras?.getBoolean(EXTRA_IS_AUTO_RADIO, false) ?: false,
            musicVideoType = mvType,
            contentCategory = contentCategory,
            counterpartVideoId = extras?.getString(EXTRA_COUNTERPART_VIDEO_ID),
            isPriorityNext = extras?.getBoolean(EXTRA_IS_PRIORITY_NEXT, false) ?: false,
            queueEntryId = extras?.getString(EXTRA_QUEUE_ENTRY_ID).orEmpty(),
            localUri = restoredLocalUri,
            sourceTrackId = restoredSourceTrackId
        )
    }
}
