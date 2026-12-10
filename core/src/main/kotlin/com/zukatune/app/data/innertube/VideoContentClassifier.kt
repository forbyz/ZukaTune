package com.zukatune.app.data.innertube

import com.zukatune.app.model.ContentCategory
import com.zukatune.app.model.MusicVideoType
import com.zukatune.app.model.Song
import java.text.Normalizer
import java.util.Locale

/**
 * Classifies YouTube Music items into official studio tracks, music videos, live performances,
 * or short rhythm-game / anime PV / gameplay clips so artist queues stay pure.
 */
object VideoContentClassifier {

    private val GAME_ANIME_CLIP_REGEX = Regex(
        """(?i)(?:\bgame\s*ver\.?\b|\bgame\s*size\b|\btv\s*size\b|\banime\s*size\b|\bshort\s*ver\.?\b|\bgameplay\b|\bplaythrough\b|\brhythm\s*game\b|\bfull\s*combo\b|\ball\s*perfect\b|\bmaster\s+chart\b|\bgarupa\b|bang\s*dream.*(?:gameplay|expert|hard|special|full\s*combo|all\s*perfect|chart)|bandori.*(?:gameplay|expert|chart)|girls\s+band\s+party.*(?:gameplay|chart|game\s*ver)|\bproject\s*sekai\b|\bproseka\b|\bd4dj\b|\blovelive\b|\bsifas\b|\bcm\s*spot\b|\bteaser\b|\btrailer\b|\bdigest\b|試聴|ゲームサイズ|アニメサイズ)"""
    )
    private val EXPERT_RHYTHM_REGEX = Regex(
        """(?i)(?:\[\s*expert\s*]|\(\s*expert\s*\)|\bexpert\s*(?:fc|ap|lv\.?|level|chart|\d+)|\bexpert\b)"""
    )
    private val PV_MARKER_REGEX = Regex("""(?i)\bpv\b""")

    private val LIVE_SHELF_REGEX = Regex("""(?i)\b(?:live|langsung|concert|konser|performance)\b""")
    private val LIVE_TITLE_REGEX = Regex(
        """(?i)(?:\blive\s+(?:at|in|from|ver\.?|version|performance|tour|session|concert)\b|\[\s*live\s*]|\(\s*live\s*\)|\bconcert\b|\bbudokan\b|\bfancam\b|\bthe\s+first\s+take\b|\bacoustic\s+live\b|ライブ)"""
    )

    private val MV_SHELF_REGEX = Regex("""(?i)\bvideos?\b""")
    private val VIDEO_SHELF_TITLE_REGEX = Regex(
        """(?i)(?:\bmusic\s+videos?\b|\bvideo\s+musik\b|\bvideos?\s+for\s+you\b|\bvideo\s+untuk\s+anda\b|\btrending\s+videos?\b|\bofficial\s+videos?\b|^\s*videos?\s*$|^\s*mv\s*$)"""
    )
    private val MV_TITLE_REGEX = Regex(
        """(?i)(?:\bofficial\s+music\s+video\b|\bmusic\s+video\b|\bofficial\s+video\b|\bm/v\b|\bmv\b|\blyric\s+video\b|\bvisualizer\b|\banimated\s+video\b)"""
    )

    private val BRACKETED_VIDEO_MARKER_REGEX = Regex(
        """\s*[\[(][^)\]]*(?:official\s*(?:music\s*)?video|music\s*video|m/v|\bmv\b|lyric\s*video|visualizer|live(?:\s*(?:ver|at|performance))?|4k|hd|8k|remaster(?:ed)?|short\s*ver|game\s*size|tv\s*size)[^)\]]*[\])]""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_VIDEO_SUFFIX_REGEX = Regex(
        """\s*(?:\||-|—)\s*(?:official\s*(?:music\s*)?video|music\s*video|\bmv\b|m/v|lyric\s*video|live\s+performance|official\s+audio).*$""",
        RegexOption.IGNORE_CASE
    )
    private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun classify(song: Song, shelfTitle: String = ""): ContentCategory {
        val title = song.title.trim()
        val isAtv = song.musicVideoType == MusicVideoType.ATV
        val dur = song.durationSeconds

        if (GAME_ANIME_CLIP_REGEX.containsMatchIn(title)) {
            return ContentCategory.GAME_ANIME_CLIP
        }
        if (!isAtv && EXPERT_RHYTHM_REGEX.containsMatchIn(title)) {
            return ContentCategory.GAME_ANIME_CLIP
        }
        if (PV_MARKER_REGEX.containsMatchIn(title) && !(isAtv && dur >= 150)) {
            return ContentCategory.GAME_ANIME_CLIP
        }
        if (song.musicVideoType == MusicVideoType.UGC && dur in 1 until MIN_OFFICIAL_DURATION_SEC) {
            return ContentCategory.GAME_ANIME_CLIP
        }

        if (LIVE_TITLE_REGEX.containsMatchIn(title) ||
            (!isAtv && LIVE_SHELF_REGEX.containsMatchIn(shelfTitle))
        ) {
            return ContentCategory.LIVE_PERFORMANCE
        }

        if (song.musicVideoType == MusicVideoType.OMV ||
            MV_TITLE_REGEX.containsMatchIn(title) ||
            (!isAtv && MV_SHELF_REGEX.containsMatchIn(shelfTitle))
        ) {
            return ContentCategory.MUSIC_VIDEO
        }

        return ContentCategory.OFFICIAL_TRACK
    }

    fun isGameOrAnimeClip(song: Song): Boolean =
        song.contentCategory == ContentCategory.GAME_ANIME_CLIP ||
            classify(song) == ContentCategory.GAME_ANIME_CLIP

    fun isVideoShelfTitle(title: String): Boolean =
        VIDEO_SHELF_TITLE_REGEX.containsMatchIn(title.trim())

    fun isMusicVideoOrYoutubeVideo(song: Song, shelfTitle: String = ""): Boolean {
        if (song.isLocalFile) return false
        if (song.musicVideoType == MusicVideoType.OMV || song.musicVideoType == MusicVideoType.UGC) {
            return true
        }
        val category = classify(song, shelfTitle)
        if (song.musicVideoType == MusicVideoType.ATV) {
            return category == ContentCategory.GAME_ANIME_CLIP
        }
        return category == ContentCategory.MUSIC_VIDEO || category == ContentCategory.GAME_ANIME_CLIP
    }

    fun cleanVideoTitleForAudioSearch(title: String): String =
        title
            .replace(BRACKETED_VIDEO_MARKER_REGEX, " ")
            .replace(TRAILING_VIDEO_SUFFIX_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .ifBlank { title.trim() }

    /**
     * Filters out rhythm-game / anime PV clips and deduplicates duplicate uploads by
     * normalized (title, artist), preferring ATV / OFFICIAL_TRACK and full-length versions.
     */
    fun filterAndDeduplicateOfficialTracks(
        songs: List<Song>,
        artistName: String? = null
    ): List<Song> {
        if (songs.isEmpty()) return emptyList()
        val byKey = LinkedHashMap<Pair<String, String>, Song>(songs.size)

        for (raw in songs) {
            val category = classify(raw)
            if (category == ContentCategory.GAME_ANIME_CLIP) continue
            val normalizedSong = if (raw.contentCategory != category) {
                raw.copy(contentCategory = category)
            } else {
                raw
            }
            val titleKey = normalizeKey(cleanVideoTitleForAudioSearch(normalizedSong.title))
            val resolvedArtist = normalizedSong.artist
                .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                ?: artistName.orEmpty()
            val artistKey = normalizeKey(resolvedArtist.substringBefore(",").substringBefore("&"))
            val dedupKey = titleKey to artistKey

            val existing = byKey[dedupKey]
            if (existing == null || scoreCandidate(normalizedSong) > scoreCandidate(existing)) {
                byKey[dedupKey] = normalizedSong
            }
        }
        return byKey.values.toList()
    }

    private fun scoreCandidate(song: Song): Int {
        var score = 0
        score += when (song.contentCategory) {
            ContentCategory.OFFICIAL_TRACK -> 1_000
            ContentCategory.MUSIC_VIDEO -> 400
            ContentCategory.LIVE_PERFORMANCE -> 200
            ContentCategory.GAME_ANIME_CLIP -> -10_000
        }
        score += when (song.musicVideoType) {
            MusicVideoType.ATV -> 500
            MusicVideoType.OFFICIAL_SOURCE_MUSIC -> 300
            MusicVideoType.UNKNOWN -> 100
            MusicVideoType.OMV -> 50
            MusicVideoType.UGC -> 0
        }
        if (song.durationSeconds >= 150) score += 120
        score += song.durationSeconds.coerceAtMost(360) / 10
        return score
    }

    private fun normalizeKey(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private const val MIN_OFFICIAL_DURATION_SEC = 115
}
