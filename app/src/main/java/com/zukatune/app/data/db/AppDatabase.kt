package com.zukatune.app.data.db

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistRef
import com.zukatune.app.model.ReleaseType
import com.zukatune.app.model.RemotePlaylist
import com.zukatune.app.model.Song
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSeconds: Int = 0,
    val thumbnailUrl: String = "",
    val isLiked: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val artistBrowseId: String? = null
) {
    fun toSong(): Song = Song(
        videoId = videoId,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = durationSeconds,
        thumbnailUrl = thumbnailUrl,
        artistBrowseId = artistBrowseId,
        artists = if (!artistBrowseId.isNullOrBlank() && artist.isNotBlank() && !artist.equals("Unknown Artist", ignoreCase = true)) {
            listOf(ArtistRef(name = artist.substringBefore(",").substringBefore("&").trim().ifBlank { artist }, browseId = artistBrowseId))
        } else {
            emptyList()
        }
    )

    companion object {
        fun fromSong(
            song: Song,
            isLiked: Boolean = false,
            lastPlayedAt: Long = 0L,
            playCount: Int = 0
        ): SongEntity = SongEntity(
            videoId = song.videoId,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationSeconds = song.durationSeconds,
            thumbnailUrl = song.thumbnailUrl,
            isLiked = isLiked,
            lastPlayedAt = lastPlayedAt,
            playCount = playCount,
            artistBrowseId = song.artistBrowseId ?: song.artists.firstNotNullOfOrNull { it.browseId }
        )
    }
}

data class LocalArtistRow(
    val artist: String,
    val artistBrowseId: String?,
    val thumbnailUrl: String,
    val totalPlays: Int,
    val songCount: Int,
    val likedCount: Int,
    val lastPlayedAt: Long
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val videoId: String,
    val syncedLrc: String?,
    val plainText: String,
    val source: String,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0")
    val offsetMs: Long = 0L
)

/** Terjemahan & romaji hasil fetch (JSON) agar tersedia offline. */
@Entity(tableName = "lyrics_extra_cache")
data class LyricsExtraEntity(
    @PrimaryKey val videoId: String,
    val json: String,
    val updatedAt: Long
)

@Dao
interface LyricsExtraDao {
    @Query("SELECT * FROM lyrics_extra_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun get(videoId: String): LyricsExtraEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsExtraEntity)

    @Query("DELETE FROM lyrics_extra_cache WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    @Query("DELETE FROM lyrics_extra_cache")
    suspend fun clearAll()
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["videoId"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("videoId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val videoId: String,
    val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val position: Int = 0
)

@Entity(tableName = "favorite_albums")
data class FavoriteAlbumEntity(
    @PrimaryKey val browseId: String,
    val title: String,
    val artistName: String = "",
    val yearOrType: String = "",
    val releaseType: String = ReleaseType.ALBUM.name,
    val thumbnailUrl: String = "",
    val playlistId: String? = null,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toArtistAlbum(): ArtistAlbum = ArtistAlbum(
        browseId = browseId,
        title = title,
        yearOrType = yearOrType,
        thumbnailUrl = thumbnailUrl,
        artistName = artistName,
        releaseType = runCatching { ReleaseType.valueOf(releaseType) }.getOrDefault(ReleaseType.ALBUM),
        playlistId = playlistId
    )

    companion object {
        fun fromArtistAlbum(album: ArtistAlbum): FavoriteAlbumEntity = FavoriteAlbumEntity(
            browseId = album.browseId,
            title = album.title,
            artistName = album.artistName,
            yearOrType = album.yearOrType,
            releaseType = album.releaseType.name,
            thumbnailUrl = album.thumbnailUrl,
            playlistId = album.playlistId
        )
    }
}

@Entity(tableName = "favorite_remote_playlists")
data class FavoriteRemotePlaylistEntity(
    @PrimaryKey val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String = "",
    val source: String = "YT_MUSIC",
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toRemotePlaylist(): RemotePlaylist = RemotePlaylist(
        browseId = browseId,
        title = title,
        subtitle = subtitle,
        thumbnailUrl = thumbnailUrl
    )

    companion object {
        fun fromRemotePlaylist(
            playlist: RemotePlaylist,
            source: String = "YT_MUSIC"
        ): FavoriteRemotePlaylistEntity = FavoriteRemotePlaylistEntity(
            browseId = playlist.browseId,
            title = playlist.title,
            subtitle = playlist.subtitle,
            thumbnailUrl = playlist.thumbnailUrl,
            source = source
        )
    }
}

@Entity(
    tableName = "play_events",
    indices = [Index("timestampMs"), Index("videoId")]
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val thumbnailUrl: String = "",
    val spotifyTrackId: String? = null,
    val timestampMs: Long,
    val playTimeMs: Long
)

@Entity(tableName = "spotify_track_map")
data class SpotifyTrackMapEntity(
    @PrimaryKey val spotifyTrackId: String,
    val videoId: String,
    val matchScore: Float,
    val updatedAtMs: Long
)

data class RecapTotalsRow(
    val milliseconds: Long,
    val plays: Int,
    val tracks: Int
)

data class RecapRankedRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val artwork: String,
    val milliseconds: Long,
    val plays: Int
)

data class RecapMonthlyArtistRow(
    val month: Int,
    val title: String,
    val artwork: String,
    val milliseconds: Long,
    val plays: Int
)

data class RecapDayHourRow(
    val day: String,
    val hour: Int,
    val milliseconds: Long
)

data class PlaylistWithSongs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "videoId",
        associateBy = Junction(
            value = PlaylistSongCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "videoId"
        )
    )
    val songs: List<SongEntity>
)

@Dao
interface SongDao {
    @Query("SELECT * FROM songs")
    suspend fun getAllSongs(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeHistory(limit: Int = 40): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    suspend fun getRecentHistory(limit: Int = 30): List<SongEntity>

    @Query(
        """
        SELECT artist,
               MAX(artistBrowseId) AS artistBrowseId,
               MAX(thumbnailUrl) AS thumbnailUrl,
               SUM(playCount) AS totalPlays,
               COUNT(*) AS songCount,
               SUM(CASE WHEN isLiked = 1 THEN 1 ELSE 0 END) AS likedCount,
               MAX(lastPlayedAt) AS lastPlayedAt
        FROM songs
        WHERE lastPlayedAt > 0 AND artist != '' AND artist != 'Unknown Artist'
        GROUP BY artist
        ORDER BY totalPlays DESC, lastPlayedAt DESC
        LIMIT :limit
        """
    )
    fun observeFrequentArtists(limit: Int = 30): Flow<List<LocalArtistRow>>

    @Query(
        """
        SELECT artist,
               MAX(artistBrowseId) AS artistBrowseId,
               MAX(thumbnailUrl) AS thumbnailUrl,
               SUM(playCount) AS totalPlays,
               COUNT(*) AS songCount,
               SUM(CASE WHEN isLiked = 1 THEN 1 ELSE 0 END) AS likedCount,
               MAX(lastPlayedAt) AS lastPlayedAt
        FROM songs
        WHERE isLiked = 1 AND artist != '' AND artist != 'Unknown Artist'
        GROUP BY artist
        ORDER BY likedCount DESC, totalPlays DESC, artist ASC
        LIMIT :limit
        """
    )
    fun observeLikedArtists(limit: Int = 30): Flow<List<LocalArtistRow>>

    @Query("SELECT * FROM songs WHERE isLiked = 1 ORDER BY lastPlayedAt DESC, title ASC")
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT isLiked FROM songs WHERE videoId = :videoId")
    fun observeIsLiked(videoId: String): Flow<Boolean?>

    @Query("SELECT * FROM songs WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(song: SongEntity)

    @Query("UPDATE songs SET isLiked = :liked WHERE videoId = :videoId")
    suspend fun setLiked(videoId: String, liked: Boolean)

    @Transaction
    suspend fun recordPlay(song: Song, timestampMs: Long = System.currentTimeMillis()) {
        val existing = getById(song.videoId)
        val resolvedBrowseId = song.artistBrowseId
            ?: song.artists.firstNotNullOfOrNull { it.browseId }
            ?: existing?.artistBrowseId
        val merged = if (existing != null) {
            existing.copy(
                title = song.title.ifBlank { existing.title },
                artist = song.artist.ifBlank { existing.artist },
                album = song.album.ifBlank { existing.album },
                durationSeconds = if (song.durationSeconds > 0) song.durationSeconds else existing.durationSeconds,
                thumbnailUrl = song.thumbnailUrl.ifBlank { existing.thumbnailUrl },
                lastPlayedAt = timestampMs,
                playCount = existing.playCount + 1,
                artistBrowseId = resolvedBrowseId
            )
        } else {
            SongEntity.fromSong(song, isLiked = false, lastPlayedAt = timestampMs, playCount = 1)
        }
        upsert(merged)
    }

    @Transaction
    suspend fun toggleLike(song: Song): Boolean {
        val existing = getById(song.videoId)
        val newLiked = !(existing?.isLiked ?: false)
        if (existing != null) {
            val resolvedBrowseId = existing.artistBrowseId
                ?: song.artistBrowseId
                ?: song.artists.firstNotNullOfOrNull { it.browseId }
            if (resolvedBrowseId != existing.artistBrowseId) {
                upsert(existing.copy(isLiked = newLiked, artistBrowseId = resolvedBrowseId))
            } else {
                setLiked(song.videoId, newLiked)
            }
        } else {
            upsert(SongEntity.fromSong(song, isLiked = newLiked))
        }
        return newLiked
    }
}

@Dao
interface LyricsDao {
    @Query("DELETE FROM lyrics_cache")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM lyrics_cache")
    suspend fun count(): Int

    @Query("SELECT * FROM lyrics_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun get(videoId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    @Query("UPDATE lyrics_cache SET offsetMs = :offsetMs WHERE videoId = :videoId")
    suspend fun updateOffset(videoId: String, offsetMs: Long)

    @Query("SELECT offsetMs FROM lyrics_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun getOffset(videoId: String): Long?
}

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongs>>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId ASC, position ASC, addedAt ASC")
    fun observeAllCrossRefs(): Flow<List<PlaylistSongCrossRef>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET isFavorite = :isFavorite WHERE id = :playlistId")
    suspend fun setFavorite(playlistId: Long, isFavorite: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun updateSongPosition(playlistId: Long, videoId: String, position: Int)

    @Transaction
    suspend fun updateSongPositions(playlistId: Long, orderedVideoIds: List<String>) {
        orderedVideoIds.forEachIndexed { idx, vid ->
            updateSongPosition(playlistId, vid, idx)
        }
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeSongFromPlaylist(playlistId: Long, videoId: String)
}

@Dao
interface FavoriteCollectionDao {
    @Query("SELECT * FROM favorite_albums ORDER BY addedAt DESC")
    fun observeFavoriteAlbums(): Flow<List<FavoriteAlbumEntity>>

    @Query("SELECT * FROM favorite_albums WHERE browseId = :browseId LIMIT 1")
    suspend fun getAlbumById(browseId: String): FavoriteAlbumEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbum(album: FavoriteAlbumEntity)

    @Query("DELETE FROM favorite_albums WHERE browseId = :browseId")
    suspend fun deleteAlbum(browseId: String)

    @Transaction
    suspend fun toggleFavoriteAlbum(album: ArtistAlbum): Boolean {
        val existing = getAlbumById(album.browseId)
        return if (existing != null) {
            deleteAlbum(album.browseId)
            false
        } else {
            upsertAlbum(FavoriteAlbumEntity.fromArtistAlbum(album))
            true
        }
    }

    @Query("SELECT * FROM favorite_remote_playlists ORDER BY addedAt DESC")
    fun observeFavoriteRemotePlaylists(): Flow<List<FavoriteRemotePlaylistEntity>>

    @Query("SELECT * FROM favorite_remote_playlists WHERE browseId = :browseId LIMIT 1")
    suspend fun getRemotePlaylistById(browseId: String): FavoriteRemotePlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemotePlaylist(playlist: FavoriteRemotePlaylistEntity)

    @Query("DELETE FROM favorite_remote_playlists WHERE browseId = :browseId")
    suspend fun deleteRemotePlaylist(browseId: String)

    @Transaction
    suspend fun toggleFavoriteRemotePlaylist(playlist: RemotePlaylist, source: String): Boolean {
        val existing = getRemotePlaylistById(playlist.browseId)
        return if (existing != null) {
            deleteRemotePlaylist(playlist.browseId)
            false
        } else {
            upsertRemotePlaylist(FavoriteRemotePlaylistEntity.fromRemotePlaylist(playlist, source))
            true
        }
    }
}

@Dao
interface RecapDao {
    @Insert
    suspend fun insertEvent(event: PlayEventEntity)

    @Query("SELECT MIN(timestampMs) FROM play_events WHERE playTimeMs > 0")
    suspend fun firstTimestamp(): Long?

    @Query(
        """
        SELECT COALESCE(SUM(playTimeMs), 0) AS milliseconds,
               COUNT(*) AS plays,
               COUNT(DISTINCT videoId) AS tracks
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs AND playTimeMs > 0
        """
    )
    suspend fun totals(startMs: Long, endMs: Long): RecapTotalsRow

    @Query(
        """
        SELECT videoId AS id,
               MAX(title) AS title,
               MAX(artist) AS subtitle,
               MAX(thumbnailUrl) AS artwork,
               SUM(playTimeMs) AS milliseconds,
               COUNT(*) AS plays
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs AND playTimeMs > 0
        GROUP BY videoId
        ORDER BY milliseconds DESC, plays DESC, videoId ASC
        LIMIT 5
        """
    )
    suspend fun topSongs(startMs: Long, endMs: Long): List<RecapRankedRow>

    @Query(
        """
        SELECT artist AS id,
               artist AS title,
               '' AS subtitle,
               MAX(thumbnailUrl) AS artwork,
               SUM(playTimeMs) AS milliseconds,
               COUNT(*) AS plays
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs
          AND playTimeMs > 0 AND artist != '' AND artist != 'Unknown Artist'
        GROUP BY artist
        ORDER BY milliseconds DESC, plays DESC, artist ASC
        LIMIT 5
        """
    )
    suspend fun topArtists(startMs: Long, endMs: Long): List<RecapRankedRow>

    @Query(
        """
        SELECT CAST(strftime('%m', timestampMs / 1000, 'unixepoch', 'localtime') AS INTEGER) AS month,
               artist AS title,
               MAX(thumbnailUrl) AS artwork,
               SUM(playTimeMs) AS milliseconds,
               COUNT(*) AS plays
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs
          AND playTimeMs > 0 AND artist != '' AND artist != 'Unknown Artist'
        GROUP BY month, artist
        ORDER BY month ASC, milliseconds DESC, plays DESC, artist ASC
        """
    )
    suspend fun monthlyArtists(startMs: Long, endMs: Long): List<RecapMonthlyArtistRow>

    @Query(
        """
        SELECT album AS id,
               album AS title,
               MAX(artist) AS subtitle,
               MAX(thumbnailUrl) AS artwork,
               SUM(playTimeMs) AS milliseconds,
               COUNT(*) AS plays
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs
          AND playTimeMs > 0 AND album != ''
        GROUP BY album
        ORDER BY milliseconds DESC, plays DESC, album ASC
        LIMIT 5
        """
    )
    suspend fun topAlbums(startMs: Long, endMs: Long): List<RecapRankedRow>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', timestampMs / 1000, 'unixepoch', 'localtime') AS day,
               CAST(strftime('%H', timestampMs / 1000, 'unixepoch', 'localtime') AS INTEGER) AS hour,
               SUM(playTimeMs) AS milliseconds
        FROM play_events
        WHERE timestampMs >= :startMs AND timestampMs < :endMs AND playTimeMs > 0
        GROUP BY day, hour
        ORDER BY day ASC, hour ASC
        """
    )
    suspend fun dayHours(startMs: Long, endMs: Long): List<RecapDayHourRow>
}

@Dao
interface SpotifyTrackMapDao {
    @Query("SELECT * FROM spotify_track_map WHERE spotifyTrackId = :spotifyTrackId LIMIT 1")
    suspend fun get(spotifyTrackId: String): SpotifyTrackMapEntity?

    @Query("SELECT * FROM spotify_track_map WHERE videoId = :videoId LIMIT 1")
    suspend fun getByVideoId(videoId: String): SpotifyTrackMapEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SpotifyTrackMapEntity)

    @Query("DELETE FROM spotify_track_map WHERE spotifyTrackId = :spotifyTrackId")
    suspend fun delete(spotifyTrackId: String)

    @Query("DELETE FROM spotify_track_map WHERE videoId = :videoId")
    suspend fun deleteByVideoId(videoId: String)

    @Query("DELETE FROM spotify_track_map")
    suspend fun clearAll()
}

@Database(
    entities = [
        SongEntity::class,
        LyricsCacheEntity::class,
        LyricsExtraEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        FavoriteAlbumEntity::class,
        FavoriteRemotePlaylistEntity::class,
        PlayEventEntity::class,
        SpotifyTrackMapEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun lyricsExtraDao(): LyricsExtraDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun favoriteCollectionDao(): FavoriteCollectionDao
    abstract fun recapDao(): RecapDao
    abstract fun spotifyTrackMapDao(): SpotifyTrackMapDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN artistBrowseId TEXT")
                db.execSQL("ALTER TABLE lyrics_cache ADD COLUMN offsetMs INTEGER NOT NULL DEFAULT 0")
                // Clear old cached lyrics once so v2.0 accuracy & BPM gates apply cleanly without losing user songs/playlists
                db.execSQL("DELETE FROM lyrics_cache")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS lyrics_extra_cache (" +
                        "videoId TEXT NOT NULL, json TEXT NOT NULL, updatedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(videoId))"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Evict stale auto-fetched lyrics & translations while keeping user's manual searches and library data
                db.execSQL("DELETE FROM lyrics_cache WHERE source NOT LIKE 'Manual%'")
                db.execSQL("DELETE FROM lyrics_extra_cache")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlist_songs ADD COLUMN position INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE playlists ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS favorite_albums (" +
                        "browseId TEXT NOT NULL, title TEXT NOT NULL, artistName TEXT NOT NULL, " +
                        "yearOrType TEXT NOT NULL, releaseType TEXT NOT NULL, thumbnailUrl TEXT NOT NULL, " +
                        "playlistId TEXT, addedAt INTEGER NOT NULL, PRIMARY KEY(browseId))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS favorite_remote_playlists (" +
                        "browseId TEXT NOT NULL, title TEXT NOT NULL, subtitle TEXT NOT NULL, " +
                        "thumbnailUrl TEXT NOT NULL, source TEXT NOT NULL, addedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(browseId))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS play_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, videoId TEXT NOT NULL, " +
                        "title TEXT NOT NULL, artist TEXT NOT NULL, album TEXT NOT NULL, " +
                        "thumbnailUrl TEXT NOT NULL, spotifyTrackId TEXT, " +
                        "timestampMs INTEGER NOT NULL, playTimeMs INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_play_events_timestampMs ON play_events (timestampMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_play_events_videoId ON play_events (videoId)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS spotify_track_map (" +
                        "spotifyTrackId TEXT NOT NULL, videoId TEXT NOT NULL, matchScore REAL NOT NULL, " +
                        "updatedAtMs INTEGER NOT NULL, PRIMARY KEY(spotifyTrackId))"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "zukatune.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
