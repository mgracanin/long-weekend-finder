package com.longweekend.optimizer.ui.screens.holidays

import com.longweekend.optimizer.model.DayStripItem
import com.longweekend.optimizer.model.DayType
import com.longweekend.optimizer.model.Opportunity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayAgendaTest {
    private val first = LocalDate.of(2027, 1, 1)
    private val sixth = first.plusDays(5)
    private val days = (0L..5L).map { offset ->
        val type = when (offset) {
            0L, 5L -> DayType.PUBLIC_HOLIDAY
            1L, 2L -> DayType.WEEKEND
            else -> DayType.ANNUAL_LEAVE
        }
        DayStripItem(first.plusDays(offset), type)
    }
    private val both = Opportunity("both", 6, 2, 2, first, sixth, days, countryCode = "HR")
    private val short = Opportunity("short", 4, 1, 1, first, first.plusDays(3), days.take(4), countryCode = "HR")

    @Test
    fun agendaShowsOnlyMatchingHolidaysAndRanksEfficientBreaksFirst() {
        val result = holidayPlans(listOf(both, short), "HR", 2027)
        assertEquals(setOf(first, sixth), result.keys)
        assertEquals(listOf(short, both), result[first])
        assertEquals(listOf(both), result[sixth])
    }

    @Test
    fun staleResultsCannotLeakIntoAnotherCountryOrYear() {
        assertTrue(holidayPlans(listOf(both), "US", 2027).isEmpty())
        assertTrue(holidayPlans(listOf(both), "HR", 2028).isEmpty())
    }

    @Test
    fun newYearsBreakOnlyAppearsInItsStartingYear() {
        val december = both.copy(startDate = first.minusDays(7), endDate = first,
            days = listOf(DayStripItem(first.minusDays(7), DayType.PUBLIC_HOLIDAY), days.first()))
        assertEquals(setOf(first.minusDays(7)), holidayPlans(listOf(december), "HR", 2026).keys)
        assertTrue(holidayPlans(listOf(december), "HR", 2027).isEmpty())
    }
}
