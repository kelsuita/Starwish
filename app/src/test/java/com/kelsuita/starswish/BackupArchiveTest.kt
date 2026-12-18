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
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import com.kelsuita.starswish.data.BackupExtras
import com.kelsuita.starswish.data.BackupOptions
import com.kelsuita.starswish.data.AppLockBackup
import com.kelsuita.starswish.data.WebDavCredentialsBackup
import com.kelsuita.starswish.sync.CloudConflictReason
import com.kelsuita.starswish.sync.WebDavBackupCrypto
import com.kelsuita.starswish.sync.cloudConflictReason

class BackupArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private fun input(bytes: ByteArray) = folder.newFile().apply { writeBytes(bytes) }

    private fun zipOf(entries: List<Pair<String, ByteArray>>) = folder.newFile().apply {
        java.util.zip.ZipOutputStream(outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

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

    @Test fun archiveRejectsExcessUnknownEntries() {
        val entries = listOf("backup.json" to sampleBackup().toJson().toByteArray()) + (1..256).map { "ignored-$it" to byteArrayOf(1) }
        val zip = zipOf(entries)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { BackupArchive.read(zip) }
    }

    @Test fun unknownEntriesCountTowardExpandedBudget() {
        val out = folder.newFile()
        java.util.zip.ZipOutputStream(out.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("backup.json"))
            zip.write(sampleBackup().toJson().toByteArray())
            zip.closeEntry()
            val block = ByteArray(1024 * 1024)
            zip.putNextEntry(java.util.zip.ZipEntry("ignored.bin"))
            repeat(BackupArchive.MAX_ARCHIVE_BYTES.toInt() / block.size + 1) { zip.write(block) }
            zip.closeEntry()
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { BackupArchive.read(out) }
    }

    @Test fun largeFontStaysOnDiskUntilClose() {
        val source = folder.newFile()
        java.io.RandomAccessFile(source, "rw").use { it.setLength(26L * 1024 * 1024) }
        val archive = folder.newFile()
        BackupArchive.writeArchive(archive, sampleBackup(), BackupExtras(fonts = listOf("custom-font")),
            mapOf("fonts/custom-font" to source), null)
        val staged = BackupArchive.read(archive).use { payload ->
            assertTrue(archive.delete())
            payload.fonts.getValue("custom-font").also { assertEquals(source.length(), it.length()) }
        }
        assertFalse(staged.exists())
    }

    @Test fun plaintextExcludesLoginAndPinAndIgnoresLegacyCredentials() {
        val auth = WebDavCredentialsBackup(password = "private", secret = "secret")
        val extras = BackupExtras(appLock = AppLockBackup(pinHash = "digest"), webDavRead = auth, webDavBackup = auth)
        val archive = folder.newFile()
        BackupArchive.writeArchive(archive, sampleBackup(), extras, emptyMap(), null)
        java.util.zip.ZipFile(archive).use { zip ->
            assertEquals("{}", zip.getInputStream(zip.getEntry("extras.json")).bufferedReader().use { it.readText() })
        }
        val old = zipOf(listOf("backup.json" to sampleBackup().toJson().toByteArray(),
            "extras.json" to """{"webDavRead":{"password":"private"},"webDavBackup":{"secret":"secret"}}""".toByteArray()))
        BackupArchive.read(old, "unused").use { assertEquals(BackupExtras(), it.extras) }
    }

    @Test fun encryptedZipRequiresPasswordAndRejectsWrongOne() {
        val zip = folder.newFile()
        val extras = BackupExtras(webDavRead = WebDavCredentialsBackup(password = "private"))
        BackupArchive.writeArchive(zip, sampleBackup(), extras, emptyMap(), "secret123")
        assertPasswordRequired { BackupArchive.read(zip) }
        assertPasswordWrong { BackupArchive.read(zip, "wrong") }
        BackupArchive.read(zip, "secret123").use {
            assertEquals(sampleBackup(), it.backup)
            assertEquals(extras, it.extras)
        }
    }

    @Test fun legacyEnvelopeRequiresExplicitPassword() {
        val file = input(WebDavBackupCrypto.encrypt(sampleBackup().toJson().toByteArray(), "secret123".toCharArray()))
        assertPasswordRequired { BackupArchive.read(file) }
        assertPasswordWrong { BackupArchive.read(file, "wrong") }
        BackupArchive.read(file, "secret123").use { assertEquals(sampleBackup(), it.backup) }
    }

    @Test fun missingIndexedFilesCountAsFailures() {
        val url = "https://example.com/card.png"
        val extras = """{"fonts":["custom-font"],"images":[{"url":"$url","fileName":"${fileNameFor(url)}"}]}"""
        val file = zipOf(listOf("backup.json" to sampleBackup().toJson().toByteArray(), "extras.json" to extras.toByteArray()))
        BackupArchive.read(file).use { assertEquals(2, it.attachmentFailures) }
    }

    @Test fun failedReadDeletesStagedFiles() {
        val file = zipOf(listOf("fonts/custom-font" to byteArrayOf(1), "backup.json" to byteArrayOf(0)))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { BackupArchive.read(file) }
        assertEquals(listOf(file), folder.root.listFiles()!!.toList())
    }

    @Test fun corruptBytesAreRejectedAsInvalidFile() {
        val garbage = ByteArray(128) { (it * 7).toByte() }
        try {
            BackupArchive.read(input(garbage))
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun legacyJsonBackupStillReads() {
        val backup = sampleBackup()
        val payload = BackupArchive.read(input(backup.toJson().toByteArray(Charsets.UTF_8)))
        assertEquals(backup, payload.backup)
        assertEquals(null, payload.extras)
        val withBom = BackupArchive.read(input("\uFEFF".toByteArray(Charsets.UTF_8) + backup.toJson().toByteArray(Charsets.UTF_8)))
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
        val zip = zipOf(
            listOf(
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "extras.json" to extras.toByteArray(Charsets.UTF_8),
                "images/$fileName" to imageBytes,
                "fonts/custom-font" to fontBytes,
            ),
        )
        val payload = BackupArchive.read(zip, null)
        assertEquals(backup, payload.backup)
        assertTrue(payload.extras?.appLock?.enabled == true)
        assertEquals(0, payload.extras?.appLock?.pinLength)
        assertArrayEquals(imageBytes, payload.images.getValue(imageUrl).readBytes())
        assertArrayEquals(fontBytes, payload.fonts.getValue("custom-font").readBytes())
        payload.close()
    }

    @Test fun unknownFontAndUnsafeImageNamesAreIgnored() {
        val backup = sampleBackup()
        val extras = """{"images":[{"url":"https://example.com/a","fileName":"../evil"}],"fonts":["passwd"]}"""
        val zip = zipOf(
            listOf(
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "extras.json" to extras.toByteArray(Charsets.UTF_8),
            ),
        )
        BackupArchive.read(zip, null).use { payload ->
            assertTrue(payload.extras?.images?.isEmpty() == true)
            assertTrue(payload.extras?.fonts?.isEmpty() == true)
            assertTrue(payload.images.isEmpty())
            assertTrue(payload.fonts.isEmpty())
            assertEquals(2, payload.attachmentFailures)
        }
    }

    @Test fun duplicateIndexedFilesDoNotProduceNegativeFailures() {
        val backup = sampleBackup()
        val imageUrl = "https://example.com/card.png"
        val fileName = fileNameFor(imageUrl)
        val imageBytes = ByteArray(128) { it.toByte() }
        val fontBytes = ByteArray(64) { (it + 1).toByte() }
        val extras = """
            {"images":[{"url":"$imageUrl","fileName":"$fileName"},{"url":"$imageUrl","fileName":"$fileName"}],
             "fonts":["custom-font","custom-font"]}
        """.trimIndent()
        val zip = zipOf(
            listOf(
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "extras.json" to extras.toByteArray(Charsets.UTF_8),
                "images/$fileName" to imageBytes,
                "fonts/custom-font" to fontBytes,
            ),
        )
        BackupArchive.read(zip, null).use { payload ->
            assertEquals(0, payload.attachmentFailures)
            assertEquals(1, payload.images.size)
            assertEquals(1, payload.fonts.size)
        }
    }

    @Test fun automaticBackupOptionsExcludeCustomFontsAndAppLock() {
        val auto = BackupOptions.AUTOMATIC
        assertTrue(auto.cardImages)
        assertFalse(auto.appLock)
        assertTrue(auto.webDavConfig)
        assertTrue(auto.accountReadConfig)
        assertFalse(auto.customFonts)
    }

    @Test fun zipWithOnlyBackupJsonIsValid() {
        val backup = sampleBackup()
        val zip = zipOf(
            listOf("backup.json" to backup.toJson().toByteArray(Charsets.UTF_8)),
        )
        assertEquals(backup, BackupArchive.read(zip, null).backup)
    }

    @Test fun unknownEntriesBeforeCoreJsonAreSkipped() {
        val backup = sampleBackup()
        val zip = zipOf(
            listOf(
                "notes.txt" to ByteArray(4096) { 7 },
                "backup.json" to backup.toJson().toByteArray(Charsets.UTF_8),
                "future/data.bin" to ByteArray(2048) { 3 },
            ),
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

    @Test fun quickSyncFindsCloudConflictEvenWhenKnownFileSortsFirst() {
        val known = WebDavBackup("z-known", 1_000_000L, 1, "/known")
        val tied = WebDavBackup("a-other", 1_000_000L, 1, "/other")
        assertEquals(QuickSyncDecision.UpToDate, decideQuickSync(listOf(known, tied), 1_000_000L, 1_000_000L, known.name))
        val newer = WebDavBackup("a-other", 1_000_001L, 1, "/other")
        assertEquals(QuickSyncDecision.UseCloud(newer), decideQuickSync(listOf(known, newer), 1_000_000L, 1_000_000L, known.name))
        assertEquals(CloudConflictReason.DIVERGED, cloudConflictReason(newer, listOf(known, newer), known.name, 1_000_000L, 1_000_000L))
    }

    @Test fun quickSyncIgnoresDivergenceWhenLocalChangeIsNewerThanCloud() {
        val known = WebDavBackup("known", 1_000_000L, 1, "/known")
        val other = WebDavBackup("other", 1_010_000L, 1, "/other")
        assertEquals(
            QuickSyncDecision.UploadLocal,
            decideQuickSync(listOf(known, other), localChangedAt = 1_010_500L, lastBackupAt = 1_000_000L, knownRemoteName = known.name),
        )
        assertEquals(
            QuickSyncDecision.UploadLocal,
            decideQuickSync(listOf(other), localChangedAt = 1_010_200L, lastBackupAt = 1_000_000L, knownRemoteName = "missing"),
        )
        assertEquals(
            QuickSyncDecision.UploadLocal,
            decideQuickSync(listOf(other), localChangedAt = 1_011_000L, lastBackupAt = 0L, knownRemoteName = ""),
        )
    }

    @Test fun quickSyncDoesNotCallMissingOrStaleTimesNewer() {
        val known = WebDavBackup("known", 1_000_000L, 1, "/known")
        val missing = WebDavBackup("missing", 0L, 1, "/missing")
        val recent = WebDavBackup("recent", 1_000_100L, 1, "/recent")
        assertEquals(QuickSyncDecision.UseCloud(missing), decideQuickSync(listOf(known, missing), 1_000_000L, 1_000_000L, known.name))
        assertEquals(CloudConflictReason.UNKNOWN, cloudConflictReason(missing, listOf(known, missing), known.name, 1_000_000L, 1_000_000L))
        assertEquals(CloudConflictReason.DIVERGED, cloudConflictReason(recent, listOf(known, recent), known.name, 1_000_000L, 1_000_000L))
        assertEquals(CloudConflictReason.DIVERGED, cloudConflictReason(recent, listOf(recent), "known", 1_000_000L, 1_000_000L))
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
