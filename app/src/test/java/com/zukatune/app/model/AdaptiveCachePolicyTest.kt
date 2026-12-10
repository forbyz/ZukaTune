package com.zukatune.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveCachePolicyTest {

    @Test
    fun `snapMb clamps to range and snaps to 50 MB steps with 0 MB disabled`() {
        assertEquals(0, AdaptiveCachePolicy.snapMb(-100))
        assertEquals(0, AdaptiveCachePolicy.snapMb(0))
        assertEquals(50, AdaptiveCachePolicy.snapMb(40))
        assertEquals(500, AdaptiveCachePolicy.snapMb(512))
        assertEquals(2000, AdaptiveCachePolicy.snapMb(5120))
    }

    @Test
    fun `zero configured limit always returns 0 MB even when adaptive is enabled`() {
        assertEquals(
            0,
            AdaptiveCachePolicy.computeEffectiveLimitMb(
                configuredMaxMb = 0,
                availableStorageBytes = 50L * 1024L * 1024L * 1024L,
                adaptiveEnabled = true
            )
        )
    }

    @Test
    fun `when adaptive disabled returns clamped configured max regardless of free storage`() {
        assertEquals(
            500,
            AdaptiveCachePolicy.computeEffectiveLimitMb(
                configuredMaxMb = 500,
                availableStorageBytes = 200L * 1024L * 1024L,
                adaptiveEnabled = false
            )
        )
    }

    @Test
    fun `when adaptive enabled trims cap under low storage and disables below 500 MB reserve`() {
        assertEquals(
            0,
            AdaptiveCachePolicy.computeEffectiveLimitMb(
                configuredMaxMb = 1000,
                availableStorageBytes = 400L * 1024L * 1024L,
                adaptiveEnabled = true
            )
        )
        assertEquals(
            150,
            AdaptiveCachePolicy.computeEffectiveLimitMb(
                configuredMaxMb = 500,
                availableStorageBytes = 2L * 1024L * 1024L * 1024L,
                adaptiveEnabled = true
            )
        )
        assertEquals(
            500,
            AdaptiveCachePolicy.computeEffectiveLimitMb(
                configuredMaxMb = 500,
                availableStorageBytes = 20L * 1024L * 1024L * 1024L,
                adaptiveEnabled = true
            )
        )
    }
}
