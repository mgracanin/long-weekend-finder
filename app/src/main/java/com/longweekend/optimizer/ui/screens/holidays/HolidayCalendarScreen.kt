package com.longweekend.optimizer.ui.screens.holidays

import com.longweekend.optimizer.ui.LocalToday
import androidx.compose.foundation.BorderStroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.model.WorkWeek
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.longweekend.optimizer.R
import com.longweekend.optimizer.ui.text.appLocale
import com.longweekend.optimizer.ui.text.localName
import com.longweekend.optimizer.ui.text.weekdayInitials
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longweekend.optimizer.model.PublicHoliday
import com.longweekend.optimizer.ui.components.CountryChip
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.ui.report.weekdayHolidayCount
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import com.longweekend.optimizer.ui.components.LongWeekendTopBar
import com.longweekend.optimizer.ui.components.YearPicker
import com.longweekend.optimizer.ui.report.HolidayCalendarButton
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import com.longweekend.optimizer.viewmodel.UiStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Year-at-a-glance calendar and list of every public holiday for the selected country/year. */
@Composable
fun HolidayCalendarScreen(
    viewModel: MainViewModel,
    onOpenPlan: (Opportunity) -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val slow by viewModel.slowSearch.collectAsStateWithLifecycle()
    val uiStatus by viewModel.uiStatus.collectAsStateWithLifecycle()
    val isOfflineData by viewModel.isOfflineData.collectAsStateWithLifecycle()
    val firstWorkday by viewModel.firstWorkday.collectAsStateWithLifecycle()
    val showList by viewModel.holidayList.collectAsStateWithLifecycle()
    var month by rememberSaveable(selectedCountry.countryCode, selectedYear) { mutableStateOf<Int?>(null) }
    var selected by rememberSaveable(selectedCountry.countryCode, selectedYear) { mutableStateOf<Int?>(null) }
    val weekend = WorkWeek.weekend(firstWorkday)

    // Holidays are fetched for the selected year; ignore anything else that slipped in
    val yearHolidays = remember(holidays, selectedYear) {
        holidays.filter { it.localDate()?.year == selectedYear }.sortedBy { it.date }
    }
    val byDate = remember(yearHolidays) { yearHolidays.groupBy { it.localDate()!! } }
    val countryName = selectedCountry.localName()
    val nationalDates = remember(byDate) { byDate.mapValues { (_, entries) -> entries.any { it.global } } }
    // Keep both the overview and expanded sizes cached for this screen's lifetime.
    // 31 dates × two weights × two sizes.
    val numerals = rememberTextMeasurer(cacheSize = 128)
    val columns = if (LocalDensity.current.fontScale > 1.25f) 1 else 2
    val hasRegional = yearHolidays.any { !it.global }
    val matches = if (showList) {
        rememberHolidayMatches(viewModel, selectedCountry.countryCode, selectedYear, uiStatus)
    } else null

    // Read the selection inside the sheet host so opening it doesn't rebuild the grid.
    HolidaySheet(
        monthProvider = { month?.let { YearMonth.of(selectedYear, it) } },
        selectionProvider = { selected?.let { yearHolidays.getOrNull(it) } },
        matchesProvider = {
            matches ?: rememberHolidayMatches(viewModel, selectedCountry.countryCode, selectedYear, uiStatus)
        },
        holidays = yearHolidays, byDate = byDate, firstWorkday = firstWorkday, numerals = numerals,
        onSelect = { selected = yearHolidays.indexOf(it) },
        onDismiss = { month = null; selected = null },
        onOpenPlan = onOpenPlan
    )

    Scaffold(
        topBar = {
            LongWeekendTopBar(
                title = stringResource(R.string.holidays_title),
                subtitle = null,
                onProfileClick = onNavigateToProfile
            )
        },
        containerColor = SurfaceBg
    ) { padding ->
        // Lazy so the month grids and holiday rows are built only as they scroll into view
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "pickers") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        CountryChip(selectedCountry, viewModel.supportedCountries, viewModel::setCountry)
                    }
                    if (yearHolidays.isNotEmpty()) HolidayCalendarButton(viewModel, compact = true)
                }
            }
            item(key = "year") {
                YearPicker(selectedYear, LocalToday.current.year, viewModel::setYear)
            }

            when {
                uiStatus == UiStatus.LOADING && yearHolidays.isEmpty() -> item(key = "status") { StatusMessage(
                    icon = null,
                    title = stringResource(R.string.holidays_loading_title),
                    body = if (slow) stringResource(R.string.holiday_connection_slow)
                        else stringResource(R.string.holidays_loading_body, countryName, selectedYear)
                ) }
                uiStatus == UiStatus.ERROR -> item(key = "status") { StatusMessage(
                    icon = Icons.Default.ErrorOutline,
                    title = stringResource(R.string.holidays_error_title),
                    body = stringResource(R.string.holidays_error_body),
                    actionLabel = stringResource(R.string.action_try_again),
                    onAction = viewModel::refresh
                ) }
                uiStatus == UiStatus.UNAVAILABLE -> item(key = "status") { StatusMessage(
                    icon = Icons.Default.CloudOff,
                    title = stringResource(R.string.holidays_offline_empty_title),
                    body = stringResource(R.string.holidays_offline_empty_body, countryName),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = viewModel::refresh
                ) }
                yearHolidays.isEmpty() -> item(key = "status") { StatusMessage(
                    icon = Icons.Default.EventBusy,
                    title = stringResource(R.string.holidays_empty_title),
                    body = stringResource(R.string.holidays_empty_body, countryName, selectedYear)
                ) }
                else -> {
                    if (isOfflineData) item(key = "offline") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmberSecondaryFixed.copy(alpha = 0.6f))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CloudOff, null, tint = AmberOnSecondaryFixed, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.holidays_offline),
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberOnSecondaryFixed,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::refresh, colors = actionButtonColors()) {
                                Text(stringResource(R.string.action_retry), color = TealPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (!showList) item(key = "summary") {
                        val count = nationalDates.values.count { it }
                        val working = weekdayHolidayCount(nationalDates, weekend)
                        Text(
                            if (hasRegional) stringResource(R.string.holiday_national_summary, count, working)
                            else pluralStringResource(R.plurals.holiday_summary_short, count, count, working),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TealPrimary
                        )
                    }
                    item(key = "mode") { HolidayMode(showList, viewModel::setHolidayList) }
                    if (showList) {
                        holidayAgenda(yearHolidays, matches.orEmpty(), weekend) { selected = yearHolidays.indexOf(it) }
                    } else {
                        item(key = "legend") { Legend(selectedYear == LocalToday.current.year) }
                        items((1..12).chunked(columns), key = { "months_${it.first()}" }, contentType = { "months" }) { months ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                months.forEach { number ->
                                    MiniMonth(YearMonth.of(selectedYear, number), byDate, firstWorkday,
                                        Modifier.weight(1f), numerals, onOpen = { month = number })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberHolidayMatches(
    viewModel: MainViewModel,
    country: String,
    year: Int,
    status: UiStatus
): Map<LocalDate, List<Opportunity>> {
    val plans by viewModel.opportunities.collectAsStateWithLifecycle()
    return remember(plans, country, year, status) {
        if (status == UiStatus.RESULTS) holidayPlans(plans, country, year) else emptyMap()
    }
}

@Composable
internal fun monthName(month: java.time.Month): String {
    val locale = appLocale()
    return month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
        .replaceFirstChar { it.titlecase(locale) }
}

@Composable
private fun StatusMessage(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon == null) {
            CircularProgressIndicator(color = TealPrimary)
        } else {
            Icon(icon, null, tint = TextOnSurfaceVariant, modifier = Modifier.size(40.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TealPrimary)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Button(
                onClick = onAction,
                colors = actionButtonColors(),
                shape = CircleShape
            ) { Text(actionLabel) }
        }
    }
}

private data class DayCell(val label: TextLayoutResult, val background: Color?, val outline: Color?)

@Composable
internal fun MiniMonth(
    yearMonth: YearMonth,
    holidays: Map<LocalDate, List<PublicHoliday>>,
    firstWorkday: DayOfWeek,
    modifier: Modifier = Modifier,
    numerals: TextMeasurer = rememberTextMeasurer(cacheSize = 64),
    onOpen: (() -> Unit)? = null
) {
    val today = LocalToday.current
    // Columns start on the first working day; the weekend is the other two days
    val offset = (yearMonth.atDay(1).dayOfWeek.value - firstWorkday.value + 7) % 7
    val weekend = WorkWeek.weekend(firstWorkday)
    val columnDays = WorkWeek.daysFrom(firstWorkday)
    val days = yearMonth.lengthOfMonth()

    val expanded = onOpen == null
    val shape = RoundedCornerShape(14.dp)
    Card(
        modifier = if (onOpen == null) modifier else modifier.clip(shape).clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
        border = BorderStroke(1.dp, if (YearMonth.from(today) == yearMonth) TealPrimary else CardBorder),
        shape = shape
    ) {
        Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(monthName(yearMonth.month), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TealPrimary)
                if (!expanded) Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = TealPrimary)
            }
            Row {
                weekdayInitials(firstWorkday).forEachIndexed { i, d ->
                    Text(
                        text = d,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = if (expanded) 14.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (columnDays[i] in weekend) AmberSecondary else TextOnSurfaceVariant
                    )
                }
            }
            // The day grid is drawn in one pass: twelve months of per-day boxes and texts would be
            // hundreds of layout nodes, which makes the screen slow to build and to scroll
            val dayStyle = TextStyle(fontSize = if (expanded) 14.sp else 10.sp, color = TextOnSurface)
            val holidayStyle = dayStyle.copy(fontWeight = FontWeight.ExtraBold, color = AmberOnSecondaryContainer)
            // Reserve six weeks in the overview. The expanded month only needs its actual weeks.
            val rows = if (expanded) (offset + days + 6) / 7 else 6
            // Theme colours are read here; the draw block below is not composable
            val holidayColor = AmberSecondaryContainer
            val weekendColor = SurfaceContainer
            val todayColor = TealPrimary
            val cells = remember(
                yearMonth, holidays, firstWorkday, today, numerals,
                dayStyle, holidayStyle, holidayColor, weekendColor, todayColor
            ) {
                List(days) { index ->
                    val date = yearMonth.atDay(index + 1)
                    val entries = holidays[date].orEmpty()
                    val national = entries.any { it.global }
                    DayCell(
                        label = numerals.measure(date.dayOfMonth.toString(), if (national) holidayStyle else dayStyle),
                        background = when {
                            national -> holidayColor
                            date.dayOfWeek in weekend -> weekendColor
                            else -> null
                        },
                        outline = when {
                            entries.isNotEmpty() && !national -> holidayColor
                            date == today -> todayColor
                            else -> null
                        }
                    )
                }
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(7f / rows)
                    .drawWithCache {
                        val cell = size.width / 7
                        val inset = 1.dp.toPx()
                        val stroke = 1.dp.toPx()
                        val radius = CornerRadius(4.dp.toPx())
                        val box = Size(cell - 2 * inset, cell - 2 * inset)
                        val line = Stroke(stroke)
                        onDrawBehind {
                            for (i in cells.indices) {
                                val index = offset + i
                                val topLeft = Offset((index % 7) * cell + inset, (index / 7) * cell + inset)
                                val (label, background, outline) = cells[i]
                                if (background != null) drawRoundRect(background, topLeft, box, radius)
                                if (outline != null) drawRoundRect(
                                    color = outline,
                                    topLeft = topLeft + Offset(stroke / 2, stroke / 2),
                                    size = Size(box.width - stroke, box.height - stroke),
                                    cornerRadius = radius,
                                    style = line
                                )
                                drawText(
                                    label,
                                    topLeft = topLeft + Offset(
                                        (box.width - label.size.width) / 2,
                                        (box.height - label.size.height) / 2
                                    )
                                )
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun Legend(showToday: Boolean) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start)
    ) {
        LegendSwatch(Modifier.background(AmberSecondaryContainer), stringResource(R.string.legend_national))
        LegendSwatch(Modifier.border(1.dp, AmberSecondaryContainer, RoundedCornerShape(3.dp)), stringResource(R.string.legend_regional))
        LegendSwatch(Modifier.background(SurfaceContainer), stringResource(R.string.legend_weekend))
        if (showToday) LegendSwatch(Modifier.border(1.dp, TealPrimary, RoundedCornerShape(3.dp)), stringResource(R.string.legend_today))
    }
}

@Composable
private fun LegendSwatch(style: Modifier, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).then(style))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextOnSurfaceVariant)
    }
}

internal fun PublicHoliday.localDate(): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()
