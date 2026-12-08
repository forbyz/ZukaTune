package com.zukatune.app.data.spotify

import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpotifyTrackMatcherTest {

    @Test
    fun `resolve prefers clean ATV candidate over game or anime clip and persists mapping`() = runBlocking {
        var persistedId: String? = null
        var persistedVid: String? = null
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "game_clip_1",
                        title = "Scarlet Sky (BanG Dream! Garupa Expert Play)",
                        artist = "Afterglow",
                        durationSeconds = 98,
                        musicVideoType = MusicVideoType.UGC,
                        contentCategory = ContentCategory.GAME_ANIME_CLIP
                    ),
                    Song(
                        videoId = "atv_scarlet",
                        title = "Scarlet Sky",
                        artist = "Afterglow",
                        durationSeconds = 250,
                        musicVideoType = MusicVideoType.ATV,
                        contentCategory = ContentCategory.OFFICIAL_TRACK
                    )
                )
            },
            writeCachedVideoId = { id, vid, _ ->
                persistedId = id
                persistedVid = vid
            }
        )

        val resolved = matcher.resolve(
            SpotifyTrack(
                id = "sp_scarlet_1",
                title = "Scarlet Sky (Remastered 2024)",
                artist = "Afterglow",
                artists = listOf("Afterglow"),
                album = "ONE OF US",
                durationMs = 250_000,
                thumbnailUrl = "https://i.scdn.co/image/sample"
            )
        )

        assertNotNull(resolved)
        assertEquals("atv_scarlet", resolved?.videoId)
        assertEquals("sp_scarlet_1", persistedId)
        assertEquals("atv_scarlet", persistedVid)
    }

    @Test
    fun `resolve returns cached videoId without invoking search`() = runBlocking {
        var searchCalls = 0
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                searchCalls++
                emptyList()
            },
            readCachedVideoId = { id -> if (id == "sp_cached_1") "yt_cached_99" else null }
        )

        val resolved = matcher.resolve(
            SpotifyTrack(
                id = "sp_cached_1",
                title = "Yoru ni Kakeru",
                artist = "YOASOBI",
                artists = listOf("YOASOBI"),
                durationMs = 261_000
            )
        )

        assertNotNull(resolved)
        assertEquals("yt_cached_99", resolved?.videoId)
        assertEquals(0, searchCalls)
    }

    @Test
    fun `resolve returns null when candidate similarity is below threshold`() = runBlocking {
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "unrelated_vid",
                        title = "Classical Piano Sonata No 14",
                        artist = "Ludwig van Beethoven",
                        durationSeconds = 420
                    )
                )
            }
        )

        val resolved = matcher.resolve(
            SpotifyTrack(
                id = "sp_mismatch",
                title = "Blinding Lights",
                artist = "The Weeknd",
                artists = listOf("The Weeknd"),
                durationMs = 200_000
            )
        )

        assertNull(resolved)
    }
}
