package com.kelsuita.starswish

import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.LedgerReaderRegistry
import com.kelsuita.starswish.sync.NoLedgerReaderModule
import com.kelsuita.starswish.sync.StarroadLedgerReaderModule
import com.kelsuita.starswish.sync.XiaoxingLedgerReaderModule
import com.kelsuita.starswish.sync.resolveInitialLedgerReaderApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerReaderModuleTest {
    @Test
    fun `fromId resolves known ids and defaults unknown to NONE`() {
        assertEquals(LedgerReaderApp.NONE, LedgerReaderApp.fromId(null))
        assertEquals(LedgerReaderApp.NONE, LedgerReaderApp.fromId(""))
        assertEquals(LedgerReaderApp.NONE, LedgerReaderApp.fromId("unknown"))
        assertEquals(LedgerReaderApp.NONE, LedgerReaderApp.fromId("none"))
        assertEquals(LedgerReaderApp.XIAOXING, LedgerReaderApp.fromId("xiaoxing"))
    }

    @Test
    fun `resolveInitialLedgerReaderApp defaults fresh installs to NONE and migrates legacy setups`() {
        assertEquals(
            LedgerReaderApp.NONE,
            resolveInitialLedgerReaderApp(
                storedId = null,
                webDavBalanceEnabled = false,
                hasWebDavReadCredentials = false,
                accessibilityEnabled = false,
            ),
        )
        assertEquals(
            LedgerReaderApp.XIAOXING,
            resolveInitialLedgerReaderApp(
                storedId = null,
                webDavBalanceEnabled = true,
                hasWebDavReadCredentials = false,
                accessibilityEnabled = false,
            ),
        )
        assertEquals(
            LedgerReaderApp.XIAOXING,
            resolveInitialLedgerReaderApp(
                storedId = null,
                webDavBalanceEnabled = false,
                hasWebDavReadCredentials = true,
                accessibilityEnabled = false,
            ),
        )
        assertEquals(
            LedgerReaderApp.XIAOXING,
            resolveInitialLedgerReaderApp(
                storedId = null,
                webDavBalanceEnabled = false,
                hasWebDavReadCredentials = false,
                accessibilityEnabled = true,
            ),
        )
        // Explicit user choice of "none" survives even when legacy flags or permissions exist.
        assertEquals(
            LedgerReaderApp.NONE,
            resolveInitialLedgerReaderApp(
                storedId = "none",
                webDavBalanceEnabled = true,
                hasWebDavReadCredentials = true,
                accessibilityEnabled = true,
            ),
        )
    }

    @Test
    fun `registry exposes selectable apps and capabilities per module`() {
        assertEquals(
            listOf(LedgerReaderApp.NONE, LedgerReaderApp.XIAOXING, LedgerReaderApp.STARROAD),
            LedgerReaderRegistry.selectableApps,
        )

        val noneModule = LedgerReaderRegistry.moduleFor(LedgerReaderApp.NONE)
        assertSame(NoLedgerReaderModule, noneModule)
        assertFalse(noneModule.app.isEnabled)
        assertFalse(noneModule.supportsAccessibility)
        assertFalse(noneModule.supportsWebDav)
        assertFalse(noneModule.supportsContentProvider)

        val xiaoxingModule = LedgerReaderRegistry.moduleFor(LedgerReaderApp.XIAOXING)
        assertSame(XiaoxingLedgerReaderModule, xiaoxingModule)
        assertTrue(xiaoxingModule.app.isEnabled)
        assertTrue(xiaoxingModule.supportsAccessibility)
        assertTrue(xiaoxingModule.supportsWebDav)
        assertFalse(xiaoxingModule.supportsContentProvider)

        val starroadModule = LedgerReaderRegistry.moduleFor(LedgerReaderApp.STARROAD)
        assertSame(StarroadLedgerReaderModule, starroadModule)
        assertTrue(starroadModule.app.isEnabled)
        assertFalse(starroadModule.supportsAccessibility)
        assertFalse(starroadModule.supportsWebDav)
        assertTrue(starroadModule.supportsContentProvider)
        assertEquals("starroad.read_balance", starroadModule.readBalanceLabelKey)
    }

    @Test
    fun `backup json preserves ledgerReaderApp and allows absent legacy field`() {
        val original = BackupData(
            version = 2,
            exportedAt = 1234L,
            accounts = emptyList(),
            goals = emptyList(),
            appearance = Appearance(),
            ledgerReaderApp = LedgerReaderApp.XIAOXING.id,
        )
        val restored = BackupData.fromJson(original.toJson())
        assertEquals("xiaoxing", restored.ledgerReaderApp)

        val legacyJson = """{"format":"starswish-backup","version":2,"exportedAt":1234,"accounts":[],"goals":[],"appearance":{}}"""
        val legacy = BackupData.fromJson(legacyJson)
        assertEquals(null, legacy.ledgerReaderApp)
    }
}
