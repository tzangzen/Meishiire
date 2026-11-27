package com.tzangzen.meishiire

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class AppPinManagerTest {

    private class MockStorage : PinStorageProvider {
        private val map = mutableMapOf<String, Any>()
        override fun getBoolean(key: String, defValue: Boolean) = (map[key] as? Boolean) ?: defValue
        override fun putBoolean(key: String, value: Boolean) { map[key] = value }
        override fun getString(key: String, defValue: String?) = (map[key] as? String) ?: defValue
        override fun putString(key: String, value: String?) { if (value != null) map[key] = value else map.remove(key) }
        override fun getInt(key: String, defValue: Int) = (map[key] as? Int) ?: defValue
        override fun putInt(key: String, value: Int) { map[key] = value }
        override fun getLong(key: String, defValue: Long) = (map[key] as? Long) ?: defValue
        override fun putLong(key: String, value: Long) { map[key] = value }
        override fun remove(vararg keys: String) { keys.forEach { map.remove(it) } }
    }

    private class MockCrypto : PinCryptoProvider {
        override fun generateSalt(): ByteArray = ByteArray(16) { 0x01 }
        override fun computeHmac(salt: ByteArray, pin: String): ByteArray {
            val key = SecretKeySpec(ByteArray(32) { 0x02 }, "HmacSHA256")
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(key)
            mac.update(salt)
            return mac.doFinal(pin.toByteArray())
        }
    }

    private class MockClock : PinClockProvider {
        var elapsed: Long = 100_000L
        var wall: Long = 1_700_000_000_000L
        override fun elapsedRealtimeMs() = elapsed
        override fun currentTimeMillis() = wall
    }

    private lateinit var storage: MockStorage
    private lateinit var crypto: MockCrypto
    private lateinit var clock: MockClock
    private lateinit var manager: AppPinManager

    @Before
    fun setUp() {
        storage = MockStorage()
        crypto = MockCrypto()
        clock = MockClock()
        manager = AppPinManager(storage, crypto, clock)
    }

    @Test
    fun testPinFormatValidation() {
        assertFalse(manager.isValidPinFormat("123"))
        assertFalse(manager.isValidPinFormat("12345"))
        assertFalse(manager.isValidPinFormat("123a"))
        assertFalse(manager.isValidPinFormat(""))
        assertTrue(manager.isValidPinFormat("0000"))
        assertTrue(manager.isValidPinFormat("9876"))
    }

    @Test
    fun testSetupAndVerifySuccess() {
        assertFalse(manager.isPinEnabled())
        assertTrue(manager.setupPin("1234"))
        assertTrue(manager.isPinEnabled())

        val result = manager.verifyPin("1234")
        assertTrue(result is AppPinManager.VerifyResult.Success)
    }

    @Test
    fun testFailedAttemptsAndLockoutLadder() {
        manager.setupPin("1234")

        // 连续输错 1~4 次
        for (i in 1..4) {
            val res = manager.verifyPin("0000")
            assertTrue(res is AppPinManager.VerifyResult.Incorrect)
            assertEquals(5 - i, (res as AppPinManager.VerifyResult.Incorrect).remainingAttempts)
        }

        // 第 5 次触发锁定 30 秒
        val res5 = manager.verifyPin("0000")
        assertTrue(res5 is AppPinManager.VerifyResult.LockedOut)
        assertEquals(30L, (res5 as AppPinManager.VerifyResult.LockedOut).lockoutSeconds)

        // 时间推进 31 秒解除锁定
        clock.elapsed += 31_000L
        clock.wall += 31_000L

        // 第 6 次错误翻倍为 60 秒
        val res6 = manager.verifyPin("0000")
        assertTrue(res6 is AppPinManager.VerifyResult.LockedOut)
        assertEquals(60L, (res6 as AppPinManager.VerifyResult.LockedOut).lockoutSeconds)
    }

    @Test
    fun testRebootLockoutPersistenceAndClockTamperDefense() {
        manager.setupPin("1234")
        for (i in 1..5) manager.verifyPin("0000")

        // 模拟手机重启：单调时钟归零为 5 秒，但绝对时间推进 10 秒
        clock.elapsed = 5_000L
        clock.wall += 10_000L

        // 仍应被锁定 20 秒
        var remaining = manager.getRemainingLockoutSeconds()
        assertEquals(20L, remaining)

        // 模拟恶意倒拨系统时间（倒流回 100 秒前）
        clock.wall -= 100_000L
        remaining = manager.getRemainingLockoutSeconds()
        // 触发防作弊重置为完整的 30 秒惩罚
        assertEquals(30L, remaining)
    }

    @Test
    fun testChangeAndDisablePinRequiresOldPin() {
        manager.setupPin("1234")

        // 错旧 PIN 拒绝修改
        assertFalse(manager.changePin("0000", "5678"))
        // 正确旧 PIN 修改成功
        assertTrue(manager.changePin("1234", "5678"))
        assertTrue(manager.verifyPin("5678") is AppPinManager.VerifyResult.Success)

        // 错旧 PIN 拒绝关闭
        assertFalse(manager.disablePin("0000"))
        assertTrue(manager.isPinEnabled())

        // 正确旧 PIN 成功关闭
        assertTrue(manager.disablePin("5678"))
        assertFalse(manager.isPinEnabled())
    }

    @Test
    fun testBiometricLockDisabledCascades() {
        manager.setupPin("1234")
        assertTrue(manager.isPinEnabled())

        manager.onBiometricLockDisabled()
        assertFalse(manager.isPinEnabled())
    }
}
