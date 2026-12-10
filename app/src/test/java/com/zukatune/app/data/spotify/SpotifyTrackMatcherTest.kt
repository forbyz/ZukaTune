package com.zukatune.app.data.spotify

import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals("sp_scarlet_1", resolved?.sourceTrackId)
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
        assertEquals("sp_cached_1", resolved?.sourceTrackId)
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

    @Test
    fun `resolve matches Japanese title against bilingual YT Music title`() = runBlocking {
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "yt_drama_1",
                        title = "ドラマツルギー - Dramaturgy (Cover)",
                        artist = "millsage",
                        durationSeconds = 240,
                        musicVideoType = MusicVideoType.ATV
                    )
                )
            }
        )

        val resolved = matcher.resolve(
            SpotifyTrack(
                id = "sp_drama_jp",
                title = "ドラマツルギー",
                artist = "millsage",
                artists = listOf("millsage"),
                durationMs = 240_000
            )
        )

        assertNotNull(resolved)
        assertEquals("yt_drama_1", resolved?.videoId)
    }

    @Test
    fun `resolve preserves pure CJK title during normalization and uses fallback query`() = runBlocking {
        val seenQueries = mutableListOf<String>()
        val matcher = SpotifyTrackMatcher(
            searchSongs = { query ->
                seenQueries.add(query)
                if (seenQueries.size == 1) {
                    emptyList()
                } else {
                    listOf(
                        Song(
                            videoId = "yt_cjk_1",
                            title = "反照は背理",
                            artist = "millsage",
                            durationSeconds = 215,
                            musicVideoType = MusicVideoType.ATV
                        )
                    )
                }
            }
        )

        val norm = SpotifyTrackMatcher.normalize("反照は背理")
        assertEquals("反照は背理", norm)

        val resolved = matcher.resolve(
            SpotifyTrack(
                id = "sp_cjk_1",
                title = "反照は背理 (Remix)",
                artist = "millsage",
                artists = listOf("millsage"),
                durationMs = 215_000
            )
        )

        assertEquals(2, seenQueries.size)
        assertNotNull(resolved)
        assertEquals("yt_cjk_1", resolved?.videoId)
    }

    @Test
    fun `resolve with verifyPlayable skips unplayable #1 ATV and selects playable bilingual #2`() = runBlocking {
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "XpaePmNUisM",
                        title = "Grey saga",
                        artist = "ChouCho - Topic",
                        durationSeconds = 213,
                        musicVideoType = MusicVideoType.ATV
                    ),
                    Song(
                        videoId = "FBJHwIfj-Tg",
                        title = "灰色のサーガ",
                        artist = "ChouCho - Topic",
                        durationSeconds = 211,
                        musicVideoType = MusicVideoType.ATV
                    )
                )
            },
            isVideoPlayable = { videoId -> videoId == "FBJHwIfj-Tg" },
            isVideoKnownUnplayable = { videoId -> videoId == "XpaePmNUisM" }
        )

        val resolved = matcher.resolve(
            track = SpotifyTrack(
                id = "sp_grey_saga",
                title = "Grey saga",
                artist = "ChouCho",
                artists = listOf("ChouCho"),
                durationMs = 213_000
            ),
            verifyPlayable = true
        )

        assertNotNull(resolved)
        assertEquals("FBJHwIfj-Tg", resolved?.videoId)
        assertEquals("sp_grey_saga", resolved?.sourceTrackId)
    }

    @Test
    fun `resolve with verifyPlayable evicts known-unplayable cached videoId and replaces it`() = runBlocking {
        var cachedId: String? = "XpaePmNUisM"
        val deletedIds = mutableListOf<String>()
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "XpaePmNUisM",
                        title = "Grey saga",
                        artist = "ChouCho - Topic",
                        durationSeconds = 213,
                        musicVideoType = MusicVideoType.ATV
                    ),
                    Song(
                        videoId = "alt_playable_1",
                        title = "Grey saga",
                        artist = "ChouCho",
                        durationSeconds = 213,
                        musicVideoType = MusicVideoType.ATV
                    )
                )
            },
            readCachedVideoId = { cachedId },
            writeCachedVideoId = { _, vid, _ -> cachedId = vid },
            deleteCachedVideoId = { id ->
                deletedIds.add(id)
                if (id == "sp_evict_1") cachedId = null
            },
            isVideoPlayable = { videoId -> videoId == "alt_playable_1" },
            isVideoKnownUnplayable = { videoId -> videoId == "XpaePmNUisM" }
        )

        val resolved = matcher.resolve(
            track = SpotifyTrack(
                id = "sp_evict_1",
                title = "Grey saga",
                artist = "ChouCho",
                artists = listOf("ChouCho"),
                durationMs = 213_000
            ),
            verifyPlayable = true
        )

        assertTrue(deletedIds.contains("sp_evict_1"))
        assertNotNull(resolved)
        assertEquals("alt_playable_1", resolved?.videoId)
        assertEquals("alt_playable_1", cachedId)
    }

    @Test
    fun `resolve with verifyPlayable preserves cached videoId on transient playability failure`() = runBlocking {
        val deletedIds = mutableListOf<String>()
        val matcher = SpotifyTrackMatcher(
            searchSongs = { emptyList() },
            readCachedVideoId = { "yt_cached_99" },
            deleteCachedVideoId = { id -> deletedIds.add(id) },
            isVideoPlayable = { false },
            isVideoKnownUnplayable = { false }
        )

        val resolved = matcher.resolve(
            track = SpotifyTrack(
                id = "sp_offline_1",
                title = "Yoru ni Kakeru",
                artist = "YOASOBI",
                artists = listOf("YOASOBI"),
                durationMs = 261_000
            ),
            verifyPlayable = true
        )

        assertNull(resolved)
        assertFalse(deletedIds.contains("sp_offline_1"))
    }

    @Test
    fun `resolve with verifyPlayable falls back to searchVideos when all searchSongs candidates fail`() = runBlocking {
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "dead_atv_1",
                        title = "Grey saga",
                        artist = "ChouCho - Topic",
                        durationSeconds = 213,
                        musicVideoType = MusicVideoType.ATV
                    )
                )
            },
            searchVideos = {
                listOf(
                    Song(
                        videoId = "KJYdOh0_Jbo",
                        title = "ChouCho - 灰色のサーガ [Official MV]",
                        artist = "ChouCho Official Channel",
                        durationSeconds = 307,
                        musicVideoType = MusicVideoType.OMV,
                        contentCategory = ContentCategory.MUSIC_VIDEO
                    )
                )
            },
            avoidMusicVideosProvider = { true },
            isVideoPlayable = { videoId -> videoId == "KJYdOh0_Jbo" }
        )

        val resolved = matcher.resolve(
            track = SpotifyTrack(
                id = "sp_mv_fallback",
                title = "Grey saga",
                artist = "ChouCho",
                artists = listOf("ChouCho"),
                durationMs = 213_000
            ),
            verifyPlayable = true
        )

        assertNotNull(resolved)
        assertEquals("KJYdOh0_Jbo", resolved?.videoId)
    }

    @Test
    fun `findPlayableAlternative excludes failed videoId and skips cache persistence`() = runBlocking {
        var writeCount = 0
        val matcher = SpotifyTrackMatcher(
            searchSongs = {
                listOf(
                    Song(
                        videoId = "XpaePmNUisM",
                        title = "Grey saga",
                        artist = "ChouCho - Topic",
                        durationSeconds = 213,
                        musicVideoType = MusicVideoType.ATV
                    ),
                    Song(
                        videoId = "playable_alt_2",
                        title = "Grey saga",
                        artist = "ChouCho",
                        durationSeconds = 214,
                        musicVideoType = MusicVideoType.ATV
                    )
                )
            },
            writeCachedVideoId = { _, _, _ -> writeCount++ },
            isVideoPlayable = { videoId -> videoId == "playable_alt_2" }
        )

        val alternative = matcher.findPlayableAlternative(
            title = "Grey saga",
            artist = "ChouCho",
            durationSeconds = 213,
            excludeVideoIds = setOf("XpaePmNUisM")
        )

        assertNotNull(alternative)
        assertEquals("playable_alt_2", alternative?.videoId)
        assertEquals(0, writeCount)
    }
}
