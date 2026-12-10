package com.zukatune.app.data.innertube

import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoContentClassifierTest {

    @Test
    fun `blocks BanG Dream Garupa rhythm game clips and anime short cuts`() {
        val clips = listOf(
            Song("clip1", "[BanG Dream! Garupa] Scarlet Sky EXPERT Full Combo", "Afterglow", durationSeconds = 112, musicVideoType = MusicVideoType.UGC),
            Song("clip2", "Afterglow - Hey-day狂騒曲 (Game Ver.)", "Afterglow", durationSeconds = 105, musicVideoType = MusicVideoType.ATV),
            Song("clip3", "Tsunagu, Soramoyou (TV Size)", "Afterglow", durationSeconds = 90, musicVideoType = MusicVideoType.ATV),
            Song("clip4", "Scarlet Sky [BanG Dream! Girls Band Party Gameplay]", "Afterglow", durationSeconds = 118, musicVideoType = MusicVideoType.UGC),
            Song("clip5", "Y.O.L.O!!!!! Short Ver. PV", "Afterglow", durationSeconds = 95, musicVideoType = MusicVideoType.OMV),
            Song("clip6", "Random Short Cut", "Afterglow", durationSeconds = 85, musicVideoType = MusicVideoType.UGC)
        )

        for (clip in clips) {
            assertEquals("Expected GAME_ANIME_CLIP for ${clip.title}", ContentCategory.GAME_ANIME_CLIP, VideoContentClassifier.classify(clip))
            assertTrue(VideoContentClassifier.isGameOrAnimeClip(clip))
        }
    }

    @Test
    fun `keeps full official Afterglow ATV tracks and separates MV and Live performances`() {
        val fullOfficial = Song("atv1", "Scarlet Sky", "Afterglow", durationSeconds = 251, musicVideoType = MusicVideoType.ATV)
        val bangDreamFullTitle = Song("atv2", "That Is How I Roll! (BanG Dream! Original)", "Afterglow", durationSeconds = 248, musicVideoType = MusicVideoType.ATV)
        val mvSong = Song("omv1", "Scarlet Sky (Official Music Video)", "Afterglow", durationSeconds = 255, musicVideoType = MusicVideoType.OMV)
        val liveSong = Song("live1", "Tied to the Skies (Live at Nippon Budokan)", "Afterglow", durationSeconds = 280, musicVideoType = MusicVideoType.OMV)

        assertEquals(ContentCategory.OFFICIAL_TRACK, VideoContentClassifier.classify(fullOfficial))
        assertEquals(ContentCategory.OFFICIAL_TRACK, VideoContentClassifier.classify(bangDreamFullTitle))
        assertEquals(ContentCategory.MUSIC_VIDEO, VideoContentClassifier.classify(mvSong, shelfTitle = "Videos"))
        assertEquals(ContentCategory.LIVE_PERFORMANCE, VideoContentClassifier.classify(liveSong, shelfTitle = "Live performances"))
        assertFalse(VideoContentClassifier.isGameOrAnimeClip(fullOfficial))
    }

    @Test
    fun `deduplicates duplicate tracks preferring ATV official audio over OMV`() {
        val mv = Song("omv1", "Hey-day Capriccio (Official Music Video)", "Afterglow", durationSeconds = 246, musicVideoType = MusicVideoType.OMV, contentCategory = ContentCategory.MUSIC_VIDEO)
        val atv = Song("atv1", "Hey-day Capriccio", "Afterglow", durationSeconds = 245, musicVideoType = MusicVideoType.ATV, contentCategory = ContentCategory.OFFICIAL_TRACK)
        val clip = Song("clip1", "Hey-day Capriccio (Game Size)", "Afterglow", durationSeconds = 100, musicVideoType = MusicVideoType.UGC)

        val cleaned = VideoContentClassifier.filterAndDeduplicateOfficialTracks(listOf(mv, atv, clip), "Afterglow")
        assertEquals(1, cleaned.size)
        assertEquals("atv1", cleaned[0].videoId)
        assertEquals(MusicVideoType.ATV, cleaned[0].musicVideoType)
    }

    @Test
    fun `identifies music videos YouTube UGC videos and video shelf titles while keeping official ATV tracks`() {
        val officialAtv = Song("a1", "Night Dancer", "imase", durationSeconds = 210, musicVideoType = MusicVideoType.ATV)
        val officialMv = Song("m1", "Night Dancer (Official Music Video)", "imase", durationSeconds = 215, musicVideoType = MusicVideoType.OMV)
        val youtubeUgc = Song("u1", "Night Dancer Cover", "Creator", durationSeconds = 200, musicVideoType = MusicVideoType.UGC)

        assertFalse(VideoContentClassifier.isMusicVideoOrYoutubeVideo(officialAtv))
        assertTrue(VideoContentClassifier.isMusicVideoOrYoutubeVideo(officialMv))
        assertTrue(VideoContentClassifier.isMusicVideoOrYoutubeVideo(youtubeUgc))

        assertTrue(VideoContentClassifier.isVideoShelfTitle("Music videos for you"))
        assertTrue(VideoContentClassifier.isVideoShelfTitle("Video musik"))
        assertFalse(VideoContentClassifier.isVideoShelfTitle("Quick picks"))
        assertFalse(VideoContentClassifier.isVideoShelfTitle("Listen again"))
    }
}
