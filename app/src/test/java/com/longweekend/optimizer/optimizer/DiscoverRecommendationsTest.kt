package com.longweekend.optimizer.optimizer

import com.longweekend.optimizer.model.Opportunity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoverRecommendationsTest {
    private fun guidedPicks(options: List<Opportunity>) = discoverRecommendations(options).guided

    private fun plan(date: String, days: Int, leave: Int): Opportunity {
        val start = LocalDate.parse(date)
        return Opportunity(date, days, leave, 1, start, start.plusDays(days - 1L), emptyList())
    }

    private val christmas = plan("2026-12-24", 11, 5)
    private val newYear = plan("2026-12-31", 4, 1)
    private val summer = plan("2026-08-01", 9, 4)
    private val june = plan("2026-06-04", 4, 1)

    @Test fun cheaperOverlappingNewYearSurvivesButShiftedDatesDoNot() {
        val shifted = plan("2026-12-25", 10, 5)
        val picks = guidedPicks(listOf(shifted, christmas, newYear))
        assertEquals(listOf(GuidedPick(christmas, PickReason.LONGEST),
            GuidedPick(newYear, PickReason.VALUE)), picks)
    }

    @Test fun stableAcrossSortAndBookmarkChanges() {
        val spring = plan("2026-04-04", 5, 2)
        val choices = listOf(christmas, summer, spring, june)
        val expected = listOf(christmas, june, summer, spring)
        assertEquals(expected, guidedPicks(choices.reversed()).map { it.plan })
        val saved = guidedPicks(choices.map { it.copy(isSaved = true) })
        assertEquals(expected.map { it.copy(isSaved = true) }, saved.map { it.plan })
        assertEquals(PickReason.entries.toList(), saved.map { it.reason })
    }

    @Test fun emptyAndSingleResultsNeedNoPaging() {
        assertEquals(emptyList<GuidedPick>(), guidedPicks(emptyList()))
        assertEquals(listOf(GuidedPick(june, PickReason.LONGEST)), guidedPicks(listOf(june)))
    }

    @Test fun moreIdeasRejectsOverlapsAndKeepsTheThreeMostEfficientPeriods() {
        val spring = plan("2026-04-04", 5, 2)
        val autumn = plan("2026-11-18", 5, 3)
        val picks = discoverRecommendations(listOf(summer, christmas, newYear, june, spring, autumn))
        assertEquals(listOf(june, spring, summer), picks.moreIdeas)
        assertEquals(6, picks.total)
        val marked = picks.withBookmarks { it.id == summer.id }
        assertEquals(summer.copy(isSaved = true), marked.moreIdeas.last())
        assertEquals(marked.moreIdeas.last(), marked.guided.single { it.reason == PickReason.SUMMER }.plan)
        assertEquals(picks, marked.withBookmarks { false })
    }

    @Test fun tiesPreferLessLeaveThenEarlierDates() {
        val later = plan("2026-12-30", 4, 1)
        val costly = plan("2026-04-10", 4, 2)
        assertEquals(june, guidedPicks(listOf(later, costly, june)).first().plan)
    }
}
