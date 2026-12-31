package com.longweekend.optimizer.viewmodel

import androidx.lifecycle.ViewModel
import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.longweekend.optimizer.model.Country
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.model.Planning
import com.longweekend.optimizer.model.inCountry
import com.longweekend.optimizer.model.PublicHoliday
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.model.SavedPlan
import com.longweekend.optimizer.model.plannedDates
import com.longweekend.optimizer.model.WorkWeek
import com.longweekend.optimizer.optimizer.DiscoverRecommendations
import com.longweekend.optimizer.optimizer.discoverRecommendations
import com.longweekend.optimizer.optimizer.HolidayBridgeOptimizer
import com.longweekend.optimizer.repository.HolidayDataStatus
import com.longweekend.optimizer.repository.HolidayRepository
import com.longweekend.optimizer.repository.SavedPlansRepository
import com.longweekend.optimizer.repository.SettingsRepository
import com.longweekend.optimizer.repository.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate

enum class UiStatus {
    RESULTS,
    LOADING,
    EMPTY,
    UNAVAILABLE,
    ERROR
}

enum class YearHint { AUTOMATIC, OFFER_NEXT, MISSING_CALENDAR }

enum class SortOrder {
    LONGEST_BREAK,
    FEWEST_LEAVE_DAYS,
    UPCOMING_FIRST
}

/** [computeDispatcher] runs the optimizer; tests pass their own so results arrive in virtual time. */
class MainViewModel(
    private val repository: HolidayRepository,
    private val savedPlansRepository: SavedPlansRepository,
    private val settings: SettingsRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val localDate: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    /** Every country the holiday API covers, sorted by name in the current language by the UI. */
    val supportedCountries: List<Country> = Country.all

    private val _today = MutableStateFlow(localDate())
    val today = _today.asStateFlow()
    val currentYear: Int get() = today.value.year

    val annualAllowance: StateFlow<Int> = settings.annualAllowance
    val defaultLeaveBudget: StateFlow<Int> = settings.defaultLeaveBudget
    val onboardingDone: StateFlow<Boolean> = settings.onboardingDone
    val firstWorkday: StateFlow<DayOfWeek> = settings.firstWorkday
    val holidayList = settings.holidayList
    fun setHolidayList(enabled: Boolean) = settings.setHolidayList(enabled)

    val themeMode: StateFlow<ThemeMode> = settings.themeMode

    val defaultCountry: StateFlow<Country> = settings.defaultCountryCode
        .map(::countryFor)
        .stateIn(viewModelScope, SharingStarted.Eagerly, countryFor(settings.defaultCountryCode.value))

    private val _selectedCountry = MutableStateFlow(countryFor(settings.defaultCountryCode.value))
    val selectedCountry: StateFlow<Country> = _selectedCountry.asStateFlow()

    private val _selectedYear = MutableStateFlow(currentYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private var yearChosen = false
    private val _yearHint = MutableStateFlow<YearHint?>(null)
    val yearHint = _yearHint.asStateFlow()

    private val _leaveBudget = MutableStateFlow(settings.defaultLeaveBudget.value)
    val leaveBudget: StateFlow<Int> = _leaveBudget.asStateFlow()

    private val _searchDates = MutableStateFlow<SearchDates?>(null)
    val searchDates = _searchDates.asStateFlow()

    private val _selectedSeason = MutableStateFlow("any")
    val selectedSeason: StateFlow<String> = _selectedSeason.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.LONGEST_BREAK)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _uiStatus = MutableStateFlow(UiStatus.LOADING)
    val uiStatus: StateFlow<UiStatus> = _uiStatus.asStateFlow()

    private val _slowSearch = MutableStateFlow(false)
    val slowSearch = _slowSearch.asStateFlow()

    // Breaks can also depend on next January. The calendar and PDF use only the selected year.
    private val _offlineSearch = MutableStateFlow(false)
    val offlineSearch = _offlineSearch.asStateFlow()

    private val _isOfflineData = MutableStateFlow(false)
    val isOfflineData: StateFlow<Boolean> = _isOfflineData.asStateFlow()

    /** Every public holiday (national and regional) for the selected country and year. */
    private val _holidays = MutableStateFlow<List<PublicHoliday>>(emptyList())
    val holidays: StateFlow<List<PublicHoliday>> = _holidays.asStateFlow()
    private var holidaysKey: Pair<String, Int>? = null

    private val _opportunities = MutableStateFlow<List<Opportunity>>(emptyList())
    val opportunities: StateFlow<List<Opportunity>> = _opportunities.asStateFlow()

    private val _discover = MutableStateFlow(DiscoverRecommendations())
    internal val discover: StateFlow<DiscoverRecommendations> = _discover.asStateFlow()

    private val _selectedOpportunity = MutableStateFlow<Opportunity?>(null)
    val selectedOpportunity: StateFlow<Opportunity?> = _selectedOpportunity.asStateFlow()

    val savedPlans: StateFlow<List<SavedPlan>> = savedPlansRepository.savedPlans

    /** How much of the home country's holiday data is on the phone, for Settings; null until known. */
    val holidayDataStatus: StateFlow<HolidayDataStatus?> = combine(
        settings.defaultCountryCode, repository.storeVersion, today.map { it.year }.distinctUntilChanged()
    ) { code, _, year -> repository.storedStatus(code, year) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var searchJob: Job? = null

    init {
        searchBreaks()
        // Before the welcome screens the home country is only a guess; finishing them prefetches
        if (settings.onboardingDone.value) prefetchHomeCountry()
        viewModelScope.launch {
            repository.holidaysChanged.collect { (code, year) ->
                // A background update changed holidays this search uses; redo it without a loading state
                val selectedYear = _selectedYear.value
                if (code == _selectedCountry.value.countryCode && year in searchYears(selectedYear)) {
                    searchBreaks(quiet = true)
                }
            }
        }
    }

    /** Puts every plannable year of the home country on the phone, once the search on screen has its data. */
    private fun prefetchHomeCountry() {
        viewModelScope.launch {
            // A newer search may replace the one running now; wait for whichever is last
            while (searchJob?.isActive == true) searchJob?.join()
            repository.prefetch(settings.defaultCountryCode.value, currentYear)
        }
    }

    /** Downloads the home country's holidays again; false when the API couldn't be reached. */
    suspend fun refreshHolidayData(): Boolean =
        repository.refreshAll(settings.defaultCountryCode.value, currentYear)

    fun setCountry(country: Country) {
        if (country == _selectedCountry.value) return
        _selectedCountry.value = country
        if (_yearHint.value == YearHint.AUTOMATIC) _selectedYear.value = currentYear
        searchBreaks()
    }

    /**
     * Updates the saved default country and switches the current search to it. The working week
     * follows the home country (e.g. Sun–Thu in Egypt); Profile can still override it afterwards.
     */
    fun setDefaultCountry(country: Country) {
        settings.setDefaultCountryCode(country.countryCode)
        settings.setFirstWorkday(WorkWeek.defaultFor(country.countryCode))
        if (country != _selectedCountry.value) setCountry(country) else searchBreaks()
        prefetchHomeCountry()
    }

    private fun countryFor(code: String): Country =
        Country.forCode(code) ?: Country.forCode(SettingsRepository.deviceCountryCode())!!

    /** Returns true only when the user's search period changed and needs an explanation. */
    fun onLocalDateChanged(date: LocalDate = localDate()): Boolean {
        val previous = today.value
        if (date == previous) return false
        _today.value = date
        val previousYear = _selectedYear.value
        val previousDates = _searchDates.value
        val years = Planning.years(date.year)
        val range = previousDates?.takeIf { it.end.year in years }?.remainingAfter(date)
        val year = range?.start?.year ?: previousYear.takeIf { it in years } ?: date.year
        val season = _selectedSeason.value
        val resetSeason = season != "any" && (year != previousYear || seasonHasPassed(season, year))
        if (previousYear !in years) yearChosen = false
        _selectedYear.value = year
        _searchDates.value = range
        if (resetSeason) _selectedSeason.value = "any"
        searchBreaks()
        if (date.year != previous.year && onboardingDone.value) prefetchHomeCountry()
        return previousDates != range || year != previousYear || resetSeason
    }

    fun setYear(year: Int) {
        // Even reselecting the displayed year during a pending search pins it.
        yearChosen = true
        if (year == _selectedYear.value && _searchDates.value == null) {
            if (_yearHint.value == YearHint.AUTOMATIC) _yearHint.value = null
            if (year == currentYear && searchJob?.isActive == true) searchBreaks()
            return
        }
        _searchDates.value = null
        _selectedYear.value = year
        if (seasonHasPassed(_selectedSeason.value, year)) _selectedSeason.value = "any"
        searchBreaks()
    }

    fun setLeaveBudget(budget: Int) {
        val coerced = budget.coerceIn(1, annualAllowance.value)
        if (coerced == _leaveBudget.value) return
        _leaveBudget.value = coerced
        searchBreaks()
    }

    fun setSeason(season: String) {
        setFilters(leaveBudget.value, season)
    }

    fun setFilters(
        budget: Int,
        season: String,
        country: Country = _selectedCountry.value,
        year: Int = _selectedYear.value,
        dates: SearchDates? = null
    ) {
        val days = budget.coerceIn(1, annualAllowance.value)
        val startYear = dates?.start?.year ?: year
        val period = if (dates == null) season else "any"
        if (period == _selectedSeason.value && dates == _searchDates.value &&
            days == _leaveBudget.value && country == _selectedCountry.value &&
            startYear == _selectedYear.value
        ) return
        _selectedCountry.value = country
        if (startYear != _selectedYear.value || dates != null) yearChosen = true
        _selectedYear.value = startYear
        _leaveBudget.value = days
        _selectedSeason.value = period
        _searchDates.value = dates
        searchBreaks()
    }

    fun setSortOrder(order: SortOrder) {
        if (_sortOrder.value == order) return
        _sortOrder.value = order
        _opportunities.value = sorted(_opportunities.value, order)
    }

    fun setAnnualAllowance(days: Int) {
        settings.setAnnualAllowance(days)
        if (_leaveBudget.value > annualAllowance.value) setLeaveBudget(annualAllowance.value)
    }

    /** Updates the saved default and applies it to the current search straight away. */
    fun setDefaultLeaveBudget(days: Int) {
        settings.setDefaultLeaveBudget(days)
        setLeaveBudget(defaultLeaveBudget.value)
    }

    fun resetProfile() {
        val code = SettingsRepository.deviceCountryCode()
        settings.setDefaultCountryCode(code)
        settings.setAnnualAllowance(SettingsRepository.DEFAULT_ANNUAL_ALLOWANCE)
        settings.setDefaultLeaveBudget(SettingsRepository.DEFAULT_LEAVE_BUDGET)
        settings.setFirstWorkday(WorkWeek.defaultFor(code))
        // The derived defaultCountry flow may still hold the previous country here.
        _selectedCountry.value = countryFor(code)
        _leaveBudget.value = defaultLeaveBudget.value
        searchBreaks()
        prefetchHomeCountry()
    }

    /** Changes the working week (e.g. Sun–Thu) and recalculates, since the weekend days change. */
    fun setFirstWorkday(day: DayOfWeek) {
        if (day == firstWorkday.value) return
        settings.setFirstWorkday(day)
        searchBreaks()
    }

    fun setThemeMode(mode: ThemeMode) {
        settings.setThemeMode(mode)
    }

    fun resetFilters() {
        _searchDates.value = null
        _selectedSeason.value = "any"
        _leaveBudget.value = defaultLeaveBudget.value
        searchBreaks()
    }

    /** Re-fetches holidays from the API, bypassing the cache. */
    fun refresh() {
        searchBreaks(forceRefresh = true)
    }

    private var networkObserved = false
    private var lastNetwork: Long? = null

    fun onNetworkChanged(handle: Long?) {
        val restored = networkObserved && handle != null && handle != lastNetwork
        lastNetwork = handle
        networkObserved = true
        if (!restored) return

        val pending = searchJob
        viewModelScope.launch {
            pending?.join()
            if (lastNetwork != handle) return@launch
            repository.invalidateFallbacks()
            if (pending === searchJob && _offlineSearch.value) {
                searchBreaks(quiet = _uiStatus.value == UiStatus.RESULTS)
            }
        }
    }

    fun selectOpportunity(opp: Opportunity) {
        _selectedOpportunity.value = opp
    }

    fun toggleSavePlan(opp: Opportunity, checkedDates: Set<LocalDate> = emptySet()) {
        val isNowSaved = savedPlansRepository.toggleSavePlan(opp, checkedDates)
        syncSaved(opp, isNowSaved)
    }

    fun restoreSavedPlan(plan: com.longweekend.optimizer.model.SavedPlan) {
        savedPlansRepository.restore(plan)
        syncSaved(plan.opportunity, true)
    }

    private fun syncSaved(opp: Opportunity, isNowSaved: Boolean) {
        _opportunities.value = _opportunities.value.map {
            if (it.id == opp.id) it.copy(isSaved = isNowSaved) else it
        }
        _discover.value = _discover.value.withBookmarks { if (it.id == opp.id) isNowSaved else it.isSaved }
        if (_selectedOpportunity.value?.id == opp.id) {
            _selectedOpportunity.value = _selectedOpportunity.value?.copy(isSaved = isNowSaved)
        }
    }

    fun setPlanned(id: String, planned: Boolean) = savedPlansRepository.setPlanned(id, planned)

    fun updateChecklistItem(oppId: String, date: LocalDate, isChecked: Boolean) {
        savedPlansRepository.updateChecklistItem(oppId, date, isChecked)
    }

    /** True when every start date [season] allows in [year] is already behind us. */
    fun seasonHasPassed(season: String, year: Int, today: LocalDate = this.today.value): Boolean {
        val lastMonth = when (season) {
            "spring" -> 5
            "summer" -> 8
            "autumn" -> 11
            else -> season.toIntOrNull() ?: return false
        }
        val tomorrow = today.plusDays(1)
        return year < tomorrow.year || (year == tomorrow.year && tomorrow.monthValue > lastMonth)
    }

    /** Preview the exact search Discover will use. Back can still edit both settings. */
    fun previewOnboarding(country: Country, allowance: Int) {
        yearChosen = false
        val budget = minOf(defaultLeaveBudget.value, allowance.coerceIn(SettingsRepository.ALLOWANCE_RANGE))
        if (_selectedCountry.value == country && _leaveBudget.value == budget &&
            _searchDates.value == null && _selectedSeason.value == "any" && _selectedYear.value == currentYear) return
        _selectedCountry.value = country
        _leaveBudget.value = budget
        _searchDates.value = null
        _selectedSeason.value = "any"
        _selectedYear.value = currentYear
        searchBreaks()
    }

    private fun onboardingWorkday(country: Country): DayOfWeek =
        if (country.countryCode == settings.defaultCountryCode.value) firstWorkday.value
        else WorkWeek.defaultFor(country.countryCode)

    fun completeOnboarding(country: Country, allowance: Int) {
        previewOnboarding(country, allowance)
        settings.setAnnualAllowance(allowance)
        settings.setFirstWorkday(onboardingWorkday(country))
        settings.setDefaultCountryCode(country.countryCode)
        settings.setOnboardingDone(true)
        prefetchHomeCountry()
    }

    fun showOnboardingAgain() {
        settings.setOnboardingDone(false)
    }

    /** National public holidays of [countryCode] in [year] (cached or offline when possible), for the report calendar. */
    suspend fun publicHolidayDates(countryCode: String, year: Int): Set<LocalDate> =
        repository.fetchHolidays(countryCode, year).holidays
            .filter { it.global }
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .toSet()

    /** Leave days already committed in saved plans for [year]. */
    fun plannedLeaveDays(plans: List<SavedPlan>, year: Int): Int =
        plans.plannedDates(year).size

    // An unrestricted December break may continue into January.
    private fun searchYears(year: Int) = _searchDates.value?.years ?: (year..year + 1)

    /** [quiet] keeps the current results on screen while recalculating, instead of a loading state. */
    private fun searchBreaks(forceRefresh: Boolean = false, quiet: Boolean = false) {
        // A newer search always wins; stale results must never overwrite it
        searchJob?.cancel()
        // A new country/year must never show the previous one's holidays while loading
        val key = _selectedCountry.value.countryCode to _selectedYear.value
        if (key != holidaysKey) {
            _holidays.value = emptyList()
            holidaysKey = key
        }
        searchJob = viewModelScope.launch {
            val notice = launch {
                delay(3_000)
                _slowSearch.value = true
            }
            _slowSearch.value = false
            if (!quiet) _uiStatus.value = UiStatus.LOADING
            val startedAt = System.currentTimeMillis()
            try {
                val country = _selectedCountry.value
                val year = _selectedYear.value
                val dates = _searchDates.value
                val tomorrow = today.value.plusDays(1)
                val budget = _leaveBudget.value
                val season = _selectedSeason.value
                val unrestricted = dates == null && season == "any" && budget == defaultLeaveBudget.value
                val checkNext = unrestricted && year == currentYear
                val next = year + 1
                // On Dec 31 no break can start this year. Load both January boundaries
                // concurrently so a cold cache never adds a second network wait.
                val years = if (checkNext && !yearChosen && tomorrow.year == next)
                    year..next + 1 else searchYears(year)
                val calendars = coroutineScope {
                    years.associateWith { requestedYear ->
                        async { repository.fetchHolidays(country.countryCode, requestedYear, forceRefresh) }
                    }.mapValues { it.value.await() }.toMutableMap()
                }
                val missing = calendars.filterValues { it.isOffline && it.holidays.isEmpty() }.keys.toMutableSet()
                if (year in missing) {
                    _holidays.value = emptyList()
                    _opportunities.value = emptyList()
                    _discover.value = DiscoverRecommendations()
                    _isOfflineData.value = true
                    _offlineSearch.value = true
                    _uiStatus.value = UiStatus.UNAVAILABLE
                    return@launch
                }

                val order = _sortOrder.value
                val weekend = WorkWeek.weekend(if (onboardingDone.value) firstWorkday.value else onboardingWorkday(country))
                suspend fun generate(startYear: Int) = withContext(computeDispatcher) {
                    val span = dates?.years ?: (startYear..startYear + 1)
                    HolidayBridgeOptimizer.generateOpportunities(
                        holidays = span.flatMap { calendars.getValue(it).holidays },
                        dates = dates,
                        year = startYear,
                        earliestStart = tomorrow,
                        missingYears = missing,
                        leaveBudget = budget,
                        seasonFilter = season,
                        weekend = weekend
                    )
                }

                var displayedYear = year
                var generated = if (checkNext && tomorrow.year == next) emptyList() else generate(year)
                var hint = _yearHint.value?.takeIf {
                    it == YearHint.AUTOMATIC && unrestricted && year == currentYear + 1 && !yearChosen
                }
                if (checkNext && generated.isEmpty()) {
                    if (next in missing) {
                        hint = YearHint.MISSING_CALENDAR
                    } else if (yearChosen) {
                        hint = YearHint.OFFER_NEXT
                    } else {
                        // Reuse next year's calendar. Only its trailing January may be missing.
                        if (next + 1 !in calendars) {
                            val extra = repository.fetchHolidays(country.countryCode, next + 1, forceRefresh)
                            calendars[next + 1] = extra
                            if (extra.isOffline && extra.holidays.isEmpty()) missing.add(next + 1)
                        }
                        val future = generate(next)
                        if (future.isNotEmpty()) {
                            generated = future
                            displayedYear = next
                            hint = YearHint.AUTOMATIC
                        }
                    }
                }
                notice.cancel()
                val result = calendars.getValue(displayedYear)
                val (bookable, recommendations, holidays) = withContext(computeDispatcher) {
                    val plans = generated.map { opp ->
                        // Same dates in two countries are different plans.
                        opp.copy(id = opp.id.inCountry(country.countryCode), countryCode = country.countryCode, countryName = country.name)
                    }
                    val calendar = result.holidays.distinctBy { it.date to it.name }.sortedBy { it.date }
                    Triple(sorted(plans, order), discoverRecommendations(plans), calendar)
                }

                if (forceRefresh) {
                    // Keep the loading state on screen long enough to be noticed
                    delay((MIN_REFRESH_DISPLAY_MS - (System.currentTimeMillis() - startedAt)).coerceAtLeast(0))
                }

                _selectedYear.value = displayedYear
                holidaysKey = country.countryCode to displayedYear
                _yearHint.value = hint
                _isOfflineData.value = result.isOffline
                _offlineSearch.value = searchYears(displayedYear).any { calendars.getValue(it).isOffline }
                _holidays.value = holidays
                // A sort change during a refresh must win over the original request.
                val latest = _sortOrder.value
                val results = if (order == latest) bookable else sorted(bookable, latest)
                // Read the latest bookmarks after the search, including any edits made while it ran.
                val saved = savedPlans.value
                if (saved.isEmpty()) {
                    _opportunities.value = results
                    _discover.value = recommendations
                } else {
                    val savedIds = saved.mapTo(hashSetOf()) { it.opportunity.id }
                    _opportunities.value = results.map { if (it.id in savedIds) it.copy(isSaved = true) else it }
                    _discover.value = recommendations.withBookmarks { it.id in savedIds }
                }
                _uiStatus.value = if (bookable.isEmpty()) UiStatus.EMPTY else UiStatus.RESULTS
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Don't leave the previous country's/year's breaks on screen
                _opportunities.value = emptyList()
                _discover.value = DiscoverRecommendations()
                _holidays.value = emptyList()
                _uiStatus.value = UiStatus.ERROR
            } finally {
                notice.cancel()
                _slowSearch.value = false
            }
        }
    }

    private fun sorted(list: List<Opportunity>, order: SortOrder): List<Opportunity> = list.sortedWith(
        when (order) {
            SortOrder.LONGEST_BREAK -> compareByDescending<Opportunity> { it.totalDays }.thenBy { it.leaveDays }
            SortOrder.FEWEST_LEAVE_DAYS -> compareBy<Opportunity> { it.leaveDays }.thenByDescending { it.totalDays }
            SortOrder.UPCOMING_FIRST -> compareBy { it.startDate }
        }.thenBy { it.startDate }
    )

    companion object {
        // Open preferences, decode saved plans and construct the HTTP client off the UI thread.
        suspend fun factory(app: Application) = withContext(Dispatchers.IO) {
            val settings = SettingsRepository.getInstance(app)
            val saved = SavedPlansRepository.getInstance(app)
            val holidays = HolidayRepository.getInstance(app)
            viewModelFactory {
                initializer { MainViewModel(holidays, saved, settings) }
            }
        }

        private const val MIN_REFRESH_DISPLAY_MS = 900L
    }
}
