package com.kelsuita.starswish.data

/**
 * Free-form labels an account can carry. Accounts and wishes keep independent tag pools: an account
 * tag never appears in a wish's suggestions and vice versa. The formatting rules and limits are
 * shared with [GoalTags] so both editors behave identically, while [all] and [matches] operate on
 * accounts only.
 *
 * Like wishes, every list is derived from the accounts that use the tags, so deleting the last
 * account with a tag also removes the tag.
 */
object AccountTags {
    const val MAX_COUNT = GoalTags.MAX_COUNT
    const val MAX_LENGTH = GoalTags.MAX_LENGTH

    /** Shares the canonical tag normalizer with wishes: trimmed, de-duplicated and capped. */
    fun normalize(tags: List<String>): List<String> = GoalTags.normalize(tags)

    /** Every tag currently in use across accounts, in collation order, without duplicates. */
    fun all(accounts: List<BankAccount>, comparator: Comparator<String>? = null): List<String> {
        val used = accounts.flatMap { it.tags }.distinct()
        return if (comparator == null) used.sorted() else used.sortedWith(comparator)
    }

    /** `null` or a blank tag means "all accounts". */
    fun matches(account: BankAccount, tag: String?): Boolean =
        tag.isNullOrBlank() || account.tags.any { it.equals(tag, ignoreCase = true) }
}