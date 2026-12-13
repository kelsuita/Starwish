package com.kelsuita.starswish.sync

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-based envelope used for WebDAV backups.
 *
 * The file starts with a fixed magic/version marker, followed by the PBKDF2 salt, the AES-GCM
 * nonce and the ciphertext. The marker is authenticated as additional data so a file cannot be
 * misread as an older format without the GCM tag failing.
 */
internal object WebDavBackupCrypto {
    const val MIN_SECRET_LENGTH = 6

    private val magic = "STARWISH-WEBDAV-BACKUP-1\n".toByteArray(StandardCharsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val ITERATIONS = 210_000
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    class CryptoException : Exception()

    fun encrypt(plain: ByteArray, secret: CharArray): ByteArray {
        if (secret.size < MIN_SECRET_LENGTH) throw CryptoException()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(secret, salt), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(magic)
            magic + salt + iv + cipher.doFinal(plain)
        } catch (error: GeneralSecurityException) {
            throw CryptoException().also { it.initCause(error) }
        } finally {
            salt.fill(0)
        }
    }

    fun decrypt(payload: ByteArray, secret: CharArray): ByteArray {
        if (payload.size <= magic.size + SALT_BYTES + IV_BYTES) throw CryptoException()
        if (!payload.copyOfRange(0, magic.size).contentEquals(magic)) throw CryptoException()
        val saltStart = magic.size
        val ivStart = saltStart + SALT_BYTES
        val bodyStart = ivStart + IV_BYTES
        val salt = payload.copyOfRange(saltStart, ivStart)
        val iv = payload.copyOfRange(ivStart, bodyStart)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(secret, salt), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(magic)
            cipher.doFinal(payload, bodyStart, payload.size - bodyStart)
        } catch (error: GeneralSecurityException) {
            throw CryptoException().also { it.initCause(error) }
        } finally {
            salt.fill(0)
            iv.fill(0)
        }
    }

    private fun key(secret: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(secret, salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
