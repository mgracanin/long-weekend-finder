package com.longweekend.optimizer.ui.screens.findbreak

import com.longweekend.optimizer.ui.components.arrivalProgress
import com.longweekend.optimizer.ui.LocalToday
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.ui.components.LongWeekendTopBar
import com.longweekend.optimizer.ui.text.*
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import com.longweekend.optimizer.viewmodel.UiStatus
import com.longweekend.optimizer.viewmodel.YearHint
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun FindABreakScreen(
    viewModel: MainViewModel,
    onNavigateToSuggested: () -> Unit,
    onNavigateToDetail: (Opportunity) -> Unit,
    onNavigateToProfile: () -> Unit,
    onHolidays: () -> Unit,
    onSaved: () -> Unit
) {
    val yearHint by viewModel.yearHint.collectAsStateWithLifecycle()
    val dates by viewModel.searchDates.collectAsStateWithLifecycle()
    val year by viewModel.selectedYear.collectAsStateWithLifecycle()
    val allowance by viewModel.annualAllowance.collectAsStateWithLifecycle()
    val recommendations by viewModel.discover.collectAsStateWithLifecycle()
    val slow by viewModel.slowSearch.collectAsStateWithLifecycle()
    val status by viewModel.uiStatus.collectAsStateWithLifecycle()
    val offline by viewModel.offlineSearch.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val saved by viewModel.savedPlans.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    // Survives loading, returning from details and switching tabs.
    var lastFeatured by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening details hides the navigation bar. The taller outgoing viewport can clamp
    // the scroll offset before Navigation saves it, particularly near the last card.
    var returnOffset by rememberSaveable { mutableIntStateOf(-1) }
    val openPlan: (Opportunity) -> Unit = {
        returnOffset = scroll.value
        onNavigateToDetail(it)
    }
    LaunchedEffect(Unit) {
        if (returnOffset >= 0) {
            scroll.scrollTo(returnOffset)
            returnOffset = -1
        }
    }
    val today = LocalToday.current
    val nextHoliday = remember(holidays, year, today) {
        val yearPrefix = "$year-"
        val currentDate = today.toString()
        holidays.firstOrNull {
            it.global && it.date.startsWith(yearPrefix) && it.date > currentDate &&
                runCatching { LocalDate.parse(it.date) }.isSuccess
        }
    }
    val nextPlan = remember(saved, today) {
        saved.asSequence().filter { it.planned && it.opportunity.startDate.isAfter(today) }
            .minByOrNull { it.opportunity.startDate }?.opportunity
    }
    val planned = remember(saved, year) { viewModel.plannedLeaveDays(saved, year) }

    Scaffold(
        topBar = {
            LongWeekendTopBar(
                title = stringResource(R.string.app_name),
                subtitle = null,
                onProfileClick = onNavigateToProfile
            )
        },
        containerColor = SurfaceBg,
        contentColor = TextOnSurface
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            DiscoverFilters(viewModel)
            if (offline && (status == UiStatus.RESULTS || status == UiStatus.EMPTY)) {
                Column {
                    Text(stringResource(R.string.offline_notice), color = TextOnSurfaceVariant)
                    TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.action_retry)) }
                }
            }
            when (status) {
                UiStatus.LOADING -> {
                    // A cached year often resolves within a frame. Avoid starting an
                    // indeterminate animation for it, without delaying the search.
                    var showProgress by remember { mutableStateOf(lastFeatured == null) }
                    if (showProgress) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = TealPrimary)
                    } else {
                        LaunchedEffect(Unit) {
                            delay(120)
                            showProgress = true
                        }
                    }
                    if (slow) Text(stringResource(R.string.holiday_connection_slow), color = TextOnSurfaceVariant)
                }
                UiStatus.UNAVAILABLE -> {
                    val country by viewModel.selectedCountry.collectAsStateWithLifecycle()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.holidays_offline_empty_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.holidays_offline_empty_body, country.localName()), color = TextOnSurfaceVariant)
                        Button(onClick = viewModel::refresh, colors = actionButtonColors()) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                UiStatus.ERROR -> {
                    Text(stringResource(R.string.home_summary_error))
                    Button(onClick = viewModel::refresh, colors = actionButtonColors()) { Text(stringResource(R.string.action_retry)) }
                }
                UiStatus.EMPTY -> {
                    when (yearHint) {
                        YearHint.OFFER_NEXT -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.plan_next_year), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.next_year_body, year + 1), color = TextOnSurfaceVariant)
                            Button(onClick = { viewModel.setYear(year + 1) }, colors = actionButtonColors()) {
                                Text(stringResource(R.string.show_next_year, year + 1))
                            }
                        }
                        YearHint.MISSING_CALENDAR ->
                            Text(stringResource(R.string.next_year_missing, year + 1), color = TextOnSurfaceVariant)
                        else -> {
                            Text(stringResource(if (dates != null) R.string.dates_empty else R.string.top_picks_empty))
                            OutlinedButton(onClick = onNavigateToSuggested) { Text(stringResource(R.string.action_tips)) }
                        }
                    }
                }
                UiStatus.RESULTS -> {
                    if (yearHint == YearHint.AUTOMATIC) {
                        Text(
                            stringResource(R.string.showing_next_year, year),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextOnSurfaceVariant
                        )
                    }
                    recommendations.guided.firstOrNull()?.plan?.let { best ->
                        val firstVisit = remember { lastFeatured == null }
                        val arrival = arrivalProgress(best.id, 180, lastFeatured != best.id)
                        val scenery = if (firstVisit && LocalAppColors.current != OledAppColors) {
                            arrivalProgress(Unit, 420, animateInitial = true)
                        } else null
                        LaunchedEffect(best.id) { lastFeatured = best.id }
                        FeaturedCarousel(recommendations.guided, arrival, scenery, { viewModel.toggleSavePlan(it) }, openPlan)
                    }
                    if (recommendations.moreIdeas.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SectionTitle(stringResource(R.string.more_ideas))
                            for (idea in recommendations.moreIdeas) {
                                IdeaRow(idea) { openPlan(idea) }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onNavigateToSuggested,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary)
                    ) {
                        Text(pluralStringResource(R.plurals.all_options, recommendations.total, recommendations.total))
                        ForwardArrow()
                    }
                }
            }
            if (nextHoliday != null || nextPlan != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle(stringResource(R.string.coming_up))
                    if (nextHoliday != null) {
                        val date = LocalDate.parse(nextHoliday.date)
                        val name = holidayLabel(nextHoliday.name, nextHoliday.localName, nextHoliday.countryCode)
                        SummaryRow(
                            Icons.Default.CalendarMonth, stringResource(R.string.next_holiday),
                            "$name · ${shortWeekday(date)}, ${formatDate(date, R.string.pattern_day_month)}", onHolidays
                        )
                    }
                    if (nextPlan != null) {
                        val days = nextPlan.startDate.toEpochDay() - today.toEpochDay()
                        SummaryRow(
                            Icons.Default.EventAvailable,
                            stringResource(R.string.next_planned, daysText(days.toInt())),
                            nextPlan.dateRangeText()
                        ) { openPlan(nextPlan) }
                    }
                }
            }
            val left = allowance - planned
            SummaryRow(
                Icons.Default.BeachAccess, stringResource(R.string.label_planned, year),
                stringResource(R.string.planned_progress, planned, allowance) + " · " +
                    if (left >= 0) stringResource(R.string.planned_left, left)
                    else stringResource(R.string.planned_over, -left),
                onSaved
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TealPrimary)
}
