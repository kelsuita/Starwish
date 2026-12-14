package com.kelsuita.starswish

import com.kelsuita.starswish.data.migratedWebDavBalance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The read-mode selector moved from developer options into the backup card and no longer requires
 * developer mode. These cases pin the one-time upgrade rule: keep the choice that was actually in
 * effect, so a stored WebDAV flag that developer mode was suppressing cannot start reading on its
 * own after the upgrade.
 */
class BalanceReadModeTest {
    @Test fun anInstallReallyReadingOverWebDavKeepsIt() {
        assertTrue(migratedWebDavBalance(developerMode = true, webDavBalance = true))
    }

    @Test fun aStoredWebDavFlagSuppressedByDeveloperModeFallsBackToAccessibility() {
        assertFalse(migratedWebDavBalance(developerMode = false, webDavBalance = true))
    }

    @Test fun anInstallOnAccessibilityStaysOnAccessibility() {
        assertFalse(migratedWebDavBalance(developerMode = false, webDavBalance = false))
        assertFalse(migratedWebDavBalance(developerMode = true, webDavBalance = false))
    }
}