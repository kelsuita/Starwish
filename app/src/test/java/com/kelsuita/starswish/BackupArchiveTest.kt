package com.kelsuita.starswish

import com.kelsuita.starswish.data.AccountCardImages
import com.kelsuita.starswish.data.AccountCardImages.fileNameFor
import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.AppLock
import com.kelsuita.starswish.data.BackupArchive
import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.LocalBackupPolicy
import com.kelsuita.starswish.data.LocalBackupStamp
import com.kelsuita.starswish.data.LocalDataClock
import com.kelsuita.starswish.sync.QuickSyncDecision
import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.decideQuickSync
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupArchiveTest {
    private fun sampleBackup() = BackupData(
        exportedAt = 1L,
        accounts = listOf(BankAccount("a", "现金", 100L, 1L)),
        goals = emptyList(),
        appearance = Appearance(),
    )

    private fun assertPasswordRequired(block: () -> Unit) {
        try {
            block()
        } catch (_: BackupArchive.BackupPasswordRequiredException) {
            return
        }
        fail("Expected BackupPasswordRequiredException")
    }

    private fun assertPasswordWrong(block: () -> Unit) {
        try {
            block()
        } catch (_: BackupArchive.BackupPasswordException) {
            return
        }
        fail("Expected BackupPasswordException")
    }

    @Test fun zipRoundTripsWithoutPassword() {
        val entries = listOf(
            "backup.json" to sampleBackup().toJson().toByteArray(Charsets.UTF_8),
            "images/image" to ByteArray(2048) { it.toByte() },
        )
        val zip = BackupArchive.writeBackupZip(entries, null)
        val decoded = BackupArchive.readBackupZip(zip, null)
        assertEquals(entries.map { it.first }.toSet(), decoded.map { it.first }.toSet())
        for ((name, bytes) in entries) {
            assertArrayEquals(bytes, decoded.first { it.first == name }.second)
        }
    }

    @Test fun zipRoundTripsWithAesPassword() {
        val entries = listOf(
            "backup.json" to sampleBackup().toJson().toByteArray(Charsets.UTF_8),
            "extras.json" to "{\"fonts\":[]}".toByteArray(Charsets.UTF_8),
        )
        val zip = BackupArchive.writeBackupZip(entries, "secret123")
        val decoded = BackupArchive.readBackupZip(zip, "secret123")
        for ((name, bytes) in entries) {
            assertArrayEquals(bytes, decoded.first { it.first == name }.second)
        }
    }

    @Test fun encryptedZipRequiresPasswordAndRejectsWrongOne() {
        val zip = BackupArchive.writeBackupZip(
            listOf("backup.json" to sampleBackup().toJson().toByteArray(Charsets.UTF_8)),
            "secret123",
        )
        assertPasswordRequired { BackupArchive.readBackupZip(zip, null) }
        assertPasswordWrong { BackupArchive.readBackupZip(zip, "wrong") }
    }

    @Test fun corruptBytesAreRejectedAsInvalidFile() {
        val garbage = ByteArray(128) { (it * 7).toByte() }
        try {
            BackupArchive.read(garbage, null)
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun legacyJsonBackupStillReads() {
        val backup = sampleBackup()
        val payload = BackupArchive.read(backup.toJson().toByteArray(Charsets.UTF_8))
        assertEquals(backup, payload.backup)
        assertEquals(null, payload.extras)
        val withBom = BackupArchive.read("\uFEFF".toByteArray(Charsets.UTF_8) + backup.toJson().toByteArray(Charsets.UTF_8))
        assertEquals(backup, withBom.backup)
    }

    @Test fun archiveReadsExtrasImagesAndFonts() {
        val backup = sampleBackup()
        val imageUrl = "https://example.com/card.png"
        val fileName = fileNameFor(imageUrl)
        val imageBytes = ByteArray(321) { it.toByte() }
        val fontBytes = ByteArray(64) { (it + 1).toByte() }
        val extras = """
            {"images":[{"url":"$imageUrl","fileName":"$fileName"}],
             "fonts":["custom-font"],
             "appLock":{"enabled":true,"pinLength":6}}
        """.trimIndent()
        val zip = BackupArchive.writeBackupZip(
            listOf(
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "extras.json" to extras.toByteArray(Charsets.UTF_8),
                "images/$fileName" to imageBytes,
                "fonts/custom-font" to fontBytes,
            ),
            null,
        )
        val payload = BackupArchive.read(zip, null)
        assertEquals(backup, payload.backup)
        assertTrue(payload.extras?.appLock?.enabled == true)
        assertEquals(6, payload.extras?.appLock?.pinLength)
        assertArrayEquals(imageBytes, payload.images.getValue(imageUrl))
        assertArrayEquals(fontBytes, payload.fonts.getValue("custom-font"))
    }

    @Test fun unknownFontAndUnsafeImageNamesAreIgnored() {
        val backup = sampleBackup()
        val extras = """{"images":[{"url":"https://example.com/a","fileName":"../evil"}],"fonts":["passwd"]}"""
        val zip = BackupArchive.writeBackupZip(
            listOf(
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "extras.json" to extras.toByteArray(Charsets.UTF_8),
            ),
            null,
        )
        val payload = BackupArchive.read(zip, null)
        assertTrue(payload.extras?.images?.isEmpty() == true)
        assertTrue(payload.extras?.fonts?.isEmpty() == true)
        assertTrue(payload.images.isEmpty())
        assertTrue(payload.fonts.isEmpty())
    }

    @Test fun zipWithOnlyBackupJsonIsValid() {
        val backup = sampleBackup()
        val zip = BackupArchive.writeBackupZip(
            listOf("backup.json" to backup.toJson().toByteArray(Charsets.UTF_8)),
            null,
        )
        assertEquals(backup, BackupArchive.read(zip, null).backup)
    }

    @Test fun unknownEntriesBeforeCoreJsonAreSkipped() {
        val backup = sampleBackup()
        val zip = BackupArchive.writeBackupZip(
            listOf(
                "notes.txt" to ByteArray(4096) { 7 },
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "future/data.bin" to ByteArray(2048) { 3 },
            ),
            null,
        )
        assertEquals(backup, BackupArchive.read(zip, null).backup)
    }

    @Test fun quickSyncUploadsWhenNoRemoteOrLocalNewer() {
        val base = 1_000_000L
        assertEquals(QuickSyncDecision.UploadLocal, decideQuickSync(emptyList(), base, 0L, null))
        val remote = listOf(WebDavBackup("cloud-1", modified = base, length = 1, href = "/cloud-1"))
        assertEquals(
            QuickSyncDecision.UploadLocal,
            decideQuickSync(remote, localChangedAt = base + 60_000L, lastBackupAt = base, knownRemoteName = "cloud-1"),
        )
        assertEquals(
            QuickSyncDecision.UpToDate,
            decideQuickSync(remote, localChangedAt = base, lastBackupAt = base, knownRemoteName = "cloud-1"),
        )
    }

    @Test fun quickSyncReportsNewerCloudFromAnotherDevice() {
        val base = 1_000_000L
        val remote = listOf(
            WebDavBackup("cloud-old", modified = base, length = 1, href = "/old"),
            WebDavBackup("cloud-new", modified = base + 120_000L, length = 1, href = "/new"),
        )
        val decision = decideQuickSync(
            remote = remote,
            localChangedAt = base + 10_000L,
            lastBackupAt = base,
            knownRemoteName = "cloud-old",
        )
        assertTrue(decision is QuickSyncDecision.UseCloud)
        assertEquals("cloud-new", (decision as QuickSyncDecision.UseCloud).backup.name)
    }

    @Test fun quickSyncUploadsLocalWhenNewerThanForeignCloud() {
        val base = 1_000_000L
        val remote = listOf(WebDavBackup("cloud", modified = base, length = 1, href = "/cloud"))
        assertEquals(
            QuickSyncDecision.UploadLocal,
            decideQuickSync(remote, localChangedAt = base + 60_000L, lastBackupAt = 0L, knownRemoteName = ""),
        )
    }

    @Test fun localBackupNamesCarryDeviceNameTimestampAndExtension() {
        val name = LocalBackupPolicy.fileName("My Phone/Test:1", 0L)
        assertTrue(name.startsWith(LocalBackupPolicy.PREFIX))
        assertTrue(name.endsWith(LocalBackupPolicy.EXTENSION))
        assertTrue(name.contains("My-Phone-Test-1"))
        assertFalse(name.contains('/'))
        assertFalse(name.contains(':'))
        assertTrue(LocalBackupPolicy.isBackupName(name))
        assertEquals("My-Phone-Test-1-Test", LocalBackupPolicy.sanitizeDeviceName("  My Phone/Test:1-Test  "))
        assertEquals("Starwish", LocalBackupPolicy.sanitizeDeviceName("   "))
        assertTrue(LocalBackupPolicy.isManagedName(name))
        // A manual export (no device segment) is restorable but never touched by retention.
        assertTrue(LocalBackupPolicy.isBackupName("starswish-backup-20261216-104814.zip"))
        assertFalse(LocalBackupPolicy.isManagedName("starswish-backup-20261216-104814.zip"))
    }

    @Test fun localBackupRetentionKeepsNewestEntries() {
        val stamps = (1L..5L).map { LocalBackupStamp("backup-$it", it) }
        val deleted = LocalBackupPolicy.stampsToDelete(stamps, 2)
        assertEquals(setOf("backup-1", "backup-2", "backup-3"), deleted.map { it.name }.toSet())
        assertTrue(LocalBackupPolicy.stampsToDelete(stamps, 10).isEmpty())
    }

    @Test fun localBackupDueRespectsToggleFolderAndInterval() {
        val hour = 60L * 60L * 1000L
        assertTrue(LocalBackupPolicy.due(true, true, 12 * hour, 24, 10 * hour))
        assertFalse(LocalBackupPolicy.due(false, true, 0L, 24, 100 * hour))
        assertFalse(LocalBackupPolicy.due(true, false, 0L, 24, 100 * hour))
        assertTrue(LocalBackupPolicy.due(true, true, 0L, 24, 1L))
        assertFalse(LocalBackupPolicy.due(true, true, 10 * hour, 24, 33 * hour))
        assertTrue(LocalBackupPolicy.due(true, true, 10 * hour, 24, 34 * hour))
    }

    @Test fun localDataClockTracksUserDataNotBookkeeping() {
        assertFalse(LocalDataClock.shouldTrack("hitokoto"))
        assertTrue(LocalDataClock.shouldTrack("quote_enabled"))
        assertTrue(LocalDataClock.shouldTrack("accounts"))
        assertTrue(LocalDataClock.shouldTrack("theme_mode"))
        assertTrue(LocalDataClock.shouldTrack("font_choice"))
        assertTrue(LocalDataClock.shouldTrack("webdav_balance_enabled"))
        assertFalse(LocalDataClock.shouldTrack(LocalDataClock.KEY_LAST_CHANGE))
        assertFalse(LocalDataClock.shouldTrack("webdav_backup_last_at"))
        assertFalse(LocalDataClock.shouldTrack("webdav_connected"))
        assertFalse(LocalDataClock.shouldTrack("local_backup_last_at"))
        assertFalse(LocalDataClock.shouldTrack("quick_sync_remote_name"))
        assertFalse(LocalDataClock.shouldTrack("backup_option_card_images"))
        assertFalse(LocalDataClock.shouldTrack("app_lock_unlocked_persist"))
        assertFalse(LocalDataClock.shouldTrack("update_notified_release_key"))
        assertFalse(LocalDataClock.shouldTrack("goal_sort"))
    }

    @Test fun appLockBackupNormalizesLegacyValues() {
        val lock = com.kelsuita.starswish.data.AppLockBackup(
            enabled = true,
            autoLockSeconds = 15,
            biometricTimeoutSeconds = 12345L,
            pinHash = "v1\$120000\$x\$y",
            pinLength = 6,
        )
        assertEquals(0, AppLock.normalizeAutoLockSeconds(lock.autoLockSeconds))
        assertEquals(AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS, AppLock.normalizeBiometricTimeoutSeconds(lock.biometricTimeoutSeconds))
    }
}
