package com.longweekend.optimizer.ui.screens.holidays

import com.longweekend.optimizer.ui.LocalToday
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.DayType
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.model.PublicHoliday
import com.longweekend.optimizer.model.WorkWeek
import com.longweekend.optimizer.ui.report.regionsText
import com.longweekend.optimizer.ui.text.*
import com.longweekend.optimizer.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

// Reuse the current search. A break can include several holidays and cross New Year.
internal fun holidayPlans(plans: List<Opportunity>, country: String, year: Int): Map<LocalDate, List<Opportunity>> {
    val index = mutableMapOf<LocalDate, MutableList<Opportunity>>()
    for (plan in plans) {
        if (plan.countryCode != country || plan.startDate.year != year) continue
        for (day in plan.days) {
            if (day.type == DayType.PUBLIC_HOLIDAY && day.date.year == year) {
                index.getOrPut(day.date) { mutableListOf() }.add(plan)
            }
        }
    }
    val order = compareByDescending<Opportunity> { it.efficiency }.thenBy { it.leaveDays }.thenBy { it.startDate }
    index.values.forEach { it.sortWith(order) }
    return index
}

@Composable
internal fun HolidayMode(showList: Boolean, onSelect: (Boolean) -> Unit) {
    Surface(shape = CircleShape, color = SurfaceLowest, border = BorderStroke(1.dp, CardBorder)) {
        Row(Modifier.fillMaxWidth().padding(4.dp).selectableGroup()) {
            for (list in listOf(false, true)) {
                val active = list == showList
                val ink = if (active) OnSelectedFill else TextOnSurfaceVariant
                Row(Modifier.weight(1f).clip(CircleShape)
                    .background(if (active) SelectedFill else SurfaceLowest)
                    .selectable(active, role = Role.Tab) { if (!active) onSelect(list) }
                    .heightIn(min = 40.dp).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (list) Icons.AutoMirrored.Filled.List else Icons.Default.CalendarToday,
                        null, Modifier.size(19.dp), tint = ink)
                    Text(stringResource(if (list) R.string.holiday_list else R.string.action_calendar),
                        style = MaterialTheme.typography.titleSmall, color = ink,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

internal fun LazyListScope.holidayAgenda(
    holidays: List<PublicHoliday>,
    matches: Map<LocalDate, List<Opportunity>>,
    weekend: Set<DayOfWeek>,
    onSelect: (PublicHoliday) -> Unit
) {
    holidays.groupBy { it.localDate()!!.month }.forEach { (month, entries) ->
        item(key = "agenda_$month", contentType = "agenda") {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(monthName(month), style = MaterialTheme.typography.titleLarge,
                    color = TealPrimary, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(16.dp), color = SurfaceLowest,
                    border = BorderStroke(1.dp, CardBorder)) {
                    Column {
                        entries.forEachIndexed { index, holiday ->
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = CardBorder)
                            HolidayEntry(holiday, matches, weekend) { onSelect(holiday) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Opportunity.trade() = stringResource(R.string.short_trade, daysText(totalDays), daysText(leaveDays))

@Composable
private fun HolidayEntry(
    holiday: PublicHoliday,
    matches: Map<LocalDate, List<Opportunity>>,
    weekend: Set<DayOfWeek>,
    onClick: () -> Unit
) {
    val date = holiday.localDate() ?: return
    val locale = appLocale()
    val best = matches[date]?.firstOrNull()
    val tag = when {
        !holiday.global -> R.string.tag_regional
        date.dayOfWeek in weekend -> R.string.tag_weekend
        else -> null
    }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.widthIn(min = 46.dp).background(
            if (holiday.global) AmberSecondaryFixed else SurfaceContainer, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ink = if (holiday.global) AmberOnSecondaryFixed else TextOnSurface
            Text(date.dayOfMonth.toString().padStart(2, '0'), style = MaterialTheme.typography.titleLarge,
                color = ink, fontWeight = FontWeight.Bold)
            Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').uppercase(locale),
                style = MaterialTheme.typography.labelSmall, color = ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(holidayLabel(holiday.name, holiday.agendaLocalName, holiday.countryCode),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextOnSurface)
            if (tag != null) {
                Text(stringResource(tag), Modifier.background(SurfaceContainer, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                    color = TextOnSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            } else if (best != null) {
                Text(best.trade(), style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant)
            }
        }
        Icon(Icons.Default.ChevronRight, null, tint = TealPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HolidaySheet(
    monthProvider: () -> YearMonth?,
    selectionProvider: () -> PublicHoliday?,
    holidays: List<PublicHoliday>,
    byDate: Map<LocalDate, List<PublicHoliday>>,
    matchesProvider: @Composable () -> Map<LocalDate, List<Opportunity>>,
    numerals: TextMeasurer,
    firstWorkday: DayOfWeek,
    onSelect: (PublicHoliday) -> Unit,
    onDismiss: () -> Unit,
    onOpenPlan: (Opportunity) -> Unit
) {
    val month = monthProvider()
    val selected = selectionProvider()
    if (month == null && selected == null) return

    val matches = matchesProvider()
    val weekend = WorkWeek.weekend(firstWorkday)
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceLowest, contentColor = TextOnSurface) {
        val padding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
        val spacing = Arrangement.spacedBy(10.dp)
        if (selected == null && month != null) {
            // A single month usually has just a few holidays. Avoid lazy subcomposition
            // during the opening animation, but retain scrolling on compact screens.
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
                verticalArrangement = spacing) {
                MiniMonth(month, byDate, firstWorkday, Modifier.fillMaxWidth(), numerals)
                val entries = holidays.filter { it.localDate()?.month == month.month }
                if (entries.isEmpty()) Text(stringResource(R.string.holiday_month_empty))
                for (entry in entries) {
                    HolidayEntry(entry, matches, weekend) { onSelect(entry) }
                }
            }
        } else if (selected != null) {
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = padding, verticalArrangement = spacing) {
                val date = selected.localDate()!!
                val plans = if (selected.global) matches[date].orEmpty() else emptyList()
                item {
                    val title = holidayLabel(selected.name, selected.agendaLocalName, selected.countryCode)
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TealPrimary)
                    val other = if (title == selected.name) selected.agendaLocalName else selected.name
                    if (other.isNotBlank() && other != title) Text(other, color = TextOnSurfaceVariant)
                    Text(date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)
                        .withLocale(appLocale())), Modifier.padding(vertical = 8.dp))
                    if (!selected.global) {
                        Text(listOfNotNull(stringResource(R.string.tag_regional), regionsText(selected.counties)).joinToString(" · "))
                    } else if (plans.isEmpty()) {
                        Text(stringResource(if (date.isBefore(LocalToday.current)) R.string.holiday_past
                            else R.string.holiday_no_plans), color = TextOnSurfaceVariant)
                    } else {
                        Text(stringResource(R.string.suggested_title), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
                items(plans, key = { it.id }) { plan ->
                    Surface(onClick = { onDismiss(); onOpenPlan(plan) }, color = SurfaceContainerLow,
                        shape = RoundedCornerShape(14.dp), contentColor = TextOnSurface) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(plan.suggestionDates(), fontWeight = FontWeight.Bold, color = TealPrimary)
                                Text(plan.trade(), style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = TealPrimary)
                        }
                    }
                }
            }
        }
    }
}

// The Croatian feed uses the same combined local name for both Easter dates.
private val PublicHoliday.agendaLocalName: String
    get() = if (countryCode != "HR") localName else when (name) {
        "Easter Sunday" -> "Uskrs"
        "Easter Monday" -> "Uskrsni ponedjeljak"
        else -> localName
    }
