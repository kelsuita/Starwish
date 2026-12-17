package com.kelsuita.starswish

import com.kelsuita.starswish.data.AppLock
import com.kelsuita.starswish.data.AppLockSettings
import java.security.SecureRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    // A fixed salt keeps the digest stable between the two assertions of one test.
    private val fixedRandom = object : SecureRandom() {
        override fun nextBytes(bytes: ByteArray) {
            bytes.indices.forEach { index -> bytes[index] = index.toByte() }
        }
    }

    @Test
    fun `normalizePin accepts only ascii digits`() {
        assertEquals("1234", AppLock.normalizePin("1234"))
        assertEquals("123456", AppLock.normalizePin("123456"))
        assertNull(AppLock.normalizePin("123"))
        assertNull(AppLock.normalizePin("1234567"))
        assertNull(AppLock.normalizePin("12a4"))
        assertNull(AppLock.normalizePin(" 1234"))
        assertNull(AppLock.normalizePin(""))
        assertNull(AppLock.normalizePin("１２３４"))
        assertNull(AppLock.normalizePin("１２３４５６"))
        assertNull(AppLock.normalizePin("١٢٣٤٥٦"))
    }

    @Test
    fun `hashPin verifies the right pin and rejects others`() {
        val stored = AppLock.hashPin("2468", fixedRandom)
        assertTrue(AppLock.verifyPin("2468", stored))
        assertFalse(AppLock.verifyPin("2469", stored))
        assertFalse(AppLock.verifyPin("24680", stored))
    }

    @Test
    fun `hashPin never stores the pin and salts every digest`() {
        val first = AppLock.hashPin("1357", fixedRandom)
        val second = AppLock.hashPin("1357", fixedRandom)
        assertFalse(first.contains("1357"))
        assertEquals("A fixed salt must produce the same digest", first, second)
        assertNotEquals("A random salt must produce a different digest",
            first, AppLock.hashPin("1357"))
        assertTrue(first.startsWith("v1\$"))
    }

    @Test
    fun `verifyPin rejects malformed stored values`() {
        assertFalse(AppLock.verifyPin("1234", ""))
        assertFalse(AppLock.verifyPin("1234", "v2\$120000\$c2FsdA==\$aGFzaA=="))
        assertFalse(AppLock.verifyPin("1234", "v1\$notanumber\$c2FsdA==\$aGFzaA=="))
        assertFalse(AppLock.verifyPin("1234", "v1\$120000\$!!!\$aGFzaA=="))
    }

    @Test
    fun `shouldLock follows the enabled flag and the threshold`() {
        assertFalse(AppLock.shouldLock(enabled = false, autoLockSeconds = 60, backgroundedForMillis = 600_000L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 0, backgroundedForMillis = 1L))
        assertFalse(AppLock.shouldLock(enabled = true, autoLockSeconds = 60, backgroundedForMillis = 59_999L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 60, backgroundedForMillis = 60_000L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 300, backgroundedForMillis = 300_000L))
        // The short tiers count in seconds, so a half-minute away must not stay unlocked.
        assertFalse(AppLock.shouldLock(enabled = true, autoLockSeconds = 15, backgroundedForMillis = 14_999L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 15, backgroundedForMillis = 15_000L))
        assertFalse(AppLock.shouldLock(enabled = true, autoLockSeconds = 30, backgroundedForMillis = 29_999L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 30, backgroundedForMillis = 30_000L))
        // A negative duration means the clock moved backwards; treat it as "was away long enough".
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 300, backgroundedForMillis = -1L))
    }

    @Test
    fun `auto-lock choices follow keyguard tiers with never last`() {
        assertEquals(listOf(0, 60, 300, 900, 1800, 3600, 14400, -1), AppLock.AutoLockChoices)
        assertTrue(AppLock.AutoLockChoices.dropLast(1).zipWithNext().all { (low, high) -> low < high })
        assertEquals(AppLock.AUTO_LOCK_NEVER, AppLock.AutoLockChoices.last())
    }

    @Test
    fun `never disables time based locking but screen off and manual lock still work`() {
        assertFalse(AppLock.shouldLock(enabled = true, autoLockSeconds = AppLock.AUTO_LOCK_NEVER, backgroundedForMillis = 365L * 24 * 3600 * 1000))
        assertFalse(AppLock.shouldLock(enabled = false, autoLockSeconds = AppLock.AUTO_LOCK_NEVER, backgroundedForMillis = Long.MAX_VALUE))
    }

    @Test
    fun `legacy 15 and 30 second tiers migrate to the nearest keyguard tier`() {
        assertEquals(0, AppLock.normalizeAutoLockSeconds(15))
        assertEquals(60, AppLock.normalizeAutoLockSeconds(30))
        assertEquals(60, AppLock.normalizeAutoLockSeconds(60))
        assertEquals(300, AppLock.normalizeAutoLockSeconds(300))
        assertEquals(900, AppLock.normalizeAutoLockSeconds(900))
        assertEquals(AppLock.AUTO_LOCK_NEVER, AppLock.normalizeAutoLockSeconds(-1))
    }

    @Test
    fun `biometric timeout tracks elapsed time from last pin unlock`() {
        assertEquals(AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS, AppLock.normalizeBiometricTimeoutSeconds(12345))
        assertTrue(AppLock.biometricExpired(0L, 10_000_000L, AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS))
        assertTrue(AppLock.biometricExpired(5_000L, 4_000L, AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS))
        assertFalse(AppLock.biometricExpired(0L, 2_000L, AppLock.BIOMETRIC_NEVER))
        assertFalse(AppLock.biometricExpired(1_000L, 2_000L, AppLock.BIOMETRIC_NEVER))
        assertTrue(AppLock.biometricExpired(1_000L, 2_000L, 0L))
        assertFalse(AppLock.biometricExpired(1_000L, 1_000L + 8L * 3600 * 1000L - 1L, 8L * 3600))
        assertTrue(AppLock.biometricExpired(1_000L, 1_000L + 8L * 3600 * 1000L, 8L * 3600))
    }

    @Test
    fun `reboot detection catches different boot counts even with higher uptime`() {
        assertFalse(AppLock.rebootedSinceUnlock(storedBootCount = 3, currentBootCount = 3, storedElapsedMs = 10_000L, currentElapsedMs = 20_000L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = 3, currentBootCount = 4, storedElapsedMs = 10_000L, currentElapsedMs = 20_000L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = -1, currentBootCount = 4, storedElapsedMs = 10_000L, currentElapsedMs = 20_000L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = 4, currentBootCount = -1, storedElapsedMs = 10_000L, currentElapsedMs = 20_000L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = 3, currentBootCount = 3, storedElapsedMs = 20_000L, currentElapsedMs = 10_000L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = 3, currentBootCount = 3, storedElapsedMs = 0L, currentElapsedMs = 10_000L))
    }

    @Test
    fun `app lock is usable only with a pin`() {
        assertFalse(AppLock.usable(AppLockSettings()))
        assertTrue(AppLock.usable(AppLockSettings(hasPin = true)))
    }

    @Test
    fun `pinLockoutMillis stays free then doubles up to the cap`() {
        assertEquals(0L, AppLock.pinLockoutMillis(0))
        assertEquals(0L, AppLock.pinLockoutMillis(AppLock.PIN_FREE_ATTEMPTS - 1))
        assertEquals(30_000L, AppLock.pinLockoutMillis(AppLock.PIN_FREE_ATTEMPTS))
        assertEquals(60_000L, AppLock.pinLockoutMillis(AppLock.PIN_FREE_ATTEMPTS + 1))
        assertEquals(120_000L, AppLock.pinLockoutMillis(AppLock.PIN_FREE_ATTEMPTS + 2))
        assertEquals(15 * 60_000L, AppLock.pinLockoutMillis(AppLock.PIN_FREE_ATTEMPTS + 5))
        assertEquals(15 * 60_000L, AppLock.pinLockoutMillis(10_000))
    }

    @Test
    fun `remainingFreeAttempts counts down to the cooldown and never goes negative`() {
        assertEquals(AppLock.PIN_FREE_ATTEMPTS, AppLock.remainingFreeAttempts(0))
        assertEquals(2, AppLock.remainingFreeAttempts(AppLock.PIN_WARN_ATTEMPTS))
        assertEquals(1, AppLock.remainingFreeAttempts(AppLock.PIN_FREE_ATTEMPTS - 1))
        assertEquals(0, AppLock.remainingFreeAttempts(AppLock.PIN_FREE_ATTEMPTS))
        assertEquals(0, AppLock.remainingFreeAttempts(10_000))
    }

    @Test
    fun `the warning threshold really precedes the first cooldown`() {
        assertTrue(AppLock.PIN_WARN_ATTEMPTS < AppLock.PIN_FREE_ATTEMPTS)
        assertEquals(0L, AppLock.pinLockoutMillis(AppLock.PIN_WARN_ATTEMPTS))
        assertTrue(AppLock.remainingFreeAttempts(AppLock.PIN_WARN_ATTEMPTS) > 0)
    }

    @Test
    fun `attempts-left warning only shows while free attempts remain`() {
        assertFalse(AppLock.warnsAttemptsLeft(0, 0L))
        assertFalse(AppLock.warnsAttemptsLeft(AppLock.PIN_WARN_ATTEMPTS - 1, 0L))
        assertTrue(AppLock.warnsAttemptsLeft(AppLock.PIN_WARN_ATTEMPTS, 0L))
        assertTrue(AppLock.warnsAttemptsLeft(AppLock.PIN_FREE_ATTEMPTS - 1, 0L))
        assertFalse(AppLock.warnsAttemptsLeft(AppLock.PIN_WARN_ATTEMPTS, 1_000L))
        assertFalse(AppLock.warnsAttemptsLeft(AppLock.PIN_FREE_ATTEMPTS, 0L))
        assertFalse(AppLock.warnsAttemptsLeft(AppLock.PIN_FREE_ATTEMPTS + 1, 0L))
    }

    @Test
    fun `normalizePassword accepts any four to 128 characters including legacy pins`() {
        assertEquals("1234", AppLock.normalizePassword("1234"))
        assertEquals("123456", AppLock.normalizePassword("123456"))
        assertEquals("abcd", AppLock.normalizePassword("abcd"))
        assertEquals("Passw0rd!@# ", AppLock.normalizePassword("Passw0rd!@# "))
        assertEquals("星愿密码12", AppLock.normalizePassword("星愿密码12"))
        assertEquals("a".repeat(128), AppLock.normalizePassword("a".repeat(128)))
        assertNull(AppLock.normalizePassword(""))
        assertNull(AppLock.normalizePassword("123"))
        assertNull(AppLock.normalizePassword("a".repeat(129)))
        assertEquals(4, AppLock.MIN_PASSWORD_LENGTH)
        assertEquals(128, AppLock.MAX_PASSWORD_LENGTH)
    }

    @Test
    fun `hashPin verifies both legacy numeric pins and alphanumeric passwords`() {
        val pepper = ByteArray(32) { it.toByte() }
        val legacyStored = AppLock.hashPin("2468", fixedRandom)
        assertTrue(AppLock.verifyPin("2468", legacyStored))
        val passwordStored = AppLock.hashPin("Keyguard#2026!", fixedRandom, pepper)
        assertTrue(AppLock.verifyPin("Keyguard#2026!", passwordStored, pepper))
        assertFalse(AppLock.verifyPin("Keyguard#2026?", passwordStored, pepper))
    }

    @Test
    fun `a peppered digest needs the very same pepper`() {
        val pepper = ByteArray(32) { it.toByte() }
        val stored = AppLock.hashPin("246813", fixedRandom, pepper)
        assertTrue(stored.startsWith("v2\$"))
        assertTrue(AppLock.verifyPin("246813", stored, pepper))
        assertFalse(AppLock.verifyPin("246814", stored, pepper))
        // Without the Keystore secret the digest is unverifiable, which is the point of it.
        assertFalse(AppLock.verifyPin("246813", stored))
        assertFalse(AppLock.verifyPin("246813", stored, ByteArray(32) { 7 }))
        assertFalse(AppLock.needsPepper(stored))
    }

    @Test
    fun `legacy digests keep working and ask to be peppered`() {
        val stored = AppLock.hashPin("135790", fixedRandom)
        assertTrue(AppLock.needsPepper(stored))
        assertTrue(AppLock.verifyPin("135790", stored))
        // An older digest ignores a pepper that is offered, so upgrading cannot lock anyone out.
        assertTrue(AppLock.verifyPin("135790", stored, ByteArray(32) { 3 }))
    }

    @Test
    fun `lock defaults match the keyguard model`() {
        val defaults = AppLockSettings()
        assertTrue(defaults.lockOnScreenOff)
        assertTrue(defaults.allowScreenshots)
        assertFalse(defaults.enabled)
        assertFalse(defaults.persistUnlocked)
        assertTrue(defaults.lockAfterReboot)
        assertFalse(defaults.biometricEnabled)
        assertFalse(defaults.biometricRequireConfirmation)
        assertEquals(AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS, defaults.biometricTimeoutSeconds)
        assertTrue(defaults.autoUnlockBiometric)
        assertEquals(AppLock.DEFAULT_AUTO_LOCK_SECONDS, defaults.autoLockSeconds)
    }
}
