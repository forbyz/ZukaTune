package com.zukatune.app.playback

import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.NextResult
import com.zukatune.app.model.Song
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class OfficialAudioResolverTest {

    @Test
    fun `returns ATV song directly without hitting network`() = runTest {
        var nextCalls = 0
        val resolver = OfficialAudioResolver(
            fetchNext = { nextCalls++; NextResult(emptyList(), null) },
            searchSongs = { emptyList() }
        )
        val atv = Song("atv1", "Scarlet Sky", "Afterglow", musicVideoType = MusicVideoType.ATV)
        val resolved = resolver.resolveOfficialAudio(atv)
        assertEquals("atv1", resolved.videoId)
        assertEquals(0, nextCalls)
    }

    @Test
    fun `substitutes direct counterpartVideoId immediately when present`() = runTest {
        val resolver = OfficialAudioResolver(
            fetchNext = { NextResult(emptyList(), null) },
            searchSongs = { emptyList() }
        )
        val mv = Song(
            videoId = "mv1",
            title = "Scarlet Sky (MV)",
            artist = "Afterglow",
            musicVideoType = MusicVideoType.OMV,
            contentCategory = ContentCategory.MUSIC_VIDEO,
            counterpartVideoId = "atv_cp_1"
        )
        val resolved = resolver.resolveOfficialAudio(mv)
        assertEquals("atv_cp_1", resolved.videoId)
        assertEquals(MusicVideoType.ATV, resolved.musicVideoType)
        assertEquals(ContentCategory.OFFICIAL_TRACK, resolved.contentCategory)
    }

    @Test
    fun `uses next endpoint counterpart and LRU cache before falling back to search`() = runTest {
        var nextCalls = 0
        val resolver = OfficialAudioResolver(
            fetchNext = { vid ->
                nextCalls++
                NextResult(
                    songs = listOf(
                        Song(
                            videoId = vid,
                            title = "Idol MV",
                            artist = "YOASOBI",
                            musicVideoType = MusicVideoType.OMV,
                            contentCategory = ContentCategory.MUSIC_VIDEO,
                            counterpartVideoId = "atv_idol"
                        )
                    ),
                    lyricsBrowseId = null
                )
            },
            searchSongs = { emptyList() }
        )

        val mv = Song(
            videoId = "omv_idol",
            title = "Idol (Official Music Video)",
            artist = "YOASOBI",
            musicVideoType = MusicVideoType.OMV,
            contentCategory = ContentCategory.MUSIC_VIDEO
        )
        val first = resolver.resolveOfficialAudio(mv)
        val second = resolver.resolveOfficialAudio(mv)
        assertEquals("atv_idol", first.videoId)
        assertEquals("atv_idol", second.videoId)
        assertEquals(1, nextCalls)
    }

    @Test
    fun `falls back to filtered ATV search when counterpart is missing`() = runTest {
        var searchedQuery = ""
        val resolver = OfficialAudioResolver(
            fetchNext = { NextResult(emptyList(), null) },
            searchSongs = { query ->
                searchedQuery = query
                listOf(
                    Song("game1", "Hey-day Capriccio (Game Ver.)", "Afterglow", durationSeconds = 95, musicVideoType = MusicVideoType.UGC),
                    Song("atv_real", "Hey-day Capriccio", "Afterglow", durationSeconds = 242, musicVideoType = MusicVideoType.ATV)
                )
            }
        )

        val omv = Song(
            videoId = "omv_hd",
            title = "Hey-day Capriccio (Official Music Video)",
            artist = "Afterglow",
            durationSeconds = 245,
            musicVideoType = MusicVideoType.OMV,
            contentCategory = ContentCategory.MUSIC_VIDEO
        )
        val resolved = resolver.resolveOfficialAudio(omv)
        assertEquals("Hey-day Capriccio Afterglow", searchedQuery)
        assertEquals("atv_real", resolved.videoId)
        assertEquals(MusicVideoType.ATV, resolved.musicVideoType)
    }
}
