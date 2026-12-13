package com.kelsuita.starswish

import com.kelsuita.starswish.data.AccountTags
import com.kelsuita.starswish.data.BankAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTagsTest {
    private fun account(id: String, tags: List<String>) = BankAccount(
        id = id,
        name = id,
        balance = 0L,
        updatedAt = 0L,
        tags = tags,
    )

    @Test
    fun `normalize shares the wish rules`() {
        assertEquals(listOf("日常", "储蓄"), AccountTags.normalize(listOf("  日常 ", "", "储蓄", "   ")))
        assertEquals(listOf("a b"), AccountTags.normalize(listOf("a   b")))
        assertEquals(listOf("x".repeat(AccountTags.MAX_LENGTH)), AccountTags.normalize(listOf("x".repeat(40))))
        val many = (1..10).map { "tag$it" }
        assertEquals(many.take(AccountTags.MAX_COUNT), AccountTags.normalize(many))
    }

    @Test
    fun `all collects tags across accounts without duplicates`() {
        val accounts = listOf(
            account("a", listOf("daily", "saving")),
            account("b", listOf("saving", "travel")),
            account("c", emptyList()),
        )
        assertEquals(listOf("daily", "saving", "travel"), AccountTags.all(accounts))
        assertEquals(listOf("travel", "saving", "daily"), AccountTags.all(accounts, Comparator { a, b -> b.compareTo(a) }))
    }

    @Test
    fun `matches treats null and blank as everything and ignores case`() {
        val acct = account("a", listOf("Travel"))
        assertTrue(AccountTags.matches(acct, null))
        assertTrue(AccountTags.matches(acct, "  "))
        assertTrue(AccountTags.matches(acct, "travel"))
        assertTrue(AccountTags.matches(acct, "Travel"))
        assertFalse(AccountTags.matches(acct, "日常"))
    }
}