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
    fun `normalizePin accepts only four to six digits`() {
        assertEquals("1234", AppLock.normalizePin("1234"))
        assertEquals("123456", AppLock.normalizePin("123456"))
        assertNull(AppLock.normalizePin("123"))
        assertNull(AppLock.normalizePin("1234567"))
        assertNull(AppLock.normalizePin("12a4"))
        assertNull(AppLock.normalizePin(" 1234"))
        assertNull(AppLock.normalizePin(""))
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
    fun `auto-lock choices stay ordered and offer the short tiers`() {
        assertEquals(listOf(0, 15, 30, 60, 300), AppLock.AutoLockChoices)
        assertTrue(AppLock.AutoLockChoices.zipWithNext().all { (low, high) -> low < high })
        assertTrue(AppLock.AutoLockChoices.all { it in 0..3600 })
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
    fun `a new pin must be exactly six digits`() {
        assertEquals("123456", AppLock.normalizeNewPin("123456"))
        assertNull(AppLock.normalizeNewPin("1234"))
        assertNull(AppLock.normalizeNewPin("12345"))
        assertNull(AppLock.normalizeNewPin("1234567"))
        assertNull(AppLock.normalizeNewPin("12345a"))
        assertEquals(6, AppLock.NEW_PIN_LENGTH)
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
    fun `screen-off and screenshot switches default to on`() {
        val defaults = AppLockSettings()
        assertTrue(defaults.lockOnScreenOff)
        assertTrue(defaults.allowScreenshots)
        assertFalse(defaults.enabled)
        assertEquals(AppLock.DEFAULT_AUTO_LOCK_SECONDS, defaults.autoLockSeconds)
    }
}
