package com.zukatune.app.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.DeviceAudioFolder
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object DeviceAudioScanner {

    private val ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart")
    private val SKIPPED_SYSTEM_FOLDERS = setOf("ringtones", "notifications", "alarms")

    fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredAudioPermission()) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun scanFolders(context: Context): List<DeviceAudioFolder> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) return@withContext emptyList()

        val resolver = context.contentResolver
        val useScopedPathColumns = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (useScopedPathColumns) {
                add(MediaStore.Audio.Media.BUCKET_ID)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("5000")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val grouped = LinkedHashMap<String, FolderAccumulator>()

        runCatching {
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                val bucketIdCol = if (useScopedPathColumns) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_ID)
                } else -1
                val bucketNameCol = if (useScopedPathColumns) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val relPathCol = if (useScopedPathColumns) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val dataCol = if (!useScopedPathColumns) {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol)
                    val displayName = cursor.getString(displayCol).orEmpty()
                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val cleanTitle = rawTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { "Track $mediaId" }
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val cleanArtist = rawArtist
                        .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Unknown Artist"
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val cleanAlbum = rawAlbum
                        .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        .orEmpty()
                    val albumId = cursor.getLong(albumIdCol)

                    val (folderId, folderName, relPath) = resolveFolderMeta(
                        useScopedPathColumns = useScopedPathColumns,
                        bucketId = if (bucketIdCol >= 0) cursor.getString(bucketIdCol) else null,
                        bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null,
                        relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) else null,
                        legacyFilePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    )

                    val pathSegments = relPath.split('/', '\\')
                        .map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() }
                    if (folderName.lowercase() in SKIPPED_SYSTEM_FOLDERS ||
                        pathSegments.any { it in SKIPPED_SYSTEM_FOLDERS }
                    ) {
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    ).toString()
                    val artworkUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString()
                    } else {
                        ""
                    }

                    val song = Song(
                        videoId = "${Song.LOCAL_VIDEO_ID_PREFIX}$mediaId",
                        title = cleanTitle,
                        artist = cleanArtist,
                        album = cleanAlbum,
                        durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(0),
                        thumbnailUrl = artworkUri,
                        musicVideoType = MusicVideoType.UNKNOWN,
                        contentCategory = ContentCategory.OFFICIAL_TRACK,
                        localUri = contentUri
                    )

                    val acc = grouped.getOrPut(folderId) {
                        FolderAccumulator(
                            id = folderId,
                            name = folderName,
                            relativePath = relPath.ifBlank { folderName }
                        )
                    }
                    acc.songs.add(song)
                }
            }
        }.onFailure { err ->
            if (err !is SecurityException) {
                Log.w("DeviceAudioScanner", "Gagal memindai audio perangkat", err)
            }
        }

        grouped.values
            .map { acc ->
                DeviceAudioFolder(
                    id = acc.id,
                    name = acc.name,
                    relativePath = acc.relativePath,
                    songs = acc.songs.toList()
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun resolveFolderMeta(
        useScopedPathColumns: Boolean,
        bucketId: String?,
        bucketName: String?,
        relativePath: String?,
        legacyFilePath: String?
    ): Triple<String, String, String> {
        if (useScopedPathColumns) {
            val cleanRel = relativePath.orEmpty().trim().trimEnd('/', '\\')
            val derivedName = bucketName?.takeIf { it.isNotBlank() }
                ?: cleanRel.substringAfterLast('/').takeIf { it.isNotBlank() }
                ?: "Penyimpanan Internal"
            val id = bucketId?.takeIf { it.isNotBlank() }
                ?: cleanRel.ifBlank { "root" }
            return Triple(id, derivedName, cleanRel.ifBlank { derivedName })
        }
        val parentDir = legacyFilePath?.let { File(it).parentFile }
        val cleanRel = parentDir?.absolutePath.orEmpty()
        val name = parentDir?.name?.takeIf { it.isNotBlank() } ?: "Penyimpanan Internal"
        val id = cleanRel.ifBlank { "root" }
        return Triple(id, name, cleanRel.ifBlank { name })
    }

    private class FolderAccumulator(
        val id: String,
        val name: String,
        val relativePath: String,
        val songs: MutableList<Song> = mutableListOf()
    )
}
