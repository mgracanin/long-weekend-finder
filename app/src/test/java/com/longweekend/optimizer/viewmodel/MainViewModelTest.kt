package com.longweekend.optimizer.viewmodel

import com.longweekend.optimizer.model.ChecklistItem
import com.longweekend.optimizer.model.SavedPlan
import com.longweekend.optimizer.model.Country
import com.longweekend.optimizer.model.PublicHoliday
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.model.StoredHolidays
import com.longweekend.optimizer.repository.HolidayRepository
import com.longweekend.optimizer.repository.HolidayStore
import com.longweekend.optimizer.repository.SavedPlansRepository
import com.longweekend.optimizer.repository.ThemeMode
import com.longweekend.optimizer.repository.SettingsRepository
import com.longweekend.optimizer.repository.createGson
import com.longweekend.optimizer.testing.FakeHolidayApi
import com.longweekend.optimizer.testing.FakeSharedPreferences
import com.longweekend.optimizer.testing.holiday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val gson = createGson()
    private val api = FakeHolidayApi { code, year -> croatianHolidays(year, code) }
    private val settings = SettingsRepository(FakeSharedPreferences()).apply {
        setDefaultCountryCode("HR")
        setOnboardingDone(true)
    }
    private var clock = 1_000_000_000_000L

    // Results for the current year drop breaks that have already started, so tests plan next year
    private val nextYear = LocalDate.now().year + 1

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(today: LocalDate = LocalDate.now()) = MainViewModel(
        repository = HolidayRepository(
            api = api,
            store = HolidayStore(folder.root, gson),
            ioDispatcher = dispatcher,
            now = { clock }
        ),
        savedPlansRepository = SavedPlansRepository(FakeSharedPreferences(), gson) { it.run() },
        settings = settings,
        computeDispatcher = dispatcher,
        localDate = { today }
    )

    @Test
    fun lastDayShowsNextYearWithoutPublishingAnEmptyState() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        val states = mutableListOf<UiStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiStatus.toList(states) }
        advanceUntilIdle()
        assertEquals(listOf(UiStatus.LOADING, UiStatus.RESULTS), states)
        assertEquals(2027, vm.selectedYear.value)
        assertEquals(YearHint.AUTOMATIC, vm.yearHint.value)
        assertTrue(vm.discover.value.guided.isNotEmpty())
        assertTrue(vm.opportunities.value.all { it.startDate.year == 2027 })
        assertTrue(vm.holidays.value.isNotEmpty() && vm.holidays.value.all { it.date.startsWith("2027-") })
        vm.onLocalDateChanged(LocalDate.of(2027, 1, 1))
        advanceUntilIdle()
        assertEquals(null, vm.yearHint.value)
        assertEquals(2027, vm.selectedYear.value)
    }

    @Test
    fun yearEndCalendarsShareOneNetworkWaitAndNormalSearchNeedsOnlyTwoYears() = runTest(dispatcher) {
        settings.setOnboardingDone(false) // isolate the foreground query from prefetch
        api.latencyMs = 1_000
        val vm = viewModel(LocalDate.of(2026, 5, 1))
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(listOf(2026, 2027), api.requests.map { it.second }.sorted())

        api.requests.clear()
        val started = testScheduler.currentTime
        vm.onLocalDateChanged(LocalDate.of(2027, 12, 31))
        advanceUntilIdle()
        assertEquals(2028, vm.selectedYear.value)
        assertEquals(listOf(2028, 2029), api.requests.map { it.second }.sorted())
        assertEquals(1_000L, testScheduler.currentTime - started)
    }

    @Test
    fun manualYearStaysSelectedUntilNextYearAction() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        advanceUntilIdle()
        vm.setYear(2026)
        advanceUntilIdle()
        vm.refresh()
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(UiStatus.EMPTY, vm.uiStatus.value)
        assertEquals(YearHint.OFFER_NEXT, vm.yearHint.value)
        vm.setYear(2027)
        advanceUntilIdle()
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        assertEquals(null, vm.yearHint.value)
    }

    @Test
    fun reselectingCurrentYearDuringLoadingCancelsAutomaticAdvance() = runTest(dispatcher) {
        api.latencyMs = 500
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        runCurrent()
        vm.setYear(2026)
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(YearHint.OFFER_NEXT, vm.yearHint.value)
    }

    @Test
    fun exhaustedYearAdvancesBeforeDecemberButKeepsAnAvailableBreak() = runTest(dispatcher) {
        api.holidays = { code, year -> listOf(holiday("$year-05-04", countryCode = code)) }
        val vm = viewModel(LocalDate.of(2026, 4, 1))
        advanceUntilIdle()
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        assertEquals(2026, vm.selectedYear.value)
        vm.onLocalDateChanged(LocalDate.of(2026, 11, 1))
        advanceUntilIdle()
        assertEquals(2027, vm.selectedYear.value)
        assertEquals(YearHint.AUTOMATIC, vm.yearHint.value)
    }

    @Test
    fun customDatesSeasonAndBudgetDoNotTriggerAutomaticAdvance() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        vm.setFilters(1, "any")
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(null, vm.yearHint.value)
        vm.setFilters(vm.defaultLeaveBudget.value, "12")
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(null, vm.yearHint.value)
        val dates = SearchDates(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 6))
        vm.setFilters(vm.defaultLeaveBudget.value, "any", dates = dates)
        advanceUntilIdle()
        assertEquals(dates, vm.searchDates.value)
        assertEquals(UiStatus.EMPTY, vm.uiStatus.value)
        assertEquals(null, vm.yearHint.value)
    }

    @Test
    fun missingNextCalendarOffersRetryWithoutChangingYear() = runTest(dispatcher) {
        settings.setDefaultCountryCode("BR")
        api.holidays = { code, year ->
            if (year == 2027) emptyList() else croatianHolidays(year, code)
        }
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertTrue(vm.offlineSearch.value)
        assertEquals(YearHint.MISSING_CALENDAR, vm.yearHint.value)
        api.holidays = { code, year -> croatianHolidays(year, code) }
        vm.refresh()
        advanceUntilIdle()
        assertEquals(2027, vm.selectedYear.value)
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
    }

    @Test
    fun noBookableDatesInEitherYearDoesNotAdvanceAgain() = runTest(dispatcher) {
        api.holidays = { code, year -> listOf(holiday("$year-01-02", countryCode = code)) }
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        advanceUntilIdle()
        assertEquals(2026, vm.selectedYear.value)
        assertEquals(UiStatus.EMPTY, vm.uiStatus.value)
        assertEquals(null, vm.yearHint.value)
    }

    @Test
    fun overnightResumeDropsExpiredPicksAndSameDateDoesNoWork() = runTest(dispatcher) {
        val today = LocalDate.of(2027, 1, 5)
        val vm = viewModel(today)
        vm.setFilters(2, "1")
        advanceUntilIdle()
        val original = vm.discover.value
        assertEquals(today.plusDays(1), original.guided.first().plan.startDate)
        val statuses = mutableListOf<UiStatus>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiStatus.toList(statuses) }
        assertFalse(vm.onLocalDateChanged(today))
        advanceUntilIdle()
        assertEquals(listOf(UiStatus.RESULTS), statuses)

        assertFalse(vm.onLocalDateChanged(today.plusDays(1)))
        advanceUntilIdle()
        assertTrue(vm.discover.value.guided.none { it.plan.startDate <= today.plusDays(1) })
        assertTrue(vm.opportunities.value.none { it.startDate <= today.plusDays(1) })
        // A time-zone change can also move the local date backwards.
        vm.onLocalDateChanged(today)
        advanceUntilIdle()
        assertEquals(original, vm.discover.value)
    }

    @Test
    fun newYearAdvancesExpiredYearButKeepsFutureFilters() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 31))
        vm.setFilters(3, "12")
        advanceUntilIdle()
        assertTrue(vm.onLocalDateChanged(LocalDate.of(2027, 1, 1)))
        advanceUntilIdle()
        assertEquals(2027, vm.currentYear)
        assertEquals(2027, vm.selectedYear.value)
        assertEquals("any", vm.selectedSeason.value)
        assertEquals(3, vm.leaveBudget.value)
        assertTrue(vm.opportunities.value.isNotEmpty())
        val future = SearchDates(LocalDate.of(2029, 1, 2), LocalDate.of(2029, 1, 12))
        vm.setFilters(3, "any", dates = future)
        assertFalse(vm.onLocalDateChanged(LocalDate.of(2028, 1, 1)))
        advanceUntilIdle()
        assertEquals(2029, vm.selectedYear.value)
        assertEquals(future, vm.searchDates.value)
    }

    @Test
    fun lastDayOfSeasonClearsOnlyAnExpiredFilter() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2027, 5, 30))
        vm.setFilters(2, "spring")
        val may31 = LocalDate.of(2027, 5, 31)
        assertTrue(vm.onLocalDateChanged(may31))
        assertEquals("any", vm.selectedSeason.value)
        assertTrue(vm.seasonHasPassed("5", 2027))
        assertFalse(vm.seasonHasPassed("6", 2027))
        vm.setFilters(2, "spring", year = 2028)
        assertFalse(vm.onLocalDateChanged(may31.plusDays(1)))
        advanceUntilIdle()
        assertEquals("spring", vm.selectedSeason.value)
        assertEquals(2028, vm.selectedYear.value)
    }

    @Test
    fun customWindowRetainsUsableDatesThenResetsOnce() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 28))
        val end = LocalDate.of(2027, 1, 5)
        vm.setFilters(3, "any", dates = SearchDates(LocalDate.of(2026, 12, 30), end))
        assertTrue(vm.onLocalDateChanged(LocalDate.of(2026, 12, 31)))
        assertEquals(SearchDates(LocalDate.of(2027, 1, 1), end), vm.searchDates.value)
        assertEquals(2027, vm.selectedYear.value)
        assertTrue(vm.onLocalDateChanged(end.minusDays(3)))
        assertEquals(null, vm.searchDates.value)
        assertFalse(vm.onLocalDateChanged(end.minusDays(3)))
        advanceUntilIdle()
    }

    @Test
    fun expiredNewYearBreakCannotHideTheUpcomingEpiphanyBreak() = runTest(dispatcher) {
        val today = LocalDate.of(2027, 1, 5)
        val vm = viewModel(today)
        vm.setFilters(2, "1")
        advanceUntilIdle()

        val start = today.plusDays(1)
        val end = LocalDate.of(2027, 1, 10)
        val featured = vm.discover.value.guided.firstOrNull()?.plan
        assertEquals(start, featured?.startDate)
        assertEquals(end, featured?.endDate)
        assertEquals(2, featured?.leaveDays)
        assertTrue(vm.opportunities.value.all { it.startDate > today })

        vm.setFilters(2, "any", dates = SearchDates(start, end))
        advanceUntilIdle()
        assertEquals(featured, vm.opportunities.value.single())
    }

    @Test
    fun annualSearchKeepsFutureHalfOfAnEqualLengthTie() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 8, 4))
        vm.setLeaveBudget(2)
        advanceUntilIdle()
        assertTrue(vm.opportunities.value.any {
            it.startDate == LocalDate.of(2026, 8, 5) && it.endDate == LocalDate.of(2026, 8, 9)
        })
    }

    @Test
    fun sundayFirstScheduleKeepsTheBreakAfterATuesdayHoliday() = runTest(dispatcher) {
        settings.setFirstWorkday(DayOfWeek.SUNDAY)
        api.holidays = { code, year -> listOf(holiday("$year-08-04", countryCode = code)) }
        val vm = viewModel(LocalDate.of(2026, 8, 3))
        vm.setLeaveBudget(2)
        advanceUntilIdle()

        val plan = vm.opportunities.value.single()
        assertEquals(LocalDate.of(2026, 8, 4), plan.startDate)
        assertEquals(LocalDate.of(2026, 8, 8), plan.endDate)
    }

    @Test
    fun missingJanuaryCannotDisplaceAKnownDecemberBreak() = runTest(dispatcher) {
        // Without January coverage the longer Dec 26–Jan 3 candidate must never compete.
        api.holidays = { code, year ->
            if (year == 2026) listOf(holiday("2026-12-28", countryCode = code)) else emptyList()
        }
        val vm = viewModel(LocalDate.of(2026, 12, 1))
        vm.setFilters(4, "any", country = Country.forCode("JP")!!)
        advanceUntilIdle()

        assertTrue(vm.offlineSearch.value)
        assertTrue(vm.opportunities.value.all { it.endDate.year == 2026 })
        val longest = vm.discover.value.guided.first().plan
        assertEquals(LocalDate.of(2026, 12, 22), longest.startDate)
        assertEquals(LocalDate.of(2026, 12, 28), longest.endDate)
    }

    /** A view model showing the results for next year. */
    private fun TestScope.viewModelForNextYear() = viewModel().also {
        it.setYear(nextYear)
        advanceUntilIdle()
    }

    @Test
    fun sameIntervalAndLeaveCountWithDifferentLeaveDatesStayIndependent() = runTest(dispatcher) {
        val vm = viewModel(LocalDate.of(2026, 12, 1))
        val range = SearchDates(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 10))
        vm.setFilters(4, "any", dates = range)
        advanceUntilIdle()
        val first = vm.discover.value.guided.first().plan
        vm.toggleSavePlan(first)
        vm.setPlanned(first.id, true)
        val original = vm.savedPlans.value.single()

        vm.setFirstWorkday(DayOfWeek.SUNDAY)
        advanceUntilIdle()
        val other = vm.discover.value.guided.first().plan
        assertEquals(first.startDate, other.startDate)
        assertEquals(first.endDate, other.endDate)
        assertEquals(4, first.leaveDays)
        assertEquals(first.leaveDays, other.leaveDays)
        assertFalse(other.isSaved)
        assertFalse(first.id == other.id)
        vm.toggleSavePlan(other)
        assertEquals(2, vm.savedPlans.value.size)
        vm.setPlanned(other.id, true)
        assertEquals(5, vm.plannedLeaveDays(vm.savedPlans.value, 2027))
        vm.toggleSavePlan(first)
        assertTrue(vm.discover.value.guided.first().plan.isSaved)
        vm.restoreSavedPlan(original)
        vm.toggleSavePlan(other)
        assertEquals(listOf(original), vm.savedPlans.value)
        vm.setFirstWorkday(DayOfWeek.MONDAY)
        advanceUntilIdle()
        assertEquals(first.copy(isSaved = true), vm.discover.value.guided.first().plan)
    }

    @Test
    fun searchFindsBreaksForTheHomeCountry() = runTest(dispatcher) {
        val viewModel = viewModelForNextYear()

        assertEquals(UiStatus.RESULTS, viewModel.uiStatus.value)
        assertFalse(viewModel.isOfflineData.value)
        assertEquals("HR", viewModel.selectedCountry.value.countryCode)
        val breaks = viewModel.opportunities.value
        assertTrue(breaks.isNotEmpty())
        assertTrue(breaks.all { it.id.startsWith("HR_") && it.leaveDays in 1..viewModel.leaveBudget.value })
        assertEquals("sorted by longest break", breaks.sortedByDescending { it.totalDays }.map { it.totalDays }, breaks.map { it.totalDays })
        assertTrue(viewModel.holidays.value.all { it.date.startsWith("$nextYear-") })
    }

    @Test
    fun anotherYearNeverShowsThePreviousYearsHolidays() = runTest(dispatcher) {
        val viewModel = viewModelForNextYear()
        viewModel.setYear(nextYear + 1)
        assertTrue("cleared while loading", viewModel.holidays.value.isEmpty())

        advanceUntilIdle()
        assertTrue(viewModel.holidays.value.isNotEmpty())
        assertTrue(viewModel.holidays.value.all { it.date.startsWith("${nextYear + 1}-") })
    }

    @Test
    fun leaveBudgetStaysWithinTheAllowance() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.setAnnualAllowance(10)
        viewModel.setLeaveBudget(50)
        assertEquals(10, viewModel.leaveBudget.value)
        viewModel.setLeaveBudget(0)
        assertEquals(1, viewModel.leaveBudget.value)
    }

    @Test
    fun savingABreakMarksItSavedEverywhere() = runTest(dispatcher) {
        val viewModel = viewModelForNextYear()
        val chosen = viewModel.opportunities.value.first()
        viewModel.selectOpportunity(chosen)

        viewModel.toggleSavePlan(chosen)
        assertTrue(viewModel.opportunities.value.first { it.id == chosen.id }.isSaved)
        assertTrue(viewModel.selectedOpportunity.value!!.isSaved)
        assertEquals(listOf(chosen.id), viewModel.savedPlans.value.map { it.opportunity.id })

        viewModel.toggleSavePlan(chosen)
        assertFalse(viewModel.opportunities.value.first { it.id == chosen.id }.isSaved)
        assertTrue(viewModel.savedPlans.value.isEmpty())
    }

    @Test
    fun countryWithoutDataOfflineIsUnavailableAndRecoversOnReconnect() = runTest(dispatcher) {
        val viewModel = viewModelForNextYear()
        api.online = false
        // Brazil has no built-in calendar, so offline there is nothing to plan with
        viewModel.setCountry(Country.forCode("BR")!!)
        advanceUntilIdle()

        assertEquals(UiStatus.UNAVAILABLE, viewModel.uiStatus.value)
        assertTrue(viewModel.isOfflineData.value)
        assertTrue(viewModel.opportunities.value.isEmpty())
        assertTrue(viewModel.discover.value.guided.isEmpty())
        assertTrue(viewModel.discover.value.moreIdeas.isEmpty())
        assertEquals(0, viewModel.discover.value.total)
        viewModel.onNetworkChanged(null)
        api.online = true
        viewModel.onNetworkChanged(1L)
        advanceUntilIdle()
        assertEquals(UiStatus.RESULTS, viewModel.uiStatus.value)
        assertFalse(viewModel.offlineSearch.value)
        assertTrue(viewModel.opportunities.value.all { it.countryCode == "BR" })
        assertEquals("BR", viewModel.discover.value.guided.first().plan.countryCode)
        val requests = api.requests.size
        viewModel.onNetworkChanged(1L)
        advanceUntilIdle()
        assertEquals(requests, api.requests.size)
    }

    @Test
    fun slowLookupUsesBuiltInDatesAtFiveSecondsAndCanRetry() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        api.latencyMs = 30_000
        vm.setCountry(Country.forCode("ES")!!)
        advanceTimeBy(3_000)
        assertFalse(vm.slowSearch.value)
        runCurrent()
        assertTrue(vm.slowSearch.value)
        assertEquals(UiStatus.LOADING, vm.uiStatus.value)
        advanceTimeBy(2_000)
        runCurrent()
        assertFalse(vm.slowSearch.value)
        assertTrue(vm.offlineSearch.value)
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        api.latencyMs = 0
        vm.refresh()
        advanceUntilIdle()
        assertFalse(vm.offlineSearch.value)
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
    }

    @Test
    fun changingCountryCancelsSlowNoticeAndPendingRecovery() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        vm.onNetworkChanged(null)
        api.latencyMs = 30_000
        vm.setCountry(Country.forCode("JP")!!)
        advanceTimeBy(3_100)
        assertTrue(vm.slowSearch.value)
        vm.onNetworkChanged(1L)
        vm.setCountry(Country.forCode("HR")!!)
        advanceUntilIdle()
        assertFalse(vm.slowSearch.value)
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        assertTrue(vm.opportunities.value.all { it.countryCode == "HR" })
    }

    @Test
    fun slowCountryWithoutBuiltInDatesOffersRetryAndClearsPreviousResults() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        api.latencyMs = 30_000
        vm.setCountry(Country.forCode("JP")!!)
        advanceTimeBy(5_001)
        assertEquals(UiStatus.UNAVAILABLE, vm.uiStatus.value)
        assertTrue(vm.opportunities.value.isEmpty())
        assertFalse(vm.slowSearch.value)
        api.latencyMs = 50
        api.requests.clear()
        vm.refresh()
        advanceUntilIdle()
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        assertEquals(2, api.requests.size)
    }

    @Test
    fun missingJanuaryDoesNotHideTheDownloadedYear() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        api.holidays = { code, year ->
            if (year == nextYear) croatianHolidays(year, code) else emptyList()
        }
        vm.setCountry(Country.forCode("JP")!!)
        advanceUntilIdle()
        assertFalse(vm.isOfflineData.value)
        assertTrue(vm.offlineSearch.value)
        assertEquals(UiStatus.RESULTS, vm.uiStatus.value)
        assertTrue(vm.opportunities.value.all { it.endDate.year == nextYear })
    }

    @Test
    fun onlyPlannedDatesCountOnceInTheirOwnYear() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val opp = vm.opportunities.value.first()
        val dec = ChecklistItem(LocalDate.of(nextYear, 12, 31), "December")
        val jan = ChecklistItem(dec.date.plusDays(1), "January")
        val option = SavedPlan(opp, listOf(dec, jan))
        assertEquals(0, vm.plannedLeaveDays(listOf(option), nextYear))
        val plans = listOf(option.copy(planned = true),
            SavedPlan(opp.copy(id = "other"), listOf(dec), planned = true))
        assertEquals(1, vm.plannedLeaveDays(plans, nextYear))
        assertEquals(1, vm.plannedLeaveDays(plans, nextYear + 1))
    }

    @Test
    fun monthAndBudgetAreAppliedTogether() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val sample = vm.opportunities.value.first()
        val month = sample.startDate.monthValue
        vm.setFilters(sample.leaveDays, month.toString())
        advanceUntilIdle()
        assertTrue(vm.opportunities.value.isNotEmpty())
        assertTrue(vm.opportunities.value.all { it.startDate.monthValue == month && it.leaveDays <= sample.leaveDays })
    }

    @Test
    fun customDatesSearchAllIncludedYearsAndResetToOrdinaryFilters() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val dates = SearchDates(LocalDate.of(nextYear, 6, 1), LocalDate.of(nextYear + 2, 6, 30))
        vm.setFilters(4, "winter", dates = dates)
        advanceUntilIdle()
        assertEquals("any", vm.selectedSeason.value)
        assertEquals(nextYear, vm.selectedYear.value)
        assertEquals(dates.years.toSet(), vm.opportunities.value.map { it.startDate.year }.toSet())
        assertTrue(vm.opportunities.value.all { it.startDate in dates && it.endDate in dates && it.leaveDays <= 4 })
        vm.setLeaveBudget(2)
        advanceUntilIdle()
        assertEquals(dates, vm.searchDates.value)
        vm.setSeason("summer")
        advanceUntilIdle()
        assertEquals(null, vm.searchDates.value)
        assertTrue(vm.opportunities.value.all { it.startDate.monthValue in 6..8 })
        vm.setFilters(4, "any", dates = dates)
        vm.resetFilters()
        advanceUntilIdle()
        assertEquals(null, vm.searchDates.value)
        assertEquals("any", vm.selectedSeason.value)
    }

    @Test
    fun customDatesRequestOnlyTheYearsTheyNeed() = runTest(dispatcher) {
        settings.setOnboardingDone(false)
        val vm = viewModel()
        advanceUntilIdle()
        api.requests.clear()
        val dates = SearchDates(LocalDate.of(nextYear, 6, 1), LocalDate.of(nextYear, 7, 31))
        vm.setFilters(3, "any", Country.forCode("DE")!!, dates = dates)
        advanceUntilIdle()
        assertEquals(listOf("DE" to nextYear), api.requests)
        vm.setYear(nextYear + 1)
        advanceUntilIdle()
        assertEquals(null, vm.searchDates.value)
    }

    @Test
    fun applyingSearchSheetChangesTheWholeSearchButNotTheHomeCountry() = runTest(dispatcher) {
        val vm = viewModel()
        vm.setFilters(3, "1", Country.forCode("DE")!!, nextYear)
        advanceUntilIdle()

        assertEquals("HR", vm.defaultCountry.value.countryCode)
        assertEquals("DE", vm.selectedCountry.value.countryCode)
        assertEquals(nextYear, vm.selectedYear.value)
        assertTrue(vm.opportunities.value.isNotEmpty())
        assertTrue(vm.opportunities.value.all {
            it.countryCode == "DE" && it.startDate.year == nextYear &&
                it.startDate.monthValue == 1 && it.leaveDays <= 3
        })
    }

    @Test
    fun planningResetKeepsSavedPlansAndAppearanceAndUsesTheDeviceCountry() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val chosen = vm.opportunities.value.first()
        vm.toggleSavePlan(chosen)
        vm.setThemeMode(ThemeMode.OLED)
        val device = SettingsRepository.deviceCountryCode()
        vm.setDefaultCountry(Country.all.first { it.countryCode != device })
        vm.setAnnualAllowance(30)
        vm.setDefaultLeaveBudget(8)
        advanceUntilIdle()

        vm.resetProfile()
        advanceUntilIdle()

        assertEquals(device, vm.defaultCountry.value.countryCode)
        assertEquals(device, vm.selectedCountry.value.countryCode)
        assertEquals(SettingsRepository.DEFAULT_ANNUAL_ALLOWANCE, vm.annualAllowance.value)
        assertEquals(SettingsRepository.DEFAULT_LEAVE_BUDGET, vm.leaveBudget.value)
        assertEquals(ThemeMode.OLED, vm.themeMode.value)
        assertEquals(listOf(chosen.id), vm.savedPlans.value.map { it.opportunity.id })
    }

    @Test
    fun suggestedSortDoesNotChangeDiscover() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val initial = vm.discover.value
        assertTrue(initial.guided.isNotEmpty())
        SortOrder.entries.forEach { order ->
            vm.setSortOrder(order)
            assertEquals(initial, vm.discover.value)
        }
    }

    @Test
    fun bookmarksUpdateDiscoverWithoutReordering() = runTest(dispatcher) {
        val vm = viewModelForNextYear()
        val initial = vm.discover.value
        val chosen = initial.guided.first().plan
        vm.toggleSavePlan(chosen)
        assertTrue(vm.discover.value.guided.first().plan.isSaved)
        assertEquals(initial.guided.map { it.plan.id }, vm.discover.value.guided.map { it.plan.id })
        vm.toggleSavePlan(chosen)
        assertEquals(initial, vm.discover.value)
    }

    @Test
    fun topPicksAreDistinctBreaks() = runTest(dispatcher) {
        val viewModel = viewModelForNextYear()
        val picks = viewModel.discover.value
        val top = listOf(picks.guided.first().plan) + picks.moreIdeas
        assertEquals(viewModel.opportunities.value.size, picks.total)
        assertTrue(top.size in 2..4)
        assertEquals(viewModel.opportunities.value.maxOf { it.totalDays }, top.first().totalDays)
        for ((i, a) in top.withIndex()) for (b in top.drop(i + 1)) {
            assertTrue("$a overlaps $b", a.endDate.isBefore(b.startDate) || b.endDate.isBefore(a.startDate))
        }
    }

    @Test
    fun backgroundUpdateRedoesTheSearchWithoutALoadingState() = runTest(dispatcher) {
        // A year-end search can also load the year after next for January bridges.
        // Keep the stale calendar outside that span and use a weekday Christmas.
        val today = LocalDate.of(2026, 12, 31)
        val year = 2029
        settings.setOnboardingDone(false)
        val store = HolidayStore(folder.root, gson)
        store.write("HR", year, StoredHolidays(listOf(holiday("$year-12-25")), fetchedAt = 0))
        store.write("HR", year + 1, StoredHolidays(croatianHolidays(year + 1, "HR"), fetchedAt = clock))
        clock += HolidayRepository.UPDATE_AFTER_MS + 1

        val viewModel = viewModel(today)
        advanceUntilIdle()
        api.latencyMs = 3_000
        val statuses = mutableListOf<UiStatus>()
        val holidayCounts = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiStatus.toList(statuses) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.holidays.collect { holidayCounts += it.size }
        }

        viewModel.setYear(year)
        advanceUntilIdle()

        assertTrue("the outdated list was shown first", 1 in holidayCounts)
        assertEquals("then replaced by the download", croatianHolidays(year, "HR").size, holidayCounts.last())
        assertEquals(
            "only the year change shows loading, the update after it doesn't",
            listOf(UiStatus.RESULTS, UiStatus.LOADING, UiStatus.RESULTS),
            statuses
        )
    }

    @Test
    fun onboardingCapsTheFirstSearchWithoutRestarting() = runTest(dispatcher) {
        settings.setOnboardingDone(false)
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(Country.forCode("HR")!!, 3)
        assertEquals(3, vm.leaveBudget.value)
        assertEquals(3, vm.defaultLeaveBudget.value)
        advanceUntilIdle()
        assertTrue(vm.opportunities.value.all { it.leaveDays <= 3 })
        vm.setYear(nextYear)
        advanceUntilIdle()
        assertTrue(vm.opportunities.value.isNotEmpty())
        assertTrue(vm.opportunities.value.all { it.leaveDays <= 3 })
    }

    @Test
    fun previewChangesAreReversibleAndDoNotFinishOnboarding() = runTest(dispatcher) {
        settings.setOnboardingDone(false)
        val vm = viewModel()
        val country = Country.forCode("DE")!!
        vm.previewOnboarding(country, 2)
        advanceUntilIdle()
        assertEquals("DE", vm.selectedCountry.value.countryCode)
        assertEquals(2, vm.leaveBudget.value)
        assertFalse(vm.onboardingDone.value)
        assertEquals("HR", settings.defaultCountryCode.value)
        assertEquals(5, vm.defaultLeaveBudget.value)
        vm.previewOnboarding(country, 20)
        assertEquals(5, vm.leaveBudget.value)
        vm.completeOnboarding(country, 20)
        advanceUntilIdle()
        assertEquals(5, vm.leaveBudget.value)
    }

    @Test
    fun finishingOnboardingSavesTheProfileAndDownloadsTheHomeCountry() = runTest(dispatcher) {
        settings.setOnboardingDone(false)
        val viewModel = viewModel()
        advanceUntilIdle()
        api.requests.clear()

        viewModel.completeOnboarding(Country.forCode("DE")!!, allowance = 28)
        advanceUntilIdle()

        assertTrue(viewModel.onboardingDone.value)
        assertEquals("DE", viewModel.defaultCountry.value.countryCode)
        assertEquals(28, viewModel.annualAllowance.value)
        val year = viewModel.currentYear
        assertTrue(api.requests.containsAll((year..year + 5).map { "DE" to it }))
    }

    private fun croatianHolidays(year: Int, code: String): List<PublicHoliday> =
        listOf("01-01", "01-06", "05-01", "05-30", "06-22", "08-05", "08-15", "11-01", "11-18", "12-25", "12-26")
            .map { holiday("$year-$it", countryCode = code) }
}
