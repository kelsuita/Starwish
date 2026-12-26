package com.kelsuita.starswish.sync

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Supported external ledger applications that Starwish can read account balances from.
 * Adding another app only requires adding an entry here and registering a [LedgerReaderModule].
 */
enum class LedgerReaderApp(
    val id: String,
    val labelKey: String,
) {
    NONE("none", "settings.read_app_none"),
    XIAOXING("xiaoxing", "app.xiaoxing"),
    STARROAD("starroad", "app.starroad");

    val isEnabled: Boolean get() = this != NONE

    companion object {
        fun fromId(id: String?): LedgerReaderApp =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Encapsulates integration details for a single external ledger application so the rest of
 * Starwish talks to a generic capability contract rather than hardcoding package/service logic.
 */
interface LedgerReaderModule {
    val app: LedgerReaderApp
    val supportsAccessibility: Boolean
    val supportsWebDav: Boolean
    val supportsContentProvider: Boolean get() = false
    val readBalanceLabelKey: String get() = "accessibility.read_balance"
    val packageName: String

    fun isAccessibilityEnabled(context: Context): Boolean
    fun launchTargetApp(context: Context): Boolean
}

object NoLedgerReaderModule : LedgerReaderModule {
    override val app: LedgerReaderApp = LedgerReaderApp.NONE
    override val supportsAccessibility: Boolean = false
    override val supportsWebDav: Boolean = false
    override val packageName: String = ""

    override fun isAccessibilityEnabled(context: Context): Boolean = false
    override fun launchTargetApp(context: Context): Boolean = false
}

object XiaoxingLedgerReaderModule : LedgerReaderModule {
    override val app: LedgerReaderApp = LedgerReaderApp.XIAOXING
    override val supportsAccessibility: Boolean = true
    override val supportsWebDav: Boolean = true
    override val packageName: String = XiaoxingAccessibilityService.XIAOXING_PACKAGE

    override fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val component = ComponentName(context, XiaoxingAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }

    override fun launchTargetApp(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching {
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

object StarroadLedgerReaderModule : LedgerReaderModule {
    override val app: LedgerReaderApp = LedgerReaderApp.STARROAD
    override val supportsAccessibility: Boolean = false
    override val supportsWebDav: Boolean = false
    override val supportsContentProvider: Boolean = true
    override val readBalanceLabelKey: String = "starroad.read_balance"
    override val packageName: String = StarroadBalanceReader.PACKAGE_NAME

    override fun isAccessibilityEnabled(context: Context): Boolean = false

    override fun launchTargetApp(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return runCatching {
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

object LedgerReaderRegistry {
    val selectableApps: List<LedgerReaderApp> = LedgerReaderApp.entries

    fun moduleFor(app: LedgerReaderApp): LedgerReaderModule = when (app) {
        LedgerReaderApp.NONE -> NoLedgerReaderModule
        LedgerReaderApp.XIAOXING -> XiaoxingLedgerReaderModule
        LedgerReaderApp.STARROAD -> StarroadLedgerReaderModule
    }
}

/**
 * Resolves the active reader app from saved preference or upgrades legacy installs automatically
 * while defaulting fresh installs to [LedgerReaderApp.NONE].
 */
fun resolveInitialLedgerReaderApp(
    storedId: String?,
    webDavBalanceEnabled: Boolean,
    hasWebDavReadCredentials: Boolean,
    accessibilityEnabled: Boolean,
): LedgerReaderApp = when {
    storedId != null -> LedgerReaderApp.fromId(storedId)
    webDavBalanceEnabled || hasWebDavReadCredentials || accessibilityEnabled -> LedgerReaderApp.XIAOXING
    else -> LedgerReaderApp.NONE
}
