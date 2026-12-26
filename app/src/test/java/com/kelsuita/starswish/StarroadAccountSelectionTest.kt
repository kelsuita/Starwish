package com.kelsuita.starswish

import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.BackupData
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.sync.LedgerReaderApp
import com.kelsuita.starswish.sync.SnapshotAccountBalance
import com.kelsuita.starswish.sync.StarroadAccountBalance
import com.kelsuita.starswish.sync.StarroadAccountSelection
import com.kelsuita.starswish.sync.StarroadBalanceReader
import com.kelsuita.starswish.sync.WebDavAccountSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarroadAccountSelectionTest {

    private fun remote(
        id: Long,
        name: String,
        cents: Long,
        currency: String = "CNY",
        isInclude: Boolean = true,
        isHidden: Boolean = false,
    ) = StarroadAccountBalance(
        id = id,
        name = name,
        type = 1,
        currencyCode = currency,
        balanceCents = cents,
        isInclude = isInclude,
        isHidden = isHidden,
        updatedAtMs = 1_000L,
    )

    @Test
    fun `hidden accounts sort to bottom while non-included accounts sort normally`() {
        val options = StarroadAccountSelection.options(
            remoteAccounts = listOf(
                remote(1, "AlphaHidden", 100, isHidden = true),
                remote(2, "CharlieNormal", 200, isInclude = true, isHidden = false),
                remote(3, "BravoExcluded", 300, isInclude = false, isHidden = false),
                remote(4, "BetaHiddenExcluded", 400, isInclude = false, isHidden = true),
            ),
            localAccounts = emptyList(),
        )
        assertEquals(
            listOf("BravoExcluded", "CharlieNormal", "AlphaHidden", "BetaHiddenExcluded"),
            options.map { it.name },
        )
        assertFalse(options[0].isInclude)
        assertFalse(options[0].isHidden)
        assertTrue(options[2].isHidden)
        assertTrue(options[3].isHidden)
        assertFalse(options[3].isInclude)
    }

    @Test
    fun `xiaoxing webdav picker also places hidden accounts at bottom and preserves flags`() {
        val options = WebDavAccountSelection.options(
            balances = listOf(
                SnapshotAccountBalance(1, "AlphaHidden", "CNY", 100, deleted = false, isInclude = true, isHidden = true),
                SnapshotAccountBalance(2, "CharlieNormal", "CNY", 200, deleted = false, isInclude = true, isHidden = false),
                SnapshotAccountBalance(3, "BravoExcluded", "CNY", 300, deleted = false, isInclude = false, isHidden = false),
            ),
            localAccounts = emptyList(),
        )
        assertEquals(listOf("BravoExcluded", "CharlieNormal", "AlphaHidden"), options.map { it.name })
        assertFalse(options[0].isInclude)
        assertFalse(options[0].isHidden)
        assertTrue(options[2].isHidden)
    }

    @Test
    fun `selection plan updates existing accounts and creates new ones with starroad source`() {
        val local = listOf(BankAccount("a1", "Cash", 500, 1))
        val options = StarroadAccountSelection.options(
            remoteAccounts = listOf(
                remote(1, "Cash", 900),
                remote(2, "Savings", 9169, isHidden = true),
            ),
            localAccounts = local,
        )
        assertEquals(setOf(1L), StarroadAccountSelection.defaultSelection(options))

        val plan = StarroadAccountSelection.planFromSelection(options, setOf(1L, 2L), local)
        assertEquals(1, plan.changes.size)
        assertEquals(900L, plan.changes.single().after)
        assertEquals(1, plan.additions.size)
        assertEquals("Savings", plan.additions.single().name)

        val updated = plan.updatedAccounts(local, now = 2_000L, sourceKey = StarroadBalanceReader.SOURCE_KEY)
        assertEquals(2, updated.size)
        assertEquals(StarroadBalanceReader.SOURCE_KEY, updated[0].source)
        assertEquals(900L, updated[0].balance)
        assertEquals(StarroadBalanceReader.SOURCE_KEY, updated[1].source)
        assertEquals(9169L, updated[1].balance)
    }

    @Test
    fun `planForTargets matches hidden remote accounts when already linked locally`() {
        val local = listOf(BankAccount("a1", "SecretStash", 100, 1))
        val plan = StarroadAccountSelection.planForTargets(
            remoteAccounts = listOf(remote(1, "SecretStash", 2500, isHidden = true, isInclude = false)),
            localAccounts = local,
            targetAccountIds = listOf("a1"),
        )
        assertEquals(1, plan.changes.size)
        assertEquals(2500L, plan.changes.single().after)
        assertTrue(plan.additions.isEmpty())
    }

    @Test
    fun `backup json preserves starroad reader app and auto sync toggle`() {
        val original = BackupData(
            version = 2,
            exportedAt = 1234L,
            accounts = emptyList(),
            goals = emptyList(),
            appearance = Appearance(),
            ledgerReaderApp = LedgerReaderApp.STARROAD.id,
            starroadAutoSync = true,
        )
        val restored = BackupData.fromJson(original.toJson())
        assertEquals("starroad", restored.ledgerReaderApp)
        assertEquals(true, restored.starroadAutoSync)

        val legacyJson = """{"format":"starswish-backup","version":2,"exportedAt":1234,"accounts":[],"goals":[],"appearance":{}}"""
        val legacy = BackupData.fromJson(legacyJson)
        assertNull(legacy.starroadAutoSync)
    }
}
