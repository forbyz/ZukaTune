package com.zukatune.app.data.spotify

import com.zukatune.app.model.Song
import com.zukatune.app.model.SpotifyTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocalPlaylistSyncMatcherTest {

    @Test
    fun `buildSearchQuery removes video noise tags and picks primary artist`() {
        val song = Song(
            videoId = "abc123",
            title = "About You (Official Music Video) [Lyrics]",
            artist = "The 1975, Other Artist"
        )
        assertEquals("About You The 1975", LocalPlaylistSyncMatcher.buildSearchQuery(song))
    }

    @Test
    fun `pickBestSpotifyTrack selects exact title and artist match with closest duration`() {
        val source = Song(
            videoId = "yt1",
            title = "Alexandra (Official Audio)",
            artist = "Reality Club",
            durationSeconds = 238
        )
        val candidates = listOf(
            SpotifyTrack(
                id = "wrong1",
                title = "Alexandra",
                artist = "Third Eye Blind",
                artists = listOf("Third Eye Blind"),
                durationMs = 240_000,
                uri = "spotify:track:wrong1"
            ),
            SpotifyTrack(
                id = "live1",
                title = "Alexandra - Live Acoustic",
                artist = "Reality Club",
                artists = listOf("Reality Club"),
                durationMs = 310_000,
                uri = "spotify:track:live1"
            ),
            SpotifyTrack(
                id = "exact1",
                title = "Alexandra",
                artist = "Reality Club",
                artists = listOf("Reality Club"),
                durationMs = 238_000,
                uri = "spotify:track:exact1"
            )
        )

        val picked = LocalPlaylistSyncMatcher.pickBestSpotifyTrack(source, candidates)
        assertNotNull(picked)
        assertEquals("exact1", picked?.id)
    }

    @Test
    fun `pickBestSpotifyTrack rejects unrelated tracks below score threshold`() {
        val source = Song(
            videoId = "yt2",
            title = "Completely Different Song",
            artist = "Indie Band",
            durationSeconds = 200
        )
        val candidates = listOf(
            SpotifyTrack(
                id = "bad1",
                title = "Totally Unrelated Track",
                artist = "Other Singer",
                artists = listOf("Other Singer"),
                durationMs = 350_000,
                uri = "spotify:track:bad1"
            )
        )

        assertNull(LocalPlaylistSyncMatcher.pickBestSpotifyTrack(source, candidates))
    }
}
