package com.zukatune.app.model

import kotlin.math.roundToInt

/**
 * Resolves the user-configured audio cache cap (down to 0 MB to disable caching)
 * and adaptively scales it based on currently available device storage.
 */
object AdaptiveCachePolicy {
    const val MIN_CACHE_MB = 0
    const val MAX_CACHE_MB = 2000
    const val STEP_MB = 50
    const val LOW_STORAGE_RESERVE_MB = 500L

    fun snapMb(rawMb: Int): Int {
        val clamped = rawMb.coerceIn(MIN_CACHE_MB, MAX_CACHE_MB)
        if (clamped <= 0) return 0
        val snapped = (clamped.toDouble() / STEP_MB).roundToInt() * STEP_MB
        return snapped.coerceIn(MIN_CACHE_MB, MAX_CACHE_MB)
    }

    fun computeEffectiveLimitMb(
        configuredMaxMb: Int,
        availableStorageBytes: Long,
        adaptiveEnabled: Boolean
    ): Int {
        val clampedMax = configuredMaxMb.coerceIn(MIN_CACHE_MB, MAX_CACHE_MB)
        if (clampedMax <= 0) return 0
        if (!adaptiveEnabled) return clampedMax

        val availMb = (availableStorageBytes / (1024L * 1024L)).coerceAtLeast(0L)
        if (availMb < LOW_STORAGE_RESERVE_MB) return 0

        val dynamicCap = (((availMb - LOW_STORAGE_RESERVE_MB) * 0.10).toInt() / STEP_MB) * STEP_MB
        return dynamicCap.coerceIn(STEP_MB, clampedMax)
    }
}
