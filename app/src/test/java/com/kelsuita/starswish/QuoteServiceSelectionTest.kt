package com.kelsuita.starswish

import com.kelsuita.starswish.data.QuoteService
import com.kelsuita.starswish.data.QuoteServiceSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuoteServiceSelectionTest {
    @Test fun allServicesIsTheDefault() {
        val selection = QuoteServiceSelection()
        assertTrue(selection.all)
        assertEquals(QuoteService.entries, selection.services())
        QuoteService.entries.forEach { assertTrue(selection.isSelected(it)) }
    }

    @Test fun aSubsetOnlyFetchesItsOwnServices() {
        val selection = QuoteServiceSelection(
            all = false,
            selected = setOf(QuoteService.ICIBA_DAILY, QuoteService.BEHIND_THE_QUOTES),
        )
        assertEquals(
            listOf(QuoteService.ICIBA_DAILY, QuoteService.BEHIND_THE_QUOTES),
            selection.services(),
        )
        assertTrue(selection.isSelected(QuoteService.ICIBA_DAILY))
        assertFalse(selection.isSelected(QuoteService.HITOKOTO))
    }

    @Test fun uncheckingFromAllKeepsTheOtherServices() {
        val selection = QuoteServiceSelection().toggled(QuoteService.INBOX_CARD)
        assertFalse(selection.all)
        assertEquals(QuoteService.entries.toSet() - QuoteService.INBOX_CARD, selection.selected)
    }

    @Test fun togglingAddsAndRemoves() {
        val two = QuoteServiceSelection(all = false, selected = setOf(QuoteService.HITOKOTO))
            .toggled(QuoteService.ICIBA_DAILY)
        assertEquals(
            setOf(QuoteService.HITOKOTO, QuoteService.ICIBA_DAILY),
            two.selected,
        )
        assertEquals(
            setOf(QuoteService.HITOKOTO),
            two.toggled(QuoteService.ICIBA_DAILY).selected,
        )
    }

    @Test fun selectingEveryServiceTurnsOnAll() {
        val three = QuoteServiceSelection(
            all = false,
            selected = QuoteService.entries.toSet() - QuoteService.BEHIND_THE_QUOTES,
        )
        val all = three.toggled(QuoteService.BEHIND_THE_QUOTES)
        assertTrue(all.all)
        assertEquals(emptySet<QuoteService>(), all.selected)
        assertEquals(QuoteService.entries, all.services())
    }

    @Test fun allFourStoredConcretelyNormalizeToAll() {
        assertEquals(
            QuoteServiceSelection(),
            QuoteServiceSelection(all = false, selected = QuoteService.entries.toSet()).normalized(),
        )
    }

    @Test fun tappingAllAgainLeavesOnlyTheFirstService() {
        val first = QuoteServiceSelection().toggledAll()
        assertFalse(first.all)
        assertEquals(setOf(QuoteService.entries.first()), first.selected)
        assertEquals(listOf(QuoteService.entries.first()), first.services())
    }

    @Test fun tappingAllFromASubsetSelectsEveryService() {
        val subset = QuoteServiceSelection(
            all = false,
            selected = setOf(QuoteService.ICIBA_DAILY),
        )
        val all = subset.toggledAll()
        assertTrue(all.all)
        assertEquals(QuoteService.entries, all.services())
    }

    @Test fun theLastServiceCannotBeRemoved() {
        val only = QuoteServiceSelection(all = false, selected = setOf(QuoteService.HITOKOTO))
        assertEquals(only, only.toggled(QuoteService.HITOKOTO))
    }

    @Test fun anEmptySelectionNormalizesToHitokoto() {
        val empty = QuoteServiceSelection(all = false, selected = emptySet())
        assertFalse(empty.isValid)
        assertEquals(
            QuoteServiceSelection(all = false, selected = setOf(QuoteService.HITOKOTO)),
            empty.normalized(),
        )
    }

    @Test fun shuffledServicesKeepsEverySelectedService() {
        val selection = QuoteServiceSelection(
            all = false,
            selected = setOf(QuoteService.HITOKOTO, QuoteService.BEHIND_THE_QUOTES),
        )
        assertEquals(
            selection.services().toSet(),
            selection.shuffledServices(Random(7)).toSet(),
        )
    }
}