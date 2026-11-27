package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricLockTimeoutLogicTest {

    @Test
    fun testTimeoutOptionsConstants() {
        assertEquals(0, BiometricLockManager.TIMEOUT_IMMEDIATELY)
        assertEquals(60, BiometricLockManager.TIMEOUT_1_MINUTE)
        assertEquals(300, BiometricLockManager.TIMEOUT_5_MINUTES)
        assertEquals(900, BiometricLockManager.TIMEOUT_15_MINUTES)
        assertEquals(3600, BiometricLockManager.TIMEOUT_1_HOUR)

        assertEquals(
            listOf(0, 60, 300, 900, 3600),
            BiometricLockManager.TIMEOUT_OPTIONS
        )
    }

    @Test
    fun testSessionUnlockStateTracking() {
        BiometricLockManager.isSessionUnlocked = false
        assertFalse(BiometricLockManager.isSessionUnlocked)

        BiometricLockManager.isSessionUnlocked = true
        assertTrue(BiometricLockManager.isSessionUnlocked)

        BiometricLockManager.isAuthenticating = true
        assertTrue(BiometricLockManager.isAuthenticating)
        BiometricLockManager.isAuthenticating = false
        assertFalse(BiometricLockManager.isAuthenticating)
    }

    @Test
    fun testElapsedSecondsCalculation() {
        val now = 100_000L
        val backgroundAt = 30_000L // 过去 70 秒
        val elapsedSeconds = (now - backgroundAt) / 1000
        assertEquals(70L, elapsedSeconds)

        // 超过 1 分钟（60秒）应判定为超时
        assertTrue(elapsedSeconds >= BiometricLockManager.TIMEOUT_1_MINUTE)
        // 未超过 5 分钟（300秒）
        assertFalse(elapsedSeconds >= BiometricLockManager.TIMEOUT_5_MINUTES)
    }
}
