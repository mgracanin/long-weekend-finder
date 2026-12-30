package com.longweekend.optimizer.ui.screens.saved

import com.longweekend.optimizer.ui.LocalToday
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.longweekend.optimizer.ui.report.PdfExportDialog
import com.longweekend.optimizer.ui.report.rememberPdfExport
import androidx.compose.runtime.rememberCoroutineScope
import com.longweekend.optimizer.ui.report.yearReport
import com.longweekend.optimizer.ui.report.writeYearReport
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import com.longweekend.optimizer.ui.share.planShare
import com.longweekend.optimizer.ui.share.sharePlan
import com.longweekend.optimizer.model.Country
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.longweekend.optimizer.R
import com.longweekend.optimizer.ui.text.appLocale
import com.longweekend.optimizer.ui.text.daysText
import com.longweekend.optimizer.model.SavedPlan
import com.longweekend.optimizer.model.plannedDates
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.longweekend.optimizer.ui.text.dateRangeText
import com.longweekend.optimizer.ui.text.formatDate
import com.longweekend.optimizer.ui.text.localName
import com.longweekend.optimizer.ui.text.title
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.ui.components.BreakVisualizerStrip
import com.longweekend.optimizer.ui.components.LongWeekendTopBar
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel

@Composable
fun SavedPlansScreen(
    viewModel: MainViewModel,
    onNavigateToDetail: (Opportunity) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToDiscover: () -> Unit
) {
    val currentYear = LocalToday.current.year
    val savedPlans by viewModel.savedPlans.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val allowance by viewModel.annualAllowance.collectAsStateWithLifecycle()
    val firstWorkday by viewModel.firstWorkday.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val plansByYear = remember(savedPlans) {
        savedPlans.sortedBy { it.opportunity.startDate }.flatMap { plan ->
            (plan.opportunity.startDate.year..plan.opportunity.endDate.year).map { year -> year to plan }
        }.groupBy({ it.first }, { it.second }).toSortedMap()
    }
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    var choice by rememberSaveable { mutableStateOf<Int?>(null) }
    val year = choice?.takeIf { it in plansByYear }
        ?: selectedYear.takeIf { it in plansByYear }
        ?: plansByYear.keys.firstOrNull { it >= currentYear }
        ?: plansByYear.keys.lastOrNull()
    val plans = year?.let { plansByYear[it] }.orEmpty()
    val export = rememberPdfExport()
    // The localised report formats every plan, including dates for off-screen rows.
    var reportRequested by remember(year) { mutableStateOf(false) }
    if (year != null && reportRequested) {
        val code = plans.groupingBy { it.opportunity.countryCode.orEmpty() }.eachCount().maxByOrNull { it.value }?.key.orEmpty()
        val countryName = Country.forCode(code)?.localName() ?: plans.first().opportunity.countryName.orEmpty()
        val report = yearReport(year, plans, countryName, allowance, firstWorkday)
        LaunchedEffect(year) {
            val holidays = runCatching { viewModel.publicHolidayDates(code, year) }.getOrDefault(emptySet())
            export.start { context.writeYearReport(report.copy(publicHolidays = report.publicHolidays + holidays)) }
            reportRequested = false
        }
    }
    val (planned, ideas) = remember(plans) { plans.partition { it.planned } }
    val messages = remember { SnackbarHostState() }
    val removed = stringResource(R.string.saved_removed)
    val undo = stringResource(R.string.saved_undo)
    val remove: (SavedPlan) -> Unit = { plan ->
        viewModel.toggleSavePlan(plan.opportunity)
        scope.launch {
            if (messages.showSnackbar(removed, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                viewModel.restoreSavedPlan(plan)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        topBar = {
            LongWeekendTopBar(
                title = stringResource(R.string.nav_saved),
                subtitle = null,
                countryBadge = savedPlans.size.toString(),
                action = if (year == null) null else ({
                    IconButton(onClick = { reportRequested = true },
                        modifier = Modifier.padding(end = 6.dp).background(TealPrimaryFixed, CircleShape)) {
                        Icon(Icons.Default.PictureAsPdf, stringResource(R.string.report_action), tint = TealPrimary)
                    }
                }),
                onProfileClick = onNavigateToProfile
            )
        },
        containerColor = SurfaceBg
    ) { padding ->
        PdfExportDialog(export)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (savedPlans.isEmpty()) item(key = "empty") {
                // Empty saved state
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.BookmarkBorder, null, tint = TextOnSurfaceVariant, modifier = Modifier.size(36.dp))
                    }
                    Text(
                        text = stringResource(R.string.saved_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TealPrimary
                    )
                    Text(
                        text = stringResource(R.string.saved_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextOnSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onNavigateToDiscover,
                        colors = actionButtonColors(),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Explore, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_explore), style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else if (year != null) {
                item(key = "summary") {
                    LeaveSummary(year, plansByYear.keys, allowance, plans.plannedDates(year).size) { choice = it }
                }
                for ((heading, group) in listOf(R.string.report_planned to planned, R.string.saved_ideas to ideas)) {
                    if (group.isEmpty()) continue
                    item(key = heading) {
                        Text(stringResource(heading), Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TealPrimary)
                    }
                    items(group, key = { it.opportunity.id }, contentType = { "plan" }) { plan ->
                        PlanCard(plan, viewModel, onNavigateToDetail, remove)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanCard(
    plan: SavedPlan, viewModel: MainViewModel,
    onNavigateToDetail: (Opportunity) -> Unit, remove: (SavedPlan) -> Unit
) {
    val context = LocalContext.current
    val opp = plan.opportunity
    var expanded by rememberSaveable(opp.id) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val country = Country.forCode(opp.countryCode.orEmpty())
    val location = country?.let { "${it.flagEmoji} ${it.localName()}" } ?: opp.countryName
    val expandLabel = stringResource(if (expanded) R.string.saved_collapse else R.string.saved_expand)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = expandLabel) { expanded = !expanded }
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(opp.title(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = TextOnSurface)
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(if (plan.planned) Icons.Default.MoreVert else Icons.Default.BookmarkBorder,
                            stringResource(R.string.saved_options), tint = TextOnSurfaceVariant)
                    }
                    if (menu) {
                        val share = planShare(opp, country?.localName() ?: opp.countryName.orEmpty())
                        val shareTitle = stringResource(R.string.share_chooser_title)
                        DropdownMenu(expanded = true, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(shareTitle) },
                                leadingIcon = { Icon(Icons.Default.Share, null) },
                                onClick = { menu = false; context.sharePlan(share, shareTitle) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.cd_remove), color = ErrorRed) },
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = ErrorRed) },
                                onClick = { menu = false; remove(plan) })
                        }
                    }
                }
            }
            Text(listOfNotNull(location, opp.dateRangeText()).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.saved_trade, daysText(opp.totalDays), daysText(opp.leaveDays)),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold, color = TealPrimary)
                if (!plan.planned) ExpandIcon(expanded)
            }
            if (plan.planned && plan.checklistItems.isNotEmpty()) {
                val count = plan.checklistItems.count { it.isChecked }
                val total = plan.checklistItems.size
                LinearProgressIndicator(progress = { count.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 6.dp, bottom = 6.dp).height(6.dp),
                    color = TealPrimary, trackColor = TealPrimaryFixed)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.checklist_progress, count, total), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant)
                    ExpandIcon(expanded)
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = plan.planned,
                        role = Role.Switch,
                        onValueChange = { viewModel.setPlanned(opp.id, it) }
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.count_planned), Modifier.weight(1f), color = TextOnSurface)
                    Switch(checked = plan.planned, onCheckedChange = null)
                }
                BreakVisualizerStrip(days = opp.days)

                // Checkable submission checklist items
                if (plan.checklistItems.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceContainerLow)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.checklist_progress, plan.checklistItems.count { it.isChecked }, plan.checklistItems.size),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )

                        plan.checklistItems.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(item.isChecked, role = Role.Checkbox) { checked ->
                                        viewModel.updateChecklistItem(opp.id, item.date, checked)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(24.dp),
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = TealPrimary,
                                        checkmarkColor = TealOnPrimary
                                    )
                                )
                                Text(
                                    text = formatDate(item.date, R.string.pattern_full_date).replaceFirstChar { it.titlecase(appLocale()) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.isChecked) TextOnSurface else TextOnSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onNavigateToDetail(opp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    colors = actionButtonColors(),
                    shape = CircleShape
                ) {
                    Text(stringResource(R.string.action_view_full_plan), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ExpandIcon(expanded: Boolean) {
    Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
        null, Modifier.padding(horizontal = 10.dp), tint = TextOnSurfaceVariant)
}

@Composable
private fun LeaveSummary(year: Int, years: Set<Int>, allowance: Int, used: Int, select: (Int) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val left = allowance - used
    val accent = if (left < 0) ErrorRed else androidx.compose.ui.graphics.lerp(AmberSecondaryContainer, AmberSecondary, 0.38f)
    val teal = TealPrimary
    val stack = LocalDensity.current.fontScale > 1.15f
    Column(Modifier.fillMaxWidth().background(TealPrimaryFixed, RoundedCornerShape(18.dp))
        .padding(horizontal = 16.dp, vertical = 12.dp)) {
        Box {
            Row(Modifier.then(if (years.size > 1) Modifier.heightIn(min = 48.dp).clickable { menu = true } else Modifier),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.saved_annual, year), Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = teal)
                if (years.size > 1) Icon(Icons.Default.KeyboardArrowDown, null, tint = teal)
            }
            if (menu) DropdownMenu(expanded = true, onDismissRequest = { menu = false }) {
                years.forEach { value ->
                    DropdownMenuItem(text = { Text(value.toString()) }, onClick = { menu = false; select(value) })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val description = stringResource(if (left < 0) R.string.planned_over else R.string.planned_left, kotlin.math.abs(left))
            Box(Modifier.size(if (stack) 88.dp else 104.dp).clearAndSetSemantics { contentDescription = description },
                contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                    val stroke = Stroke(10.dp.toPx())
                    drawCircle(teal, style = stroke)
                    drawArc(accent, -90f, 360f * used.coerceAtMost(allowance) / allowance.coerceAtLeast(1),
                        useCenter = false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(kotlin.math.abs(left).toString(), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, color = if (left < 0) ErrorRed else teal)
                    if (!stack) Text(stringResource(if (left < 0) R.string.saved_over else R.string.saved_remaining),
                        fontSize = 11.sp, color = TextOnSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stack) Text(description, color = teal, fontWeight = FontWeight.Bold)
                BudgetRow(R.string.saved_total, allowance, teal, stack)
                BudgetRow(R.string.report_planned, used, accent, stack)
            }
        }
        if (left < 0) Text(stringResource(R.string.planned_warning), Modifier.padding(top = 8.dp), color = ErrorRed)
    }
}

@Composable
private fun BudgetRow(label: Int, value: Int, color: androidx.compose.ui.graphics.Color, stack: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant)
        if (!stack) Text(daysText(value), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextOnSurface)
    }
    if (stack) Text(daysText(value), color = TextOnSurface, fontWeight = FontWeight.Bold)
}
