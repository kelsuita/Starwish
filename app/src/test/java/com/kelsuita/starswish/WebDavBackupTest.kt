package com.kelsuita.starswish

import com.kelsuita.starswish.sync.WebDavBackup
import com.kelsuita.starswish.sync.WebDavBackupCrypto
import com.kelsuita.starswish.sync.WebDavBackupRemote
import com.kelsuita.starswish.sync.webDavBackupFilesToDelete
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class WebDavBackupTest {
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
