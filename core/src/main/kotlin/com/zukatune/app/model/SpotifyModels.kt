package com.zukatune.app.model

data class SpotifyToken(
    val accessToken: String,
    val expiresAtMs: Long
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        accessToken.isBlank() || nowMs >= (expiresAtMs - EXPIRY_SAFETY_MARGIN_MS)

    companion object {
        private const val EXPIRY_SAFETY_MARGIN_MS = 60_000L
    }
}

data class SpotifyAccountInfo(
    val id: String = "",
    val displayName: String,
    val email: String = "",
    val avatarUrl: String = ""
)

data class SpotifyTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artists: List<String> = emptyList(),
    val album: String = "",
    val albumId: String = "",
    val durationMs: Int = 0,
    val thumbnailUrl: String = "",
    val uri: String = ""
)

data class SpotifyAlbum(
    val id: String,
    val title: String,
    val artistName: String = "",
    val year: String = "",
    val thumbnailUrl: String = "",
    val trackCount: Int = 0,
    val uri: String = ""
)

data class SpotifyPlaylist(
    val id: String,
    val title: String,
    val ownerName: String = "",
    val trackCount: Int = 0,
    val thumbnailUrl: String = "",
    val uri: String = ""
)

data class SpotifyArtistItem(
    val id: String,
    val name: String,
    val thumbnailUrl: String = "",
    val genres: List<String> = emptyList()
)

enum class SpotifyTimeRange(val apiValue: String, val label: String) {
    SHORT_TERM("short_term", "Bulan Ini"),
    MEDIUM_TERM("medium_term", "6 Bulan Terakhir"),
    LONG_TERM("long_term", "Sepanjang Waktu")
}

enum class RecapPeriod(
    val label: String,
    val spotifyRange: SpotifyTimeRange
) {
    THIS_MONTH("Bulan Ini", SpotifyTimeRange.SHORT_TERM),
    LAST_3_MONTHS("3 Bulan", SpotifyTimeRange.MEDIUM_TERM),
    THIS_YEAR("Tahun Ini", SpotifyTimeRange.LONG_TERM),
    ALL_TIME("Semua Waktu", SpotifyTimeRange.LONG_TERM)
}

data class RecapRankItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String = "",
    val totalMs: Long = 0L,
    val playCount: Int = 0
)

data class RecapSnapshot(
    val period: RecapPeriod,
    val totalMs: Long = 0L,
    val totalPlays: Int = 0,
    val uniqueTracks: Int = 0,
    val peakHour: Int? = null,
    val topArtists: List<RecapRankItem> = emptyList(),
    val topSongs: List<RecapRankItem> = emptyList(),
    val topAlbums: List<RecapRankItem> = emptyList(),
    val spotifyTopArtists: List<SpotifyArtistItem> = emptyList(),
    val spotifyTopTracks: List<SpotifyTrack> = emptyList(),
    val topSongVideoId: String? = null,
    val sourceLabel: String = "ZukaTune"
)
