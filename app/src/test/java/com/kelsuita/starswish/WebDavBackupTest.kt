package com.kelsuita.starswish

import com.kelsuita.starswish.sync.CloudConflictReason
import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.WebDavBackupCrypto
import com.kelsuita.starswish.sync.WebDavBackupRemote
import com.kelsuita.starswish.sync.cloudConflictReason
import com.kelsuita.starswish.sync.decideQuickSync
import com.kelsuita.starswish.sync.webDavBackupFilesToDelete
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class WebDavBackupTest {
    @Test fun editOneMillisecondAfterSnapshotIsNotLost() {
        val file = WebDavBackup("a", 999999, 1, "a")
        assertEquals(com.kelsuita.starswish.sync.QuickSyncDecision.UploadLocal,
            com.kelsuita.starswish.sync.decideQuickSync(listOf(file), 101, 100, "a"))
    }

    @Test fun unknownTimeAndDivergentCloudRequireConfirmation() {
        val undated = WebDavBackup("b", 0L, 1, "b")
        assertEquals(
            com.kelsuita.starswish.sync.QuickSyncDecision.UseCloud(undated),
            decideQuickSync(listOf(undated), 20000, 100, "a"),
        )
        val dated = WebDavBackup("b", 200L, 1, "b")
        assertEquals(
            com.kelsuita.starswish.sync.QuickSyncDecision.UseCloud(dated),
            decideQuickSync(listOf(dated), 150, 100, "a"),
        )
        assertEquals(
            com.kelsuita.starswish.sync.QuickSyncDecision.UploadLocal,
            decideQuickSync(listOf(dated), 20000, 100, "a"),
        )
    }

    @Test fun cloudConflictReasonDistinguishesNewerDivergedAndUnknown() {
        val known = WebDavBackup("known.swenc", 1_000_000L, 1, "/known")
        val genuinelyNewer = WebDavBackup("other.swenc", 1_120_000L, 1, "/other")
        assertEquals(
            CloudConflictReason.NEWER,
            cloudConflictReason(
                backup = genuinelyNewer,
                remote = listOf(known, genuinelyNewer),
                knownRemoteName = known.name,
                localChangedAt = 1_010_000L,
                lastSyncAt = 1_000_000L,
            ),
        )
        val undated = WebDavBackup("undated.swenc", 0L, 1, "/undated")
        assertEquals(
            CloudConflictReason.UNKNOWN,
            cloudConflictReason(
                backup = undated,
                remote = listOf(known, undated),
                knownRemoteName = known.name,
                localChangedAt = 1_010_000L,
                lastSyncAt = 1_000_000L,
            ),
        )
        assertEquals(
            CloudConflictReason.DIVERGED,
            cloudConflictReason(
                backup = genuinelyNewer,
                remote = listOf(genuinelyNewer),
                knownRemoteName = known.name,
                localChangedAt = 1_010_000L,
                lastSyncAt = 1_000_000L,
            ),
        )
        assertEquals(
            CloudConflictReason.DIVERGED,
            cloudConflictReason(
                backup = genuinelyNewer,
                remote = listOf(known, genuinelyNewer, undated),
                knownRemoteName = known.name,
                localChangedAt = 1_010_000L,
                lastSyncAt = 1_000_000L,
            ),
        )
    }

    @Test fun davDateAcceptsSurroundingWhitespace() {
        assertEquals(1000L, com.kelsuita.starswish.sync.davModifiedTime(" Thu, 01 Jan 1970 00:00:01 GMT "))
        assertEquals(0L, com.kelsuita.starswish.sync.davModifiedTime(null))
    }

    @Test fun retentionRequiresReliableDatesAndProtectsNewUpload() {
        val a = WebDavBackupRemote.fileName(0)
        val b = WebDavBackupRemote.fileName(0)
        assertTrue(a != b)
        val files = listOf(WebDavBackup(a, 1, 1, a), WebDavBackup(b, 2, 1, b), WebDavBackup("private.swenc", 1, 1, "x"))
        fun prune(name: String, list: List<WebDavBackup> = files) = com.kelsuita.starswish.sync.safeRetention(list, 1, name)
        assertEquals(listOf(files.first()), prune(b))
        assertTrue(prune(a).isEmpty())
        assertTrue(prune(b, files + WebDavBackup(WebDavBackupRemote.fileName(1), 0, 1, "x")).isEmpty())
    }

    @Test fun encryptedBackupRoundTrips() {
        val plain = "{\"note\":\"星愿\"}".toByteArray(StandardCharsets.UTF_8)

        val encrypted = WebDavBackupCrypto.encrypt(plain, "secret123".toCharArray())
        val decrypted = WebDavBackupCrypto.decrypt(encrypted, "secret123".toCharArray())

        assertArrayEquals(plain, decrypted)
    }

    @Test fun wrongSecretCannotDecrypt() {
        val encrypted = WebDavBackupCrypto.encrypt("hello".toByteArray(), "secret123".toCharArray())

        assertCryptoFails { WebDavBackupCrypto.decrypt(encrypted, "secret456".toCharArray()) }
    }

    @Test fun tamperedPayloadCannotDecrypt() {
        val encrypted = WebDavBackupCrypto.encrypt("hello".toByteArray(), "secret123".toCharArray())
        encrypted[encrypted.lastIndex] = (encrypted.last() + 1).toByte()

        assertCryptoFails { WebDavBackupCrypto.decrypt(encrypted, "secret123".toCharArray()) }
    }

    @Test fun shortSecretIsRejected() {
        assertCryptoFails { WebDavBackupCrypto.encrypt("hello".toByteArray(), "12345".toCharArray()) }
    }

    private fun assertCryptoFails(block: () -> Unit) {
        try {
            block()
        } catch (expected: WebDavBackupCrypto.CryptoException) {
            return
        }
        throw AssertionError("Expected CryptoException")
    }

    @Test fun retentionKeepsTheNewestThirtyFiles() {
        val backups = (1L..35L).map { day ->
            WebDavBackup("backup-$day", modified = day, length = 1, href = "/dav/backup-$day")
        }

        val deleted = webDavBackupFilesToDelete(backups)

        assertEquals(5, deleted.size)
        assertEquals((1L..5L).toSet(), deleted.map { it.modified }.toSet())
    }

    @Test fun retentionUsesTheFileNameWhenTheServerHasNoTimestamp() {
        val backups = (1L..35L).map { index ->
            val name = "backup-%03d".format(index)
            WebDavBackup(name, modified = 0, length = 1, href = "/dav/$name")
        }

        val deleted = webDavBackupFilesToDelete(backups)

        assertEquals((1L..5L).map { "backup-%03d".format(it) }.toSet(), deleted.map { it.name }.toSet())
    }

    @Test fun remoteFileNameIsSortableAndUsesTheBackupExtension() {
        val name = WebDavBackupRemote.fileName(0L)

        assertTrue(name.startsWith("starswish-backup-"))
        assertTrue(name.endsWith(WebDavBackupRemote.EXTENSION))
    }
}
