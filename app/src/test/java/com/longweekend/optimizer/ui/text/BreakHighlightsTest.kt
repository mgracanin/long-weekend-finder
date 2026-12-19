package com.longweekend.optimizer.ui.text

import com.longweekend.optimizer.model.Opportunity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class BreakHighlightsTest {
    private val first = LocalDate.of(2027, 1, 1)
    private val longest = Opportunity("long", 11, 5, 2, first, first.plusDays(10), emptyList())
    private val shorter = longest.copy(id = "short", totalDays = 10, leaveDays = 4, endDate = first.plusDays(9))

    @Test
    fun comparisonsAreIndependentOfSortAndBookmarkState() {
        for (results in listOf(listOf(longest, shorter), listOf(shorter, longest))) {
            val highlights = BreakHighlights(results)
            assertEquals(11, highlights.longest)
            assertEquals(2.5, highlights.bestRatio!!, 0.001)
            assertTrue(highlights.savesOneDay(shorter.copy(isSaved = true)))
            assertTrue(highlights.savesOneDay(shorter.copy(startDate = first.plusDays(1), endDate = longest.endDate)))
        }
    }

    @Test
    fun unrelatedDatesAndEqualLeaveCostsAreNotSavings() {
        val highlights = BreakHighlights(listOf(longest))
        assertFalse(highlights.savesOneDay(shorter.copy(startDate = first.plusMonths(2),
            endDate = shorter.endDate.plusMonths(2))))
        assertFalse(highlights.savesOneDay(shorter.copy(leaveDays = 5)))
        assertFalse(BreakHighlights(emptyList()).savesOneDay(shorter))
    }
}
