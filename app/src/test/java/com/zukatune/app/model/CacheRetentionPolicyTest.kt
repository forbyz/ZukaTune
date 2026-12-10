package com.zukatune.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheRetentionPolicyTest {

    @Test
    fun `one full unskipped play is not retained in cache unless liked or manual`() {
        val full1 = CacheRetentionPolicy.qualifiesAsFullUnskippedPlay(
            startedNearZero = true,
            wasSeekedOrSkipped = false,
            reachedNaturalEnd = true,
            accumulatedPlayMs = 180_000L,
            durationMs = 181_000L
        )
        assertTrue(full1)
        assertFalse(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 1,
                isLiked = false,
                isManuallyDownloaded = false
            )
        )
        assertFalse(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 2,
                isLiked = false,
                isManuallyDownloaded = false
            )
        )
    }

    @Test
    fun `three full unskipped plays retain track in cache`() {
        assertTrue(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 3,
                isLiked = false,
                isManuallyDownloaded = false
            )
        )
    }

    @Test
    fun `skip or seek in middle or at 80 percent disqualifies full play`() {
        val skippedMid = CacheRetentionPolicy.qualifiesAsFullUnskippedPlay(
            startedNearZero = true,
            wasSeekedOrSkipped = false,
            reachedNaturalEnd = false,
            accumulatedPlayMs = 95_000L,
            durationMs = 180_000L
        )
        assertFalse(skippedMid)

        val seekedAndFinished80Percent = CacheRetentionPolicy.qualifiesAsFullUnskippedPlay(
            startedNearZero = true,
            wasSeekedOrSkipped = true,
            reachedNaturalEnd = true,
            accumulatedPlayMs = 144_000L,
            durationMs = 180_000L
        )
        assertFalse(seekedAndFinished80Percent)

        val earlyCutoffAt80Percent = CacheRetentionPolicy.qualifiesAsFullUnskippedPlay(
            startedNearZero = true,
            wasSeekedOrSkipped = false,
            reachedNaturalEnd = true,
            accumulatedPlayMs = 144_000L,
            durationMs = 180_000L
        )
        assertFalse(earlyCutoffAt80Percent)
    }

    @Test
    fun `liked or manually downloaded tracks are always retained regardless of play count`() {
        assertTrue(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 0,
                isLiked = true,
                isManuallyDownloaded = false
            )
        )
        assertTrue(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 1,
                isLiked = true,
                isManuallyDownloaded = false
            )
        )
        assertTrue(
            CacheRetentionPolicy.shouldRetainInCache(
                fullPlayCount = 0,
                isLiked = false,
                isManuallyDownloaded = true
            )
        )
    }

    @Test
    fun `local audio helpers resolve content URIs and never synthesize YouTube art`() {
        val localSong = Song(
            videoId = "${Song.LOCAL_VIDEO_ID_PREFIX}42",
            title = "Track Lokal",
            artist = "Artist Lokal",
            thumbnailUrl = "content://media/external/audio/albumart/7"
        )
        assertTrue(localSong.isLocalFile)
        assertEquals("content://media/external/audio/media/42", localSong.resolvedLocalUri())
        assertEquals("content://media/external/audio/albumart/7", localSong.thumbnailForSize(240))
        assertEquals(listOf("content://media/external/audio/albumart/7"), localSong.thumbnailFallbackUrls(512))

        val localNoArt = localSong.copy(thumbnailUrl = "")
        assertEquals("", localNoArt.thumbnailForSize(512))
        assertTrue(localNoArt.thumbnailFallbackUrls(512).isEmpty())

        val ytSong = Song(videoId = "dQw4w9WgXcQ", title = "Online", artist = "Artist")
        assertFalse(ytSong.isLocalFile)
        assertNull(ytSong.resolvedLocalUri())
        assertTrue(ytSong.thumbnailForSize(240).contains("i.ytimg.com"))
    }
}
