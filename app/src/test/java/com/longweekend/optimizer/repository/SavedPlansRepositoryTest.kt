package com.longweekend.optimizer.repository

import com.longweekend.optimizer.model.DayType
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.model.ChecklistItem
import com.longweekend.optimizer.model.SavedPlan
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.model.WorkWeek
import com.longweekend.optimizer.model.plannedDates
import com.longweekend.optimizer.optimizer.HolidayBridgeOptimizer
import com.longweekend.optimizer.testing.FakeSharedPreferences
import com.longweekend.optimizer.testing.holiday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.DayOfWeek

class SavedPlansRepositoryTest {

    private val prefs = FakeSharedPreferences()

    /** Christmas 2030 falls on a Wednesday, so there are several breaks around it. */
    private val opportunities: List<Opportunity> = HolidayBridgeOptimizer.generateOpportunities(
        holidays = listOf(holiday("2030-12-25"), holiday("2030-12-26")),
        year = 2030,
        leaveBudget = 3
    )

    /** A new repository over the same preferences, as after an app restart. */
    private fun repository() = SavedPlansRepository(prefs) { it.run() }

    @Test
    fun upgradeKeepsFridayCheckedWhenTheNewScheduleNeedsSundayInstead() {
        val monday = LocalDate.of(2027, 1, 4)
        val friday = monday.plusDays(4)
        val sunday = monday.plusDays(6)
        fun plan(first: DayOfWeek): Opportunity {
            val raw = HolidayBridgeOptimizer.generateOpportunities(
                listOf(holiday("2027-01-06")), 2027, 4, weekend = WorkWeek.weekend(first),
                dates = SearchDates(monday, sunday)
            ).single { it.totalDays == 7 }
            return raw.copy(id = "HR_${raw.id}", countryCode = "HR")
        }
        val old = plan(DayOfWeek.MONDAY)
        val other = plan(DayOfWeek.SUNDAY)
        val snapshot = SavedPlan(
            old.copy(id = "HR_opp_2027-01-04_2027-01-10_4", isSaved = true),
            listOf(friday, monday, monday.plusDays(1), monday.plusDays(3)).map {
                ChecklistItem(it, it.toString(), isChecked = it == friday)
            },
            savedTimestamp = 1700000000000L, planned = true
        )
        val json = createGson().toJson(listOf(snapshot))
        prefs.edit().putString(SavedPlansRepository.KEY_SAVED_PLANS, json).apply()
        val repo = repository()
        assertTrue(repo.isPlanSaved(old.id))
        assertFalse(repo.isPlanSaved(other.id))
        assertEquals(snapshot.copy(opportunity = old.copy(isSaved = true)), repo.savedPlans.value.single())
        assertEquals(json, prefs.getString(SavedPlansRepository.KEY_SAVED_PLANS, null))
        assertTrue(repo.toggleSavePlan(other))
        val tuesday = monday.plusDays(1)
        repo.updateChecklistItem(old.id, tuesday, true)
        repo.updateChecklistItem(old.id, sunday, true)
        val restarted = repository()
        assertEquals(repo.savedPlans.value, restarted.savedPlans.value)
        assertEquals(2, restarted.savedPlans.value.size)
        assertFalse(restarted.savedPlans.value.first().checklistItems.single { it.date == sunday }.isChecked)
        assertEquals(listOf(friday, tuesday),
            restarted.savedPlans.value.last().checklistItems.filter { it.isChecked }.map { it.date })
        assertEquals(setOf(monday, monday.plusDays(1), monday.plusDays(3), friday),
            restarted.savedPlans.value.plannedDates(2027))
    }

    @Test
    fun upgradeSplitsNewYearLeaveAndKeepsAmbiguousSnapshotsSeparate() {
        val december = LocalDate.of(2026, 12, 31)
        val january = LocalDate.of(2027, 1, 4)
        val raw = HolidayBridgeOptimizer.generateOpportunities(
            listOf(holiday("2027-01-01")), 2026, 2, dates = SearchDates(december, january)
        ).single { it.startDate == december && it.endDate == january }
        val old = raw.copy(id = "HR_opp_2026-12-31_2027-01-04_2", countryCode = "HR", isSaved = true)
        val plan = SavedPlan(old, listOf(
            ChecklistItem(december, "Thursday"),
            ChecklistItem(january, "Monday", isChecked = true)
        ), planned = true)
        val incomplete = plan.copy(
            opportunity = old.copy(id = "US_opp_2026-12-31_2027-01-04_2", countryCode = "US"),
            checklistItems = plan.checklistItems.take(1), planned = false
        )
        val json = createGson().toJson(listOf(plan, incomplete))
        prefs.edit().putString(SavedPlansRepository.KEY_SAVED_PLANS, json).apply()
        val repo = repository()
        val id = "HR_${raw.id}"
        assertTrue(repo.isPlanSaved(id))
        repo.updateChecklistItem(id, december, true)
        val restored = repository().savedPlans.value
        assertEquals(setOf(december), restored.plannedDates(2026))
        assertEquals(setOf(january), restored.plannedDates(2027))
        assertTrue(restored.first().checklistItems.all { it.isChecked })
        assertEquals(incomplete, restored.last())
    }

    @Test
    fun queuedWritesKeepTheLatestChecklistAndUndoState() {
        val tasks = ArrayDeque<Runnable>()
        val repo = SavedPlansRepository(prefs, writer = { tasks.addLast(it) })
        val opp = opportunities.first()
        repo.toggleSavePlan(opp)
        repo.setPlanned(opp.id, true)
        repo.updateChecklistItem(opp.id, opp.days.first { it.type == DayType.ANNUAL_LEAVE }.date, true)
        val snapshot = repo.savedPlans.value.single()
        repo.toggleSavePlan(opp)
        repo.restore(snapshot)
        assertTrue(repository().savedPlans.value.isEmpty())
        assertEquals(snapshot, repo.savedPlans.value.single())
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
        assertEquals(snapshot, repository().savedPlans.value.single())
    }

    @Test
    fun savedPlansAndTheirTicksSurviveARestart() {
        val opportunity = opportunities.first { it.leaveDays >= 2 }

        val repository = repository()
        val dates = opportunity.days.filter { it.type == DayType.ANNUAL_LEAVE }.map { it.date }
        assertTrue(repository.toggleSavePlan(opportunity, checkedDates = setOf(dates.first())))
        assertTrue(repository.isPlanSaved(opportunity.id))
        repository.updateChecklistItem(opportunity.id, date = dates[1], isChecked = true)

        val restored = repository().savedPlans.value.single()
        assertEquals(opportunity.copy(isSaved = true), restored.opportunity)
        assertEquals(
            listOf(true, true) + List(restored.checklistItems.size - 2) { false },
            restored.checklistItems.map { it.isChecked }
        )

        assertFalse("a second tap removes it", repository.toggleSavePlan(opportunity))
        assertFalse(repository.isPlanSaved(opportunity.id))
        assertTrue(repository().savedPlans.value.isEmpty())
    }

    @Test
    fun undoRestoresPlannedStateAndChecklistWithoutDuplicatingThePlan() {
        val repo = repository()
        val opp = opportunities.first()
        repo.toggleSavePlan(opp, setOf(opp.days.first { it.type == DayType.ANNUAL_LEAVE }.date))
        repo.setPlanned(opp.id, true)
        val snapshot = repo.savedPlans.value.single()
        repo.toggleSavePlan(opp)
        repo.restore(snapshot)
        repo.restore(snapshot)
        assertEquals(snapshot, repository().savedPlans.value.single())
    }

    @Test
    fun planningIsExplicitAndSurvivesRestart() {
        val opp = opportunities.first()
        val repo = repository()
        repo.toggleSavePlan(opp)
        assertFalse(repository().savedPlans.value.single().planned)
        repo.setPlanned(opp.id, true)
        assertTrue(repository().savedPlans.value.single().planned)
        repo.setPlanned(opp.id, false)
        assertFalse(repository().savedPlans.value.single().planned)
    }

    @Test
    fun checklistHasOneItemPerLeaveDay() {
        val opportunity = opportunities.first { it.leaveDays >= 2 }

        val plan = repository().apply { toggleSavePlan(opportunity) }.savedPlans.value.single()

        assertEquals(
            opportunity.days.filter { it.type == DayType.ANNUAL_LEAVE }.map { it.date },
            plan.checklistItems.map { it.date }
        )
        assertEquals(opportunity.leaveDays, plan.checklistItems.size)
        assertTrue(plan.checklistItems.none { it.isChecked })
    }

    @Test
    fun newestPlanComesFirstAndRemovingOneKeepsTheRest() {
        val (first, second, third) = opportunities.take(3)
        val repository = repository()
        repository.toggleSavePlan(first)
        repository.toggleSavePlan(second)
        repository.toggleSavePlan(third)
        assertEquals(listOf(third.id, second.id, first.id), repository.savedPlans.value.map { it.opportunity.id })

        repository.toggleSavePlan(second)
        assertEquals(listOf(third.id, first.id), repository().savedPlans.value.map { it.opportunity.id })
    }

    @Test
    fun ticksForUnknownPlansOrDaysChangeNothing() {
        val opportunity = opportunities.first()
        val repository = repository()
        repository.toggleSavePlan(opportunity)
        val before = repository.savedPlans.value

        val leave = opportunity.days.first { it.type == DayType.ANNUAL_LEAVE }.date
        repository.updateChecklistItem("no-such-plan", date = leave, isChecked = true)
        repository.updateChecklistItem(opportunity.id, date = opportunity.endDate.plusDays(1), isChecked = true)
        repository.updateChecklistItem(opportunity.id, date = opportunity.startDate.minusDays(1), isChecked = true)

        assertEquals(before, repository.savedPlans.value)
    }

    @Test
    fun plansSavedByEarlierVersionsAreStillFound() {
        // As 1.3.x stored them, under the same key; this plan predates the country fields
        prefs.edit().putString(
            SavedPlansRepository.KEY_SAVED_PLANS,
            """
            [{"opportunity":{"id":"2030-12-24_2030-12-29","totalDays":6,"leaveDays":2,"publicHolidaysCount":2,
              "startDate":"2030-12-24","endDate":"2030-12-29",
              "days":[{"date":"2030-12-24","type":"ANNUAL_LEAVE"},{"date":"2030-12-25","type":"PUBLIC_HOLIDAY","holidayName":"Christmas Day"}],
              "isSaved":true},
              "checklistItems":[{"date":"2030-12-24","title":"Tuesday, 24 December 2030","subtitle":"Full Day • 8 hrs","isChecked":true}],
              "savedTimestamp":1700000000000}]
            """.trimIndent()
        ).apply()

        val plan = repository().savedPlans.value.single()
        assertEquals("2030-12-24_2030-12-29", plan.opportunity.id)
        assertEquals(LocalDate.of(2030, 12, 29), plan.opportunity.endDate)
        assertEquals(null, plan.opportunity.countryCode)
        assertTrue(plan.checklistItems.single().isChecked)
    }

    @Test
    fun damagedDataStartsWithNoPlans() {
        prefs.edit().putString(SavedPlansRepository.KEY_SAVED_PLANS, "{not json").apply()

        val repository = repository()
        assertTrue(repository.savedPlans.value.isEmpty())

        // And saving works again afterwards
        repository.toggleSavePlan(opportunities.first())
        assertEquals(1, repository().savedPlans.value.size)
    }
}
