package com.kelsuita.starswish

import com.kelsuita.starswish.data.GoalTags
import com.kelsuita.starswish.data.SavingGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTagsTest {
    private fun goal(id: String, tags: List<String>) = SavingGoal(
        id = id,
        title = id,
        target = 0L,
        accountIds = emptySet(),
        tags = tags,
    )

    @Test
    fun `normalize trims collapses blanks and caps length`() {
        assertEquals(listOf("旅行", "相机"), GoalTags.normalize(listOf("  旅行 ", "", "相机", "   ")))
        assertEquals(listOf("a b"), GoalTags.normalize(listOf("a   b")))
        assertEquals(listOf("x".repeat(GoalTags.MAX_LENGTH)), GoalTags.normalize(listOf("x".repeat(40))))
    }

    @Test
    fun `normalize keeps first spelling of duplicates and limits the count`() {
        assertEquals(listOf("旅行", "相机"), GoalTags.normalize(listOf("旅行", "相机", "旅行")))
        val many = (1..10).map { "tag$it" }
        assertEquals(GoalTags.MAX_COUNT, GoalTags.normalize(many).size)
        assertEquals(many.take(GoalTags.MAX_COUNT), GoalTags.normalize(many))
    }

    @Test
    fun `all collects tags across wishes without duplicates`() {
        val goals = listOf(
            goal("a", listOf("trip", "camera")),
            goal("b", listOf("camera", "saving")),
            goal("c", emptyList()),
        )
        assertEquals(listOf("camera", "saving", "trip"), GoalTags.all(goals))
        assertEquals(listOf("trip", "saving", "camera"), GoalTags.all(goals, Comparator { a, b -> b.compareTo(a) }))
    }

    @Test
    fun `matches treats null and blank as everything and ignores case`() {
        val wish = goal("a", listOf("Travel"))
        assertTrue(GoalTags.matches(wish, null))
        assertTrue(GoalTags.matches(wish, "  "))
        assertTrue(GoalTags.matches(wish, "travel"))
        assertTrue(GoalTags.matches(wish, "Travel"))
        assertFalse(GoalTags.matches(wish, "相机"))
    }
}
