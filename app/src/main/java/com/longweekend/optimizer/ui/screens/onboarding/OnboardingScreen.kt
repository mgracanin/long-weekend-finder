package com.longweekend.optimizer.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.*
import com.longweekend.optimizer.repository.SettingsRepository
import com.longweekend.optimizer.ui.components.CountryPicker
import com.longweekend.optimizer.ui.components.DaysStepper
import com.longweekend.optimizer.ui.screens.findbreak.*
import com.longweekend.optimizer.ui.text.*
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import com.longweekend.optimizer.viewmodel.UiStatus
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val SETUP = 2
private const val RESULT = 3

@Composable
fun OnboardingScreen(viewModel: MainViewModel, onViewPlan: (Opportunity) -> Unit) {
    val pager = rememberPagerState(pageCount = { RESULT + 1 })
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    // Keep the decoded illustration across page disposal during back-and-forth swipes.
    val coastArt = painterResource(R.drawable.welcome_coast)
    val home by viewModel.defaultCountry.collectAsStateWithLifecycle()
    var code by rememberSaveable { mutableStateOf(home.countryCode) }
    val country = Country.forCode(code) ?: home
    var allowance by rememberSaveable { mutableIntStateOf(viewModel.annualAllowance.value) }
    val defaultBudget by viewModel.defaultLeaveBudget.collectAsStateWithLifecycle()
    val budget = minOf(defaultBudget, allowance)
    val slow by viewModel.slowSearch.collectAsStateWithLifecycle()
    val status by viewModel.uiStatus.collectAsStateWithLifecycle()
    val plans by viewModel.opportunities.collectAsStateWithLifecycle()
    val offline by viewModel.offlineSearch.collectAsStateWithLifecycle()
    val plan = remember(plans, status, code, budget) {
        if (status != UiStatus.RESULTS) null else plans
            .filter { it.countryCode == code && it.leaveDays in 1..budget }
            .minWithOrNull(compareBy<Opportunity> { it.leaveDays }.thenByDescending { it.totalDays }.thenBy { it.startDate })
    }
    fun go(index: Int) { scope.launch { pager.animateScrollToPage(index) } }
    fun finish() = viewModel.completeOnboarding(country, allowance)
    BackHandler(enabled = page > 0) { go(page - 1) }
    LaunchedEffect(page, country, allowance) {
        if (page == RESULT) viewModel.previewOnboarding(country, allowance)
    }
    Surface(color = SurfaceBg, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (page == 0) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BeachAccess, null, tint = TealPrimary)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, color = TealPrimary)
                    }
                } else IconButton(onClick = { go(page - 1) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back), tint = TealPrimary)
                }
                if (page < SETUP) TextButton(onClick = { go(SETUP) }) {
                    Text(stringResource(R.string.onboarding_skip), color = TealPrimary)
                }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                Column(Modifier.fillMaxSize().graphicsLayer().verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
                    when (index) {
                        0 -> Welcome(viewModel.supportedCountries.size, coastArt)
                        1 -> Example()
                        SETUP -> SetupPage(country, viewModel.supportedCountries, { code = it.countryCode },
                            allowance, { allowance = it.coerceIn(SettingsRepository.ALLOWANCE_RANGE) }, budget)
                        RESULT -> Recommendation(plan, country, status, offline, slow, viewModel::refresh) {
                            onViewPlan(it)
                            finish()
                        }
                    }
                }
            }

            val progress = stringResource(R.string.onboarding_step, page + 1, RESULT + 1)
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { contentDescription = progress },
                horizontalArrangement = Arrangement.Center) {
                repeat(RESULT + 1) { i ->
                    Box(Modifier.padding(horizontal = 4.dp).size(if (i == page) 22.dp else 8.dp, 8.dp)
                        .clip(CircleShape).background(if (i == page) TealPrimary else OutlineVariant))
                }
            }
            Button(onClick = { if (!pager.isScrollInProgress) {
                if (page == RESULT) finish() else go(page + 1)
            } }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 52.dp),
                colors = actionButtonColors(), shape = CircleShape) {
                Text(stringResource(when (page) {
                    SETUP -> R.string.onboarding_start
                    RESULT -> if (plan != null) R.string.onboarding_explore else R.string.onboarding_continue
                    else -> R.string.onboarding_next
                }), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, Modifier.padding(horizontal = 18.dp).semantics { heading() }, textAlign = TextAlign.Center,
        fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.ExtraBold, color = TealPrimary)
}

@Composable
private fun Body(text: String) {
    Text(text, Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyLarge,
        color = TextOnSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Welcome(count: Int, coastArt: Painter) {
    var privacy by remember { mutableStateOf(false) }
    val bg = SurfaceBg
    val alpha = when (LocalAppColors.current) {
        DarkAppColors -> .55f
        OledAppColors -> .35f
        else -> 1f
    }
    Box(Modifier.widthIn(max = 530.dp).fillMaxWidth().aspectRatio(1.5f)) {
        Image(coastArt, null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alpha = alpha)
        // Only shade the two edges. The centre of the image needs no blending.
        val clear = bg.copy(alpha = 0f)
        Box(Modifier.fillMaxWidth().fillMaxHeight(.19f).background(Brush.verticalGradient(listOf(bg, clear))))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.21f)
            .background(Brush.verticalGradient(listOf(clear, bg))))
    }
    Title(stringResource(R.string.onboarding_1_title))
    Body(stringResource(R.string.onboarding_1_body))
    TextButton(onClick = { privacy = true }) {
        Icon(Icons.Default.Shield, null, tint = TealPrimary)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.onboarding_trust), color = TextOnSurface)
    }
    if (privacy) AlertDialog(onDismissRequest = { privacy = false },
        title = { Text(stringResource(R.string.onboarding_3_title)) },
        text = { Text(pluralStringResource(R.plurals.onboarding_3_body, count, count)) },
        confirmButton = { TextButton(onClick = { privacy = false }) { Text(stringResource(android.R.string.ok)) } })
}

@Composable
private fun Example() {
    Title(stringResource(R.string.onboarding_2_title))
    Spacer(Modifier.height(6.dp))
    Text(stringResource(R.string.onboarding_example), style = MaterialTheme.typography.titleMedium,
        color = TextOnSurface, fontWeight = FontWeight.Bold)
    // Corpus Christi in Croatia, followed by Friday leave and a weekend.
    val days = remember {
        val start = LocalDate.of(2027, 5, 27)
        listOf(DayType.PUBLIC_HOLIDAY, DayType.ANNUAL_LEAVE, DayType.WEEKEND, DayType.WEEKEND)
            .mapIndexed { i, type -> DayStripItem(start.plusDays(i.toLong()), type) }
    }
    DayTiles(days)
    Body(stringResource(R.string.onboarding_2_body))
}

@Composable
private fun DayTiles(days: List<DayStripItem>) {
    val columns = if (LocalDensity.current.fontScale > 1.15f) 2 else 4
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        days.chunked(columns).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                week.forEach { day ->
                    val (fill, ink, label) = when (day.type) {
                        DayType.PUBLIC_HOLIDAY -> Triple(AmberSecondaryContainer, AmberOnSecondaryContainer, R.string.legend_holiday)
                        DayType.ANNUAL_LEAVE -> Triple(TealPrimaryFixed, TealPrimary, R.string.onboarding_leave)
                        else -> Triple(SurfaceContainer, TextOnSurface, R.string.legend_weekend)
                    }
                    Column(Modifier.weight(1f).background(fill, RoundedCornerShape(14.dp))
                        .padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(shortWeekday(day.date).uppercase(appLocale()), color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineMedium,
                            color = ink, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(label), color = ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPage(
    country: Country, countries: List<Country>, onCountryChange: (Country) -> Unit,
    allowance: Int, onAllowanceChange: (Int) -> Unit, budget: Int
) {
    Box(Modifier.size(76.dp).background(AmberSecondaryFixed, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Tune, null, Modifier.size(36.dp), tint = AmberOnSecondaryFixed)
    }
    Title(stringResource(R.string.onboarding_4_title))
    Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.onboarding_country), fontWeight = FontWeight.Bold, color = TealPrimary)
        CountryPicker(country, countries, "", onCountryChange)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.onboarding_allowance), fontWeight = FontWeight.Bold, color = TealPrimary)
        DaysStepper(value = allowance, range = SettingsRepository.ALLOWANCE_RANGE,
            unitLabel = pluralStringResource(R.plurals.days_per_year_unit, allowance), onValueChange = onAllowanceChange)
    }
    Body(stringResource(R.string.onboarding_budget, daysText(budget)))
    Text(stringResource(R.string.onboarding_4_body), Modifier.padding(horizontal = 18.dp),
        textAlign = TextAlign.Center, color = TextOnSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Recommendation(
    plan: Opportunity?, country: Country, status: UiStatus, offline: Boolean, slow: Boolean,
    retry: () -> Unit, open: (Opportunity) -> Unit
) {
    Title(stringResource(if (status == UiStatus.UNAVAILABLE) R.string.holidays_offline_empty_title else R.string.onboarding_suggestion))
    if (offline && (status == UiStatus.EMPTY || status == UiStatus.RESULTS)) {
        Body(stringResource(R.string.offline_notice))
        OutlinedButton(onClick = retry) { Text(stringResource(R.string.action_retry)) }
    }
    when {
        plan != null -> {
            val coast = when (LocalAppColors.current) {
                DarkAppColors -> EveningCoast
                OledAppColors -> MidnightCoast
                else -> DayCoast
            }
            Surface(Modifier.padding(horizontal = 18.dp).fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                color = coast.sky, contentColor = coast.ink, border = BorderStroke(1.dp, CardBorder)) {
                Column {
                    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp)) {
                        Text(stringResource(R.string.feature_off, daysText(plan.totalDays)),
                            fontSize = 33.sp, lineHeight = 39.sp, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(R.string.feature_cost, daysText(plan.leaveDays)), fontSize = 17.sp)
                        Spacer(Modifier.height(14.dp))
                        Text(plan.dateRangeText(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Coastline(coast, null, Modifier.fillMaxWidth().height(104.dp))
                }
            }
            Text(listOf(plan.mainHolidayLabel(), country.localName()).filter { it.isNotBlank() }.joinToString(" · "),
                Modifier.padding(horizontal = 18.dp), color = TealPrimary, fontWeight = FontWeight.Bold)
            if (plan.days.size <= 4 && plan.days.none { it.type == DayType.WORKDAY }) DayTiles(plan.days)
            else com.longweekend.optimizer.ui.components.BreakVisualizerStrip(plan.days, Modifier.padding(horizontal = 16.dp))
            val dates = plan.days.filter { it.type == DayType.ANNUAL_LEAVE }
                .map { formatDate(it.date, R.string.pattern_day_month) }.joinToString(", ")
            Body(stringResource(R.string.onboarding_request, dates))
            OutlinedButton(onClick = { open(plan) }) {
                Text(stringResource(R.string.action_view_plan))
                ForwardArrow()
            }
        }
        status == UiStatus.UNAVAILABLE -> {
            Body(stringResource(R.string.holidays_offline_empty_body, country.localName()))
            OutlinedButton(onClick = retry) { Text(stringResource(R.string.action_retry)) }
        }
        status == UiStatus.EMPTY -> Body(stringResource(R.string.onboarding_no_match))
        status == UiStatus.ERROR -> {
            Body(stringResource(R.string.error_title))
            OutlinedButton(onClick = retry) { Text(stringResource(R.string.action_retry)) }
        }
        else -> {
            CircularProgressIndicator(color = TealPrimary)
            Body(stringResource(if (slow) R.string.holiday_connection_slow else R.string.home_summary_loading))
        }
    }
}
