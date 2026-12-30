@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.longweekend.optimizer.ui.screens.findbreak

import com.longweekend.optimizer.ui.LocalToday
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Planning
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.ui.text.formatDate
import com.longweekend.optimizer.ui.theme.actionButtonColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun SearchDates.label(): String = stringResource(
    R.string.date_range,
    formatDate(start, if (start.year == end.year) R.string.pattern_day_month else R.string.pattern_day_month_year),
    formatDate(end, R.string.pattern_day_month_year)
)

// Material represents calendar days at UTC midnight, even in a different device time zone.
private fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.date() = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

@Composable
internal fun SearchDatesPicker(
    year: Int,
    dates: SearchDates?,
    onDismiss: () -> Unit,
    onApply: (SearchDates) -> Unit
) {
    val today = LocalToday.current
    val tomorrow = today.plusDays(1)
    val years = Planning.years(today.year)
    val selectable = remember(tomorrow) {
        val earliest = tomorrow.utcMillis()
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= earliest
        }
    }
    val start = dates?.start?.takeUnless { it < tomorrow }
    val initialMonth = start ?: maxOf(tomorrow, LocalDate.of(year, 1, 1))
    val state = key(today) {
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = start?.utcMillis(),
            initialSelectedEndDateMillis = if (start != null) dates.end.utcMillis() else null,
            initialDisplayedMonthMillis = initialMonth.utcMillis(),
            yearRange = years,
            selectableDates = selectable
        )
    }
    val from = state.selectedStartDateMillis?.date()
    val to = state.selectedEndDateMillis?.date()
    val complete = from != null && to != null
    val valid = from != null && to != null && from >= tomorrow && to >= from.plusDays(SearchDates.MIN_DAYS - 1)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                DateRangePicker(
                    state = state,
                    modifier = Modifier.weight(1f),
                    title = null,
                    headline = {
                        // Keep the month grid still when the first endpoint is picked.
                        Box(Modifier.padding(start = 24.dp).heightIn(min = 72.dp), contentAlignment = Alignment.CenterStart) {
                            Text(
                                text = when {
                                    from == null -> stringResource(R.string.choose_start)
                                    to == null -> stringResource(R.string.choose_end)
                                    else -> SearchDates(from, to).label()
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                )
                Text(
                    stringResource(if (complete && !valid) R.string.dates_too_short else R.string.dates_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (complete && !valid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        enabled = valid,
                        onClick = { if (from != null && to != null) onApply(SearchDates(from, to)) },
                        colors = actionButtonColors()
                    ) { Text(stringResource(R.string.use_dates)) }
                }
            }
        }
    }
}
