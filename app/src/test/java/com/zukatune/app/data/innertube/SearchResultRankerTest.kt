package com.zukatune.app.data.innertube

import com.zukatune.app.model.ArtistAlbum
import com.zukatune.app.model.ArtistSummary
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.ReleaseType
import com.zukatune.app.model.Song
import com.zukatune.app.model.UnifiedSearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchResultRankerTest {

    @Test
    fun `prioritizes official ATV matching songs over covers, karaoke, and duplicate MVs`() {
        val raw = UnifiedSearchResult(
            artists = listOf(
                ArtistSummary(name = "for Revenge", browseId = "UC_FR", subtitle = "10,8 jt audiens bulanan"),
                ArtistSummary(name = ".Feast", browseId = "UC_FEAST", subtitle = "7,27 jt audiens bulanan")
            ),
            songs = listOf(
                Song(
                    videoId = "mv_nina",
                    title = "Nina",
                    artist = ".Feast",
                    musicVideoType = MusicVideoType.OMV
                ),
                Song(
                    videoId = "karaoke_nina",
                    title = "Nina - .Feast (Karaoke Version)",
                    artist = "Mifta Acoustic Project",
                    musicVideoType = MusicVideoType.UGC
                ),
                Song(
                    videoId = "cover_nina",
                    title = "Nina (Acoustic Cover)",
                    artist = "Nico Cranxx",
                    musicVideoType = MusicVideoType.ATV
                ),
                Song(
                    videoId = "atv_nina",
                    title = "Nina",
                    artist = ".Feast",
                    album = "Nina",
                    durationSeconds = 278,
                    musicVideoType = MusicVideoType.ATV
                )
            )
        )

        val ranked = SearchResultRanker.rank(raw, "nina feast")

        // Exact matching artist (.Feast) promoted to #1 ahead of related artist (for Revenge)
        assertEquals(listOf(".Feast", "for Revenge"), ranked.artists.map { it.name })

        // Duplicate (Nina, .Feast) collapsed keeping ATV official version at #1, karaoke pushed to bottom
        assertEquals(3, ranked.songs.size)
        assertEquals("atv_nina", ranked.songs[0].videoId)
        assertEquals("karaoke_nina", ranked.songs.last().videoId)
    }

    @Test
    fun `ranks matched artist albums and newer singles ahead of unrelated title noise`() {
        val raw = UnifiedSearchResult(
            artists = listOf(
                ArtistSummary(name = "Bernadya", browseId = "UC_BERN", subtitle = "5,4 jt audiens bulanan")
            ),
            albums = listOf(
                ArtistAlbum(
                    browseId = "MPREb_noise",
                    title = "POP SUNDA POPULER",
                    artistName = "Other Artist",
                    yearOrType = "2026",
                    releaseType = ReleaseType.ALBUM
                ),
                ArtistAlbum(
                    browseId = "MPREb_2024",
                    title = "Sialnya, Hidup Harus Tetap Berjalan",
                    artistName = "Bernadya",
                    yearOrType = "2024",
                    releaseType = ReleaseType.ALBUM
                ),
                ArtistAlbum(
                    browseId = "MPREb_2026",
                    title = "Semoga Hanya di Mimpi",
                    artistName = "Bernadya",
                    yearOrType = "2026",
                    releaseType = ReleaseType.ALBUM
                ),
                ArtistAlbum(
                    browseId = "MPREb_2026_dup",
                    title = "Semoga Hanya di Mimpi",
                    artistName = "Bernadya",
                    yearOrType = "2026",
                    thumbnailUrl = "https://lh3.googleusercontent.com/cover",
                    releaseType = ReleaseType.ALBUM
                )
            ),
            singlesAndEps = listOf(
                ArtistAlbum(
                    browseId = "MPREb_old",
                    title = "Apa Mungkin",
                    artistName = "Bernadya",
                    yearOrType = "2022",
                    releaseType = ReleaseType.SINGLE
                ),
                ArtistAlbum(
                    browseId = "MPREb_new",
                    title = "Lebih Beruntung Sedikit",
                    artistName = "Bernadya & Pamungkas",
                    yearOrType = "2026",
                    releaseType = ReleaseType.SINGLE
                )
            )
        )

        val ranked = SearchResultRanker.rank(raw, "bernadya")

        // Duplicate 2026 album collapsed keeping version with thumbnail; Bernadya albums above unrelated album
        assertEquals(3, ranked.albums.size)
        assertEquals("MPREb_2026_dup", ranked.albums[0].browseId)
        assertEquals("MPREb_2024", ranked.albums[1].browseId)
        assertEquals("MPREb_noise", ranked.albums[2].browseId)

        // Newer 2026 single promoted cleanly above older 2022 single
        assertEquals(listOf("MPREb_new", "MPREb_old"), ranked.singlesAndEps.map { it.browseId })
    }
}
