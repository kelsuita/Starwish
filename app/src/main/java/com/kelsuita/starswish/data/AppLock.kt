package com.kelsuita.starswish.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Lock options stored in `savings_v1`; [hasPin] is derived from the stored hash, not a flag.
 *
 * The settings follow Keyguard's vault lock options: an auto-lock delay, screen-off and reboot
 * locking, optionally keeping the unlocked state across process death, and biometrics as a
 * shortcut for the PIN with its own timeout.
 */
data class AppLockSettings(
    val enabled: Boolean = false,
    /**
     * Seconds the app may stay in the background before it locks again; 0 locks at once and
     * [AppLock.AUTO_LOCK_NEVER] never locks on time.
     */
    val autoLockSeconds: Int = AppLock.DEFAULT_AUTO_LOCK_SECONDS,
    /** Lock the moment the display turns off, whatever [autoLockSeconds] says. */
    val lockOnScreenOff: Boolean = true,
    /** Screenshots stay allowed; the recents thumbnail is hidden while the lock is on. */
    val allowScreenshots: Boolean = true,
    /** Keep the unlocked state across process death until the timeout/reboot/manual lock. */
    val persistUnlocked: Boolean = false,
    /** Require the PIN again after a device reboot while [persistUnlocked] is on. */
    val lockAfterReboot: Boolean = true,
    /** Biometrics can unlock the app as a shortcut for the PIN. */
    val biometricEnabled: Boolean = false,
    /** Ask for an explicit confirmation tap after a successful biometric prompt. */
    val biometricRequireConfirmation: Boolean = false,
    /** Seconds a biometric unlock stays valid before the PIN is required again; -1 = never. */
    val biometricTimeoutSeconds: Long = AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS,
    /** Prompt biometrics automatically when the lock screen opens. */
    val autoUnlockBiometric: Boolean = true,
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
    /** Digits an existing legacy PIN may have; kept for validating legacy stored entries. */
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6

    /** Length a legacy numeric PIN used; new passwords use [MIN_PASSWORD_LENGTH]..[MAX_PASSWORD_LENGTH]. */
    const val NEW_PIN_LENGTH = 6

    /** Keyguard-style password length bounds: any 4..128 characters (letters, digits, symbols). */
    const val MIN_PASSWORD_LENGTH = 4
    const val MAX_PASSWORD_LENGTH = 128

    const val AUTO_LOCK_NEVER = -1
    const val DEFAULT_AUTO_LOCK_SECONDS = 60

    /** Keyguard's auto-lock delay tiers, plus Never. */
    val AutoLockChoices = listOf(0, 60, 300, 900, 1800, 3600, 14400, AUTO_LOCK_NEVER)

    const val BIOMETRIC_NEVER = -1L
    const val DEFAULT_BIOMETRIC_TIMEOUT_SECONDS = 14L * 24 * 60 * 60

    /** Keyguard's "Require master password after" tiers, plus never. */
    val BiometricTimeoutChoices = listOf(
        0L,
        8L * 60 * 60,
        24L * 60 * 60,
        7L * 24 * 60 * 60,
        14L * 24 * 60 * 60,
        BIOMETRIC_NEVER,
    )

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

    /** The lock can only be passed with the Starwish PIN; biometrics is only a shortcut. */
    fun usable(settings: AppLockSettings): Boolean = settings.hasPin

    /**
     * Older builds stored 15 s / 30 s tiers; map any out-of-range legacy value onto the closest
     * Keyguard tier so an upgrade keeps a sensible delay.
     */
    fun normalizeAutoLockSeconds(value: Int): Int = when {
        value in AutoLockChoices -> value
        value <= 0 -> 0
        value <= 15 -> 0
        value <= 60 -> 60
        value <= 300 -> 300
        value <= 900 -> 900
        value <= 1800 -> 1800
        value <= 3600 -> 3600
        else -> 14400
    }

    fun normalizeBiometricTimeoutSeconds(value: Long): Long =
        if (value in BiometricTimeoutChoices) value else DEFAULT_BIOMETRIC_TIMEOUT_SECONDS

    /**
     * Whether too much time has passed since the last PIN verification and the PIN must be entered
     * again before biometrics can unlock.
     *
     * A negative timeout means never; 0 requires the PIN every time; a missing or future timestamp
     * requires the PIN once so the timeout always has an anchor.
     */
    fun biometricExpired(lastPinUnlockAt: Long, now: Long, timeoutSeconds: Long): Boolean {
        if (timeoutSeconds < 0L) return false
        if (timeoutSeconds == 0L) return true
        if (lastPinUnlockAt <= 0L || now < lastPinUnlockAt) return true
        return now - lastPinUnlockAt >= timeoutSeconds * 1_000L
    }

    /**
     * Whether the device rebooted since the last persisted unlock, comparing both `BOOT_COUNT`
     * and `elapsedRealtime` so a device running longer after reboot than before still locks.
     */
    fun rebootedSinceUnlock(
        storedBootCount: Int,
        currentBootCount: Int,
        storedElapsedMs: Long,
        currentElapsedMs: Long,
    ): Boolean {
        if (storedBootCount < 0 || currentBootCount < 0 || storedBootCount != currentBootCount) {
            return true
        }
        return storedElapsedMs <= 0L || currentElapsedMs < storedElapsedMs
    }

    private const val VERSION_LEGACY = "v1"
    private const val VERSION_PEPPERED = "v2"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val HMAC = "HmacSHA256"

    fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

    /**
     * Returns the digits of a valid PIN, or null when the input is not 4–6 ASCII digits. Non-digits
     * are rejected rather than stripped so a pasted number with spaces cannot silently change.
     * Used for verifying an existing PIN: builds before the six-digit rule stored four and five
     * digit PINs, and those must keep working.
     */
    fun normalizePin(pin: String): String? =
        pin.takeIf { it.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && it.all(::isAsciiDigit) }

    /** Returns [password] when its length is within [MIN_PASSWORD_LENGTH]..[MAX_PASSWORD_LENGTH], preserving whitespace and Unicode characters. */
    fun normalizePassword(password: String): String? =
        password.takeIf { it.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH }

    /**
     * `v1$iterations$salt$hash`, or `v2$iterations$salt$pepperedHash` when a device-bound
     * [pepper] is available. The pepper is an HMAC key kept in the Android Keystore, so a copy of
     * `savings_v1.xml` cannot be brute-forced off the device. [pin] must already be valid.
     */
    fun hashPin(
        pin: String,
        random: SecureRandom = SecureRandom(),
        pepper: ByteArray? = null,
    ): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val digest = derive(pin, salt, ITERATIONS)
        val stored = if (pepper == null) digest else applyPepper(digest, pepper)
        val encoder = Base64.getEncoder()
        val version = if (pepper == null) VERSION_LEGACY else VERSION_PEPPERED
        return listOf(version, ITERATIONS.toString(), encoder.encodeToString(salt), encoder.encodeToString(stored))
            .joinToString("$")
    }

    /** True for digests written before the Keystore pepper existed; they can be upgraded in place. */
    fun needsPepper(stored: String): Boolean = stored.startsWith("$VERSION_LEGACY$")

    /**
     * Compares in constant time so a wrong PIN cannot be narrowed down by timing. A peppered
     * digest cannot be checked without the matching [pepper]; legacy digests ignore it.
     */
    fun verifyPin(pin: String, stored: String, pepper: ByteArray? = null): Boolean {
        val parts = stored.split("$")
        if (parts.size != 4) return false
        val peppered = when (parts[0]) {
            VERSION_LEGACY -> false
            VERSION_PEPPERED -> true
            else -> return false
        }
        if (peppered && pepper == null) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1..1_000_000 } ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        val base = derive(pin, salt, iterations)
        val actual = if (peppered) applyPepper(base, pepper!!) else base
        return MessageDigest.isEqual(expected, actual)
    }

    /** HMAC-SHA256(pepper, digest): a device-bound second layer over the salted PBKDF2 digest. */
    private fun applyPepper(digest: ByteArray, pepper: ByteArray): ByteArray =
        Mac.getInstance(HMAC).run {
            init(SecretKeySpec(pepper, HMAC))
            doFinal(digest)
        }

    /**
     * Milliseconds of background time after which the app must lock again. A threshold of zero
     * locks as soon as the app leaves the foreground, so any positive background time counts;
     * [AUTO_LOCK_NEVER] disables time-based locking (screen-off/reboot/manual still lock).
     */
    fun shouldLock(enabled: Boolean, autoLockSeconds: Int, backgroundedForMillis: Long): Boolean {
        if (!enabled) return false
        if (autoLockSeconds < 0) return false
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
