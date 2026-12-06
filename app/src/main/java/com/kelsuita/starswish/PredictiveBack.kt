package com.kelsuita.starswish

import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * KernelSU-style predictive back switch. The platform flag normally comes from
 * android:enableOnBackInvokedCallback in the manifest; Android 14 exposes a hidden setter, so the
 * choice can be changed at runtime. Apply it before an Activity is created, or recreate it after.
 */
internal object PredictiveBack {
    private const val Tag = "PredictiveBack"
    private const val Setter =
        "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"

    /** True once the application-level flag can actually be changed on this device. */
    @Volatile
    var isAvailable = false
        private set

    fun apply(appInfo: ApplicationInfo, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 34) {
            isAvailable = false
            return false
        }
        val result = runCatching {
            HiddenApiBypass.addHiddenApiExemptions(Setter)
            ApplicationInfo::class.java
                .getDeclaredMethod("setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(appInfo, enabled)
        }
        result.onFailure { Log.w(Tag, "Unable to set predictive back=$enabled", it) }
        isAvailable = result.isSuccess
        return isAvailable
    }
}