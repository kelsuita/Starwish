package com.kelsuita.starswish

import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.ui.hidesUnfundedSummary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardVisibilityTest {
    @Test fun onlyTargetlessWishesWithoutAccountsHideTheSummary() {
        assertTrue(SavingGoal("goal", "no plan", 0L, emptySet()).hidesUnfundedSummary())
        assertFalse(SavingGoal("goal", "has account", 0L, setOf("bank")).hidesUnfundedSummary())
        assertFalse(SavingGoal("goal", "has target", 100L, emptySet()).hidesUnfundedSummary())
        assertFalse(SavingGoal("goal", "has both", 100L, setOf("bank")).hidesUnfundedSummary())
    }
}
