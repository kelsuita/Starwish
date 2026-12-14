package com.kelsuita.starswish.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** How the app is unlocked. The device credential is preferred; the PIN is the fallback. */
enum class AppLockMode { DEVICE, PIN }

/** Lock options stored in `savings_v1`; [hasPin] is derived from the stored hash, not a flag. */
data class AppLockSettings(
    val enabled: Boolean = false,
    val mode: AppLockMode = AppLockMode.DEVICE,
    /** Seconds the app may stay in the background before it locks again; 0 locks at once. */
    val autoLockSeconds: Int = AppLock.DEFAULT_AUTO_LOCK_SECONDS,
    val hasPin: Boolean = false,
    /** Digits of the stored PIN, so the lock screen can draw the right number of dots. */
    val pinLength: Int = 0,
)

/**
 * App lock primitives shared by the settings page, the lock screen and the unit tests.
 *
 * The PIN is never stored: only a PBKDF2-HMAC-SHA256 digest with a random salt is kept, so a
 * backup of `savings_v1` cannot reveal it. The digest is deliberately slow enough to make a
 * brute-force of a four-digit PIN expensive without a noticeable unlock delay.
 */
object AppLock {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6
    const val DEFAULT_AUTO_LOCK_SECONDS = 60

    /** Auto-lock choices offered in settings: immediately, 15 s, 30 s, one minute, five minutes. */
    val AutoLockChoices = listOf(0, 15, 30, 60, 300)

    /** Wrong PIN attempts allowed before the first cooldown kicks in. */
    const val PIN_FREE_ATTEMPTS = 5

    /** Failures from which the lock screen starts warning about the remaining free attempts. */
    const val PIN_WARN_ATTEMPTS = 3

    /** Free attempts still left before [pinLockoutMillis] starts throttling; never negative. */
    fun remainingFreeAttempts(failedAttempts: Int): Int =
        (PIN_FREE_ATTEMPTS - failedAttempts).coerceAtLeast(0)

    /**
     * Whether the lock screen should warn how many free attempts remain. Once the first cooldown
     * has been reached the remaining free attempts are zero (and attempts are no longer "free"),
     * so the warning is only meaningful between [PIN_WARN_ATTEMPTS] and [PIN_FREE_ATTEMPTS].
     */
    fun warnsAttemptsLeft(failedAttempts: Int, retryAfterMillis: Long): Boolean =
        retryAfterMillis <= 0L && failedAttempts in PIN_WARN_ATTEMPTS until PIN_FREE_ATTEMPTS

    /**
     * Cooldown after [failedAttempts] consecutive wrong PINs: none below [PIN_FREE_ATTEMPTS],
     * then 30 s doubling per further failure, capped at 15 minutes. Persisting the deadline in
     * the store keeps a rotation or a process restart from resetting the throttle.
     */
    fun pinLockoutMillis(failedAttempts: Int): Long {
        if (failedAttempts < PIN_FREE_ATTEMPTS) return 0L
        val steps = (failedAttempts - PIN_FREE_ATTEMPTS).coerceAtMost(5)
        return (30_000L shl steps).coerceAtMost(15 * 60_000L)
    }

    /** The lock can only be passed with a PIN or a promptable device credential. */
    fun usable(settings: AppLockSettings, deviceSecure: Boolean): Boolean = settings.hasPin || deviceSecure

    private const val VERSION = "v1"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    /**
     * Returns the digits of a valid PIN, or null when the input is not 4–6 digits. Non-digits are
     * rejected rather than stripped so a pasted number with spaces cannot silently change.
     */
    fun normalizePin(pin: String): String? =
        pin.takeIf { it.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && it.all(Char::isDigit) }

    /** `v1$iterations$salt$hash`; [pin] must already be valid. */
    fun hashPin(pin: String, random: SecureRandom = SecureRandom()): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val digest = derive(pin, salt, ITERATIONS)
        val encoder = Base64.getEncoder()
        return listOf(VERSION, ITERATIONS.toString(), encoder.encodeToString(salt), encoder.encodeToString(digest))
            .joinToString("$")
    }

    /** Compares in constant time so a wrong PIN cannot be narrowed down by timing. */
    fun verifyPin(pin: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 4 || parts[0] != VERSION) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1..1_000_000 } ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        val actual = derive(pin, salt, iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    /**
     * Milliseconds of background time after which the app must lock again. A threshold of zero
     * locks as soon as the app leaves the foreground, so any positive background time counts.
     */
    fun shouldLock(enabled: Boolean, autoLockSeconds: Int, backgroundedForMillis: Long): Boolean {
        if (!enabled) return false
        if (backgroundedForMillis < 0L) return true
        return backgroundedForMillis >= autoLockSeconds.coerceAtLeast(0) * 1_000L
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
