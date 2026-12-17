package com.kelsuita.starswish.data

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/**
 * Thin wrapper around the platform biometric APIs. Biometrics is only a shortcut for the
 * Starwish PIN, so devices without an enrolled biometric simply keep using the PIN.
 */
object Biometrics {
    /** Android 10+ has the public BiometricManager used to check enrollment. */
    fun isAvailable(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canAuthenticate(context)

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun canAuthenticate(context: Context): Boolean {
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            } else {
                @Suppress("DEPRECATION")
                manager.canAuthenticate()
            }
        }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Shows the system biometric prompt. [onResult] receives true only on a successful match;
     * errors and the negative button both report false so the caller can fall back to the PIN.
     */
    fun authenticate(
        activity: Activity,
        title: String,
        negativeText: String,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            prompt(activity, title, negativeText, onResult)
            true
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun prompt(
        activity: Activity,
        title: String,
        negativeText: String,
        onResult: (Boolean) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val signal = android.os.CancellationSignal()
        var finished = false
        fun deliver(ok: Boolean) {
            if (finished) return
            finished = true
            onResult(ok)
        }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setNegativeButton(negativeText, executor) { _, _ ->
                signal.cancel()
                deliver(false)
            }
            .build()
        prompt.authenticate(
            signal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    deliver(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    deliver(false)
                }

                override fun onAuthenticationFailed() {
                    // Keep the prompt open; a later success or error finishes the attempt.
                }
            },
        )
    }
}
