package com.kelsuita.starswish.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * A device-bound secret that is mixed into the stored PIN digest.
 *
 * The salted PBKDF2 digest alone can be attacked offline: a four or six digit PIN is a small
 * search space, and a copy of `savings_v1.xml` (or a WebDAV backup of it) is enough to try every
 * combination at leisure. The pepper lives in the Android Keystore, never leaves the device and
 * is not part of any backup, so the same file is useless anywhere else.
 *
 * The value is derived once per process and cached. If the Keystore is unavailable (some emulators,
 * a broken TEE) the caller falls back to the unpeppered format, so setting a PIN never fails; PINs
 * that already have a pepper simply cannot be verified on that device, which is the same trade-off
 * a lost Keystore key always implies.
 */
internal object PinPepper {
    private const val ALIAS = "starswish_pin_pepper"
    private const val PROVIDER = "AndroidKeyStore"
    private const val HMAC = "HmacSHA256"

    private var cached: ByteArray? = null
    private var unavailable = false

    /** The pepper bytes, or null when this device cannot provide a Keystore HMAC key. */
    fun get(): ByteArray? {
        cached?.let { return it }
        if (unavailable) return null
        val value = runCatching { derive() }.getOrNull()
        if (value == null) unavailable = true else cached = value
        return value
    }

    private fun derive(): ByteArray {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val key = (keyStore.getKey(ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, PROVIDER)
            generator.init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build(),
            )
            generator.generateKey()
        }
        val mac = Mac.getInstance(HMAC).apply { init(key) }
        return mac.doFinal(ALIAS.toByteArray(Charsets.UTF_8))
    }
}
