package com.kelsuita.starswish.data

/**
 * Free-form labels a wish can carry. Tags are typed by the user, live on the wish itself (there is
 * no separate tag registry), and every list is derived from the wishes that use them, so deleting
 * the last wish with a tag also removes the tag.
 *
 * Normalization happens in one place — [SavingsStore.saveGoal] and the wish editor both call
 * [normalize] — so storage, backups and the filter chips always agree on what a valid tag is.
 */
object GoalTags {
    /** One wish keeps at most this many tags; more would not fit on its card. */
    const val MAX_COUNT = 5

    /** Tags are short labels, not sentences. */
    const val MAX_LENGTH = 12

    /**
     * Trims each tag, collapses inner whitespace, drops blanks, caps the length, removes
     * duplicates (keeping the first spelling) and keeps at most [MAX_COUNT] tags in order.
     */
    fun normalize(tags: List<String>): List<String> = tags.mapNotNull { raw ->
        // Tags can arrive from a backup or an older build, so never trust them to be well formed.
        val trimmed = raw.trim().replace(Whitespace, " ")
        trimmed.takeIf { it.isNotEmpty() }?.take(MAX_LENGTH)
    }.distinct().take(MAX_COUNT)

    /** Every tag currently in use, in collation order, without duplicates. */
    fun all(goals: List<SavingGoal>, comparator: Comparator<String>? = null): List<String> {
        val used = goals.flatMap { it.tags }.distinct()
        return if (comparator == null) used.sorted() else used.sortedWith(comparator)
    }

    /** `null` or a blank tag means "all wishes". */
    fun matches(goal: SavingGoal, tag: String?): Boolean =
        tag.isNullOrBlank() || goal.tags.any { it.equals(tag, ignoreCase = true) }

    private val Whitespace = Regex("\\s+")
}
