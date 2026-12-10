package com.zukatune.app.model

/**
 * Kebijakan retensi cache audio offline:
 * Lagu hanya dipertahankan di cache jika:
 * - Diputar penuh tanpa skip minimal 3x (termasuk di tengah atau 80%), ATAU
 * - Disukai / di-favoritkan, ATAU
 * - Diunduh secara manual oleh pengguna.
 */
object CacheRetentionPolicy {
    const val REQUIRED_FULL_PLAYS = 3
    const val START_TOLERANCE_MS = 2_500L
    const val END_TOLERANCE_MS = 3_000L

    fun qualifiesAsFullUnskippedPlay(
        startedNearZero: Boolean,
        wasSeekedOrSkipped: Boolean,
        reachedNaturalEnd: Boolean,
        accumulatedPlayMs: Long,
        durationMs: Long
    ): Boolean {
        if (!startedNearZero || wasSeekedOrSkipped || !reachedNaturalEnd) return false
        if (durationMs <= 0L) return false
        val requiredMs = (durationMs - END_TOLERANCE_MS).coerceAtLeast(1_000L)
        return accumulatedPlayMs >= requiredMs
    }

    fun shouldRetainInCache(
        fullPlayCount: Int,
        isLiked: Boolean,
        isManuallyDownloaded: Boolean
    ): Boolean = isLiked || isManuallyDownloaded || fullPlayCount >= REQUIRED_FULL_PLAYS
}
