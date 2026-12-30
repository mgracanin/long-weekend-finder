@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)

package com.longweekend.optimizer.ui.screens.profile

import com.longweekend.optimizer.ui.LocalToday
import androidx.compose.foundation.BorderStroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.repository.ThemeMode
import com.longweekend.optimizer.ui.theme.applyNightMode
import java.time.DayOfWeek
import com.longweekend.optimizer.model.WorkWeek
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.longweekend.optimizer.AppLinks
import com.longweekend.optimizer.BuildConfig
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Planning
import com.longweekend.optimizer.repository.HolidayDataStatus
import com.longweekend.optimizer.repository.SettingsRepository
import com.longweekend.optimizer.ui.components.CountrySearchDialog
import com.longweekend.optimizer.repository.HolidayRepository
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import com.longweekend.optimizer.ui.components.LongWeekendTopBar
import com.longweekend.optimizer.ui.components.SectionLabel
import com.longweekend.optimizer.ui.text.formatDate
import com.longweekend.optimizer.ui.text.localName
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Language tags offered in-app; "" follows the phone's language. */
private val LANGUAGES = listOf("" to R.string.language_system, "en" to R.string.language_english, "hr" to R.string.language_croatian)

private enum class Panel { COUNTRY, ALLOWANCE, WEEK, LANGUAGE, HOLIDAYS, ABOUT, RESET }

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val defaultCountry by viewModel.defaultCountry.collectAsStateWithLifecycle()
    val annualAllowance by viewModel.annualAllowance.collectAsStateWithLifecycle()
    val defaultLeaveBudget by viewModel.defaultLeaveBudget.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val savedPlans by viewModel.savedPlans.collectAsStateWithLifecycle()
    val firstWorkday by viewModel.firstWorkday.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val holidayDataStatus by viewModel.holidayDataStatus.collectAsStateWithLifecycle()

    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    val language = remember(LocalConfiguration.current) {
        AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    }
    val languageName = LANGUAGES.firstOrNull { it.first == language }?.second ?: R.string.language_system
    val plannedDays = remember(savedPlans, selectedYear) { viewModel.plannedLeaveDays(savedPlans, selectedYear) }
    val remainingDays = annualAllowance - plannedDays
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.about_no_browser)

    Scaffold(
        topBar = {
            LongWeekendTopBar(
                title = stringResource(R.string.profile_title),
                subtitle = null,
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = SurfaceBg
    ) { padding ->
        SettingsColumn(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) { stackNumbers, themeColumns ->
            GroupTitle(R.string.settings_planning)
            Group {
                Preference(Icons.Default.Public, R.string.label_default_country,
                    "${defaultCountry.flagEmoji}  ${defaultCountry.localName()}") { panel = Panel.COUNTRY }
                DividerLine()
                NumberPreference(Icons.Default.Work, R.string.settings_annual, annualAllowance,
                    SettingsRepository.ALLOWANCE_RANGE, viewModel::setAnnualAllowance, stack = stackNumbers,
                    hint = stringResource(R.string.settings_per_year),
                    onDetails = { panel = Panel.ALLOWANCE })
                if (remainingDays < 0) {
                    Text(stringResource(R.string.planned_over, -remainingDays),
                        Modifier.padding(start = 48.dp, bottom = 8.dp), color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium)
                }
                DividerLine()
                NumberPreference(Icons.Default.FlightTakeoff, R.string.settings_per_plan, defaultLeaveBudget,
                    1..annualAllowance, viewModel::setDefaultLeaveBudget, stack = stackNumbers)
                DividerLine()
                Preference(Icons.Default.DateRange, R.string.settings_week,
                    stringResource(if (firstWorkday == DayOfWeek.SUNDAY) R.string.summary_week_sunday
                        else R.string.summary_week_monday)) { panel = Panel.WEEK }
            }
            GroupTitle(R.string.settings_personalisation)
            Group {
                ThemeChooser(themeMode, themeColumns) { mode ->
                    viewModel.setThemeMode(mode)
                    mode.applyNightMode()
                }
                DividerLine()
                Preference(Icons.Default.Translate, R.string.label_language, stringResource(languageName)) {
                    panel = Panel.LANGUAGE
                }
            }
            GroupTitle(R.string.settings_data)
            Group {
                val current = holidayDataStatus?.isCurrent(System.currentTimeMillis()) == true
                Preference(Icons.Default.CloudDownload, R.string.label_holiday_data,
                    if (current) stringResource(R.string.settings_current) else "",
                    checked = current) { panel = Panel.HOLIDAYS }
                DividerLine()
                Preference(Icons.Default.Shield, R.string.about_privacy, external = true) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.PRIVACY_POLICY)))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Group {
                Preference(Icons.Default.BeachAccess, R.string.about_heading, BuildConfig.VERSION_NAME) {
                    panel = Panel.ABOUT
                }
            }
            TextButton(onClick = { panel = Panel.RESET }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Default.RestartAlt, null, tint = TealPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.settings_reset), color = TealPrimary)
            }
        }
    }

    when (panel) {
        null -> Unit
        Panel.COUNTRY -> CountrySearchDialog(defaultCountry, viewModel.supportedCountries,
            onDismiss = { panel = null },
            onCountrySelected = { panel = null; viewModel.setDefaultCountry(it) })
        Panel.RESET -> AlertDialog(
            onDismissRequest = { panel = null },
            title = { Text(stringResource(R.string.settings_reset)) },
            text = { Text(stringResource(R.string.settings_reset_message)) },
            confirmButton = {
                TextButton(onClick = { panel = null; viewModel.resetProfile() }) {
                    Text(stringResource(R.string.action_reset_defaults))
                }
            },
            dismissButton = {
                TextButton(onClick = { panel = null }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
        else -> ModalBottomSheet(onDismissRequest = { panel = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceBg, contentColor = TextOnSurface) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                when (panel) {
                    Panel.WEEK -> WorkWeekCard(firstWorkday) {
                        panel = null
                        viewModel.setFirstWorkday(it)
                    }
                    Panel.LANGUAGE -> LanguageCard(language) { tag ->
                        panel = null
                        if (tag != language) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                    }
                    Panel.HOLIDAYS -> HolidayDataCard(defaultCountry.localName(), Planning.years(LocalToday.current.year),
                        holidayDataStatus, viewModel::refreshHolidayData)
                    Panel.ABOUT -> AboutCard(viewModel.supportedCountries.size) {
                        panel = null
                        viewModel.showOnboardingAgain()
                    }
                    Panel.ALLOWANCE -> AllowanceDetails(selectedYear, annualAllowance, plannedDays)
                    else -> Unit
                }
            }
        }
    }
}

internal fun HolidayDataStatus.isCurrent(now: Long): Boolean =
    totalYears > 0 && storedYears == totalYears && oldestUpdate != null &&
        now - oldestUpdate in 0L..HolidayRepository.UPDATE_AFTER_MS

@Composable
private fun AllowanceDetails(selectedYear: Int, annualAllowance: Int, plannedDays: Int) {
    val remainingDays = annualAllowance - plannedDays
    // Allowance usage for the selected year, based on saved plans
    SettingsCard {
        SectionLabel(
            icon = Icons.Default.PieChart,
            title = stringResource(R.string.label_planned, selectedYear),
            subtitle = stringResource(R.string.label_planned_hint, selectedYear)
        )
        LinearProgressIndicator(
            progress = { (plannedDays.toFloat() / annualAllowance).coerceIn(0f, 1f) },
            color = if (remainingDays < 0) ErrorRed else TealPrimary,
            trackColor = SurfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.planned_progress, plannedDays, annualAllowance),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
            )
            Text(
                text = if (remainingDays >= 0) stringResource(R.string.planned_left, remainingDays)
                else stringResource(R.string.planned_over, -remainingDays),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (remainingDays >= 0) AmberSecondary else ErrorRed
            )
        }
        if (remainingDays < 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ErrorContainer)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, null, tint = OnErrorContainer, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(R.string.planned_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnErrorContainer
                )
            }
        }
    }

}

@Composable
private fun HolidayDataCard(
    countryName: String,
    years: IntRange,
    status: HolidayDataStatus?,
    onRefresh: suspend () -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val doneMessage = stringResource(R.string.holiday_data_refreshed)
    val failedMessage = stringResource(R.string.holiday_data_failed)

    SettingsCard {
        SectionLabel(
            icon = Icons.Default.CloudDownload,
            title = stringResource(R.string.label_holiday_data),
            subtitle = stringResource(R.string.label_holiday_data_hint, countryName, years.first, years.last)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    status == null -> ""
                    status.storedYears == 0 -> stringResource(R.string.holiday_data_none)
                    status.storedYears < status.totalYears -> stringResource(R.string.holiday_data_partial)
                    else -> stringResource(
                        R.string.holiday_data_updated,
                        formatDate(
                            Instant.ofEpochMilli(status.oldestUpdate ?: 0).atZone(ZoneId.systemDefault()).toLocalDate(),
                            R.string.pattern_day_month_year
                        )
                    )
                },
                style = MaterialTheme.typography.labelMedium,
                color = TextOnSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    refreshing = true
                    scope.launch {
                        val ok = onRefresh()
                        refreshing = false
                        Toast.makeText(context, if (ok) doneMessage else failedMessage, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = !refreshing,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                // The icon slot keeps its size, so the button doesn't change width while working
                Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    if (refreshing) CircularProgressIndicator(strokeWidth = 2.dp, color = TealPrimary, modifier = Modifier.size(14.dp))
                    else Icon(Icons.Default.Refresh, null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_update_now), color = TealPrimary)
            }
        }
    }
}

@Composable
private fun WorkWeekCard(selected: DayOfWeek, onSelect: (DayOfWeek) -> Unit) {
    SettingsCard {
        SectionLabel(
            icon = Icons.Default.DateRange,
            title = stringResource(R.string.label_first_workday),
            subtitle = stringResource(R.string.label_first_workday_hint)
        )
        WorkWeek.OPTIONS.forEach { day ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(day == selected, role = Role.RadioButton) { onSelect(day) }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = day == selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = TealPrimary)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (day == DayOfWeek.SUNDAY) R.string.workweek_sunday else R.string.workweek_monday),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextOnSurface
                )
            }
        }
    }
}

@Composable
private fun LanguageCard(current: String, onSelect: (String) -> Unit) {
    SettingsCard {
        SectionLabel(
            icon = Icons.Default.Translate,
            title = stringResource(R.string.label_language),
            subtitle = stringResource(R.string.label_language_hint)
        )
        LANGUAGES.forEach { (tag, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(tag == current, role = Role.RadioButton) { onSelect(tag) }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = tag == current,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = TealPrimary)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = TextOnSurface)
            }
        }
    }
}

@Composable
private fun AboutCard(countryCount: Int, onShowWelcome: () -> Unit) {
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.about_no_browser)
    val open: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show()
        }
    }

    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TealPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.BeachAccess, null, tint = TealOnPrimary)
            }
            Column {
                Text(
                    text = stringResource(R.string.about_heading) + " · " + stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface
                )
                Text(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextOnSurfaceVariant
                )
            }
        }
        Text(
            text = stringResource(R.string.about_description),
            style = MaterialTheme.typography.bodySmall,
            color = TextOnSurfaceVariant
        )
        AboutRow(Icons.Default.Code, stringResource(R.string.about_open_source), stringResource(R.string.about_open_source_hint)) {
            open(AppLinks.REPOSITORY)
        }
        AboutRow(Icons.Default.Shield, stringResource(R.string.about_privacy), stringResource(R.string.about_privacy_hint)) {
            open(AppLinks.PRIVACY_POLICY)
        }
        AboutRow(Icons.Default.BugReport, stringResource(R.string.about_feedback), stringResource(R.string.about_feedback_hint)) {
            open(AppLinks.NEW_ISSUE)
        }
        AboutRow(Icons.Default.Public, stringResource(R.string.about_data), pluralStringResource(R.plurals.about_data_hint, countryCount, countryCount)) {
            open(AppLinks.HOLIDAY_DATA)
        }
        AboutRow(Icons.Default.Description, stringResource(R.string.about_licence), stringResource(R.string.about_licence_hint)) {
            open(AppLinks.LICENSE)
        }
        AboutRow(Icons.Default.School, stringResource(R.string.about_welcome_again), null, onClick = onShowWelcome)
        Text(
            text = stringResource(R.string.about_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = TextOnSurfaceVariant
        )
    }
}

@Composable
private fun AboutRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = TealPrimary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = TextOnSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextOnSurfaceVariant)
            }
        }
        Icon(Icons.Default.ChevronRight, null, tint = OutlineVariant)
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
