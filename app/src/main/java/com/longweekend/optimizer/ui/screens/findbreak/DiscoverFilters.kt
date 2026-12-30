@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.longweekend.optimizer.ui.screens.findbreak

import kotlinx.coroutines.launch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.SearchDates
import com.longweekend.optimizer.model.Planning
import com.longweekend.optimizer.ui.components.*
import com.longweekend.optimizer.ui.text.appLocale
import com.longweekend.optimizer.ui.text.daysText
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import java.time.Month
import java.time.format.TextStyle

@Composable
internal fun DiscoverFilters(viewModel: MainViewModel) {
    val today = LocalToday.current
    val country by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val year by viewModel.selectedYear.collectAsStateWithLifecycle()
    val budget by viewModel.leaveBudget.collectAsStateWithLifecycle()
    val dates by viewModel.searchDates.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    val period by viewModel.selectedSeason.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        CountryChip(country, viewModel.supportedCountries, viewModel::setCountry)
        if (dates == null) {
            YearPicker(year, today.year, viewModel::setYear, onCustom = { picking = true })
        }
        val description = stringResource(R.string.search_filters, daysText(budget))
        PillButton(onClick = { editing = true }, modifier = Modifier.semantics { contentDescription = description }) {
            Text(stringResource(R.string.max_leave, daysText(budget)), style = MaterialTheme.typography.labelLarge,
                color = TextOnSurface)
            Icon(Icons.Default.ExpandMore, null, Modifier.size(16.dp), tint = TextOnSurfaceVariant)
        }
        dates?.let { range ->
            InputChip(selected = true, onClick = { picking = true },
                label = { Text(range.label(), Modifier.heightIn(min = 48.dp).wrapContentHeight()) },
                leadingIcon = { Icon(Icons.Default.DateRange, null) },
                trailingIcon = {
                    IconButton(onClick = { viewModel.setSeason("any") }) {
                        Icon(Icons.Default.Close, stringResource(R.string.clear_dates))
                    }
                })
        }
        if (period != "any") {
            InputChip(selected = true, onClick = { viewModel.setSeason("any") },
                label = { Text(periodLabel(period)) },
                trailingIcon = { Icon(Icons.Default.Close, stringResource(R.string.season_any)) })
        }
    }
    if (picking) {
        SearchDatesPicker(year, dates, onDismiss = { picking = false }) {
            picking = false
            viewModel.setFilters(budget, "any", dates = it)
        }
    }
    if (editing) {
        BreakFilterSheet(viewModel, onDismiss = { editing = false })
    }
}

@Composable
private fun YearPicker(year: Int, currentYear: Int, select: (Int) -> Unit, onCustom: () -> Unit) {
    var yearsOpen by remember { mutableStateOf(false) }
    Box {
        PillButton(onClick = { yearsOpen = true }) {
            Text(year.toString(), style = MaterialTheme.typography.labelLarge, color = TextOnSurface)
            Icon(Icons.Default.ExpandMore, null, Modifier.size(16.dp), tint = TextOnSurfaceVariant)
        }
        // A selection replaces the results immediately. Remove the popup in
        // the same frame so its exit doesn't compete with the new card layout.
        key(year) {
            DropdownMenu(expanded = yearsOpen, onDismissRequest = { yearsOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.custom_dates)) },
                    leadingIcon = { Icon(Icons.Default.DateRange, null) },
                    onClick = { yearsOpen = false; onCustom() }
                )
                HorizontalDivider()
                Planning.years(currentYear).forEach { option ->
                    DropdownMenuItem(text = { Text(option.toString()) }, onClick = {
                        yearsOpen = false
                        select(option)
                    })
                }
            }
        }
    }
}

@Composable
private fun seasonLabels() = mapOf(
    "any" to stringResource(R.string.season_any),
    "spring" to stringResource(R.string.season_spring),
    "summer" to stringResource(R.string.season_summer),
    "autumn" to stringResource(R.string.season_autumn),
    "winter" to stringResource(R.string.season_winter)
)

@Composable
internal fun periodLabel(period: String): String = seasonLabels()[period]
    ?: Month.of(period.toInt()).getDisplayName(TextStyle.FULL_STANDALONE, appLocale())

@Composable
internal fun BreakFilterSheet(
    viewModel: MainViewModel,
    includeLocation: Boolean = false,
    onDismiss: () -> Unit
) {
    val allowance by viewModel.annualAllowance.collectAsStateWithLifecycle()
    val today = LocalToday.current
    var countryCode by rememberSaveable { mutableStateOf(viewModel.selectedCountry.value.countryCode) }
    val country = viewModel.supportedCountries.first { it.countryCode == countryCode }
    var year by rememberSaveable(today) { mutableIntStateOf(viewModel.selectedYear.value) }
    var whenToGo by rememberSaveable(today) { mutableStateOf(viewModel.selectedSeason.value) }
    var dates by rememberSaveable(today) { mutableStateOf(viewModel.searchDates.value) }
    var picking by rememberSaveable { mutableStateOf(false) }
    if (picking) {
        SearchDatesPicker(year, dates, onDismiss = { picking = false }) {
            dates = it
            year = it.start.year
            whenToGo = "any"
            picking = false
        }
    }
    val seasons = seasonLabels()
    val locale = appLocale()
    val months = remember(locale) {
        Month.entries.associate { it.value.toString() to it.getDisplayName(TextStyle.FULL_STANDALONE, locale) }
    }
    val presets = remember(allowance) { listOf(1, 2, 3, 5, allowance).distinct().filter { it <= allowance } }
    var days by rememberSaveable { mutableIntStateOf(viewModel.leaveBudget.value) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = SurfaceLowest, contentColor = TextOnSurface) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (includeLocation) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        CountryChip(country, viewModel.supportedCountries, { countryCode = it.countryCode })
                        YearPicker(year, today.year, select = {
                            year = it
                            dates = null
                            if (viewModel.seasonHasPassed(whenToGo, year)) whenToGo = "any"
                        }, onCustom = { picking = true })
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text(stringResource(R.string.label_leave_to_invest), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                DaysStepper(value = days, range = 1..allowance,
                    unitLabel = pluralStringResource(R.plurals.working_days_unit, days),
                    onValueChange = { days = it })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in presets) {
                        FilterChoice(daysText(n), selected = days == n) { days = n }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    OutlinedButton(onClick = { picking = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.DateRange, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(dates?.label() ?: stringResource(R.string.custom_dates))
                    }
                    if (dates != null) {
                        IconButton(onClick = { dates = null }) {
                            Icon(Icons.Default.Close, stringResource(R.string.clear_dates))
                        }
                    }
                }
                Text(stringResource(R.string.break_start, year), style = MaterialTheme.typography.titleMedium)
                for (options in listOf(seasons, months)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((key, label) in options) {
                            FilterChoice(
                                label,
                                selected = dates == null && whenToGo == key,
                                enabled = !viewModel.seasonHasPassed(key, year, today)
                            ) { dates = null; whenToGo = key }
                        }
                    }
                }
            }
            Button(onClick = {
                val selectedDays = days
                val selectedPeriod = whenToGo
                val selectedDates = dates
                val selectedYear = year
                scope.launch {
                    // Don't rebuild the recommendations underneath the moving sheet.
                    sheet.hide()
                    if (!sheet.isVisible) {
                        onDismiss()
                        viewModel.setFilters(selectedDays, selectedPeriod, country, selectedYear, selectedDates)
                    }
                }
            }, colors = actionButtonColors(), modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(stringResource(R.string.apply_search))
            }
        }
    }
}

// These choices never have icons. Keep Material selection, ripple and touch targets
// without composing two animated icon slots for every label in the sheet.
@Composable
private fun FilterChoice(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { role = Role.Checkbox },
        shape = FilterChipDefaults.shape,
        border = FilterChipDefaults.filterChipBorder(enabled, selected),
        color = when {
            !selected -> Color.Transparent
            enabled -> colors.secondaryContainer
            else -> colors.onSurface.copy(alpha = 0.12f)
        },
        contentColor = when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            selected -> colors.onSecondaryContainer
            else -> colors.onSurfaceVariant
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.defaultMinSize(minHeight = FilterChipDefaults.Height)
                .padding(horizontal = 16.dp).wrapContentSize()
        )
    }
}
