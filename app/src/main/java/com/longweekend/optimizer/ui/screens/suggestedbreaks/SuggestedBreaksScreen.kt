@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)

package com.longweekend.optimizer.ui.screens.suggestedbreaks

import com.longweekend.optimizer.ui.components.bookmarkMotion
import androidx.compose.foundation.BorderStroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.longweekend.optimizer.R
import com.longweekend.optimizer.ui.text.BreakHighlights
import com.longweekend.optimizer.ui.text.badgeTitle
import com.longweekend.optimizer.ui.text.suggestionDates
import com.longweekend.optimizer.ui.text.daysText
import com.longweekend.optimizer.ui.screens.findbreak.BreakFilterSheet
import com.longweekend.optimizer.ui.screens.findbreak.label
import com.longweekend.optimizer.ui.screens.findbreak.periodLabel
import com.longweekend.optimizer.ui.text.includedHolidayLabels
import com.longweekend.optimizer.ui.text.localName
import com.longweekend.optimizer.ui.text.title
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.ui.components.BreakLegend
import com.longweekend.optimizer.ui.components.BreakVisualizerStrip
import com.longweekend.optimizer.ui.components.LongWeekendTopBar
import com.longweekend.optimizer.ui.report.HolidayCalendarButton
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel
import com.longweekend.optimizer.viewmodel.SortOrder
import com.longweekend.optimizer.viewmodel.UiStatus

@Composable
fun SuggestedBreaksScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (Opportunity) -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val leaveBudget by viewModel.leaveBudget.collectAsStateWithLifecycle()
    val annualAllowance by viewModel.annualAllowance.collectAsStateWithLifecycle()
    val opportunities by viewModel.opportunities.collectAsStateWithLifecycle()
    val slow by viewModel.slowSearch.collectAsStateWithLifecycle()
    val uiStatus by viewModel.uiStatus.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val firstWorkday by viewModel.firstWorkday.collectAsStateWithLifecycle()
    val dates by viewModel.searchDates.collectAsStateWithLifecycle()
    val selectedSeason by viewModel.selectedSeason.collectAsStateWithLifecycle()
    val isOfflineData by viewModel.offlineSearch.collectAsStateWithLifecycle()

    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) {
        BreakFilterSheet(viewModel, includeLocation = true, onDismiss = { editing = false })
    }
    val highlights = remember(opportunities) { BreakHighlights(opportunities) }

    Scaffold(
        topBar = {
            LongWeekendTopBar(
                title = stringResource(R.string.app_name),
                subtitle = null,
                countryBadge = selectedCountry.countryCode,
                showBackButton = true,
                onBackClick = onNavigateBack,
                onProfileClick = onNavigateToProfile
            )
        },
        containerColor = SurfaceBg
    ) { padding ->
        // Lazy so only the cards on screen are composed; a long result list would otherwise
        // be built and measured all at once
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "summary", contentType = "summary") {
                Surface(
                    color = SurfaceLowest,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            Modifier.weight(1f).padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SummaryPill(SurfaceContainer) {
                                Text(selectedCountry.flagEmoji, fontSize = 12.sp)
                                Text(selectedCountry.localName(), color = TealPrimary, fontWeight = FontWeight.Bold)
                            }
                            SummaryPill(SurfaceContainer) { Text(dates?.label() ?: "$selectedYear", color = TextOnSurfaceVariant) }
                            SummaryPill(AmberSecondaryFixed) {
                                Text(stringResource(R.string.max_leave, daysText(leaveBudget)),
                                    color = AmberOnSecondaryFixed, fontWeight = FontWeight.Bold)
                            }
                            SummaryPill(SurfaceContainer) {
                                Text(stringResource(if (firstWorkday == DayOfWeek.SUNDAY)
                                    R.string.summary_week_sunday else R.string.summary_week_monday),
                                    color = TextOnSurfaceVariant)
                            }
                            if (selectedSeason != "any") {
                                SummaryPill(SelectedFill) { Text(periodLabel(selectedSeason), color = OnSelectedFill) }
                            }
                        }
                        TextButton(onClick = { editing = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Icon(Icons.Default.Edit, null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_edit), style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold, color = TealPrimary)
                        }
                    }
                }
            }

            // Offline notice applies to results and to "no results" alike
            if (isOfflineData && (uiStatus == UiStatus.RESULTS || uiStatus == UiStatus.EMPTY)) item(key = "offline") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberSecondaryFixed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CloudOff, null, tint = AmberOnSecondaryFixed, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.offline_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnSecondaryFixed,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.refresh() }) {
                            Text(stringResource(R.string.action_retry), color = TealPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Render view depending on State
            when (uiStatus) {
                UiStatus.RESULTS -> {
                    // These controls always appear together. Share one lazy item so that
                    // each row doesn't require a separate subcomposition during navigation.
                    item(key = "header", contentType = "header") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Header & Counter
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.suggested_title),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TealPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .background(TealPrimaryFixed, CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = pluralStringResource(R.plurals.opportunities_count, opportunities.size, opportunities.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TealOnPrimaryFixed
                                    )
                                }
                            }

                            // Sorting Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SortChip(
                                    label = stringResource(R.string.sort_longest),
                                    icon = Icons.Default.HourglassTop,
                                    isSelected = sortOrder == SortOrder.LONGEST_BREAK,
                                    onClick = { viewModel.setSortOrder(SortOrder.LONGEST_BREAK) }
                                )
                                SortChip(
                                    label = stringResource(R.string.sort_fewest),
                                    icon = Icons.Default.Savings,
                                    isSelected = sortOrder == SortOrder.FEWEST_LEAVE_DAYS,
                                    onClick = { viewModel.setSortOrder(SortOrder.FEWEST_LEAVE_DAYS) }
                                )
                                SortChip(
                                    label = stringResource(R.string.sort_upcoming),
                                    icon = Icons.Default.Event,
                                    isSelected = sortOrder == SortOrder.UPCOMING_FIRST,
                                    onClick = { viewModel.setSortOrder(SortOrder.UPCOMING_FIRST) }
                                )
                            }

                            // One colour key for every card's day strip
                            BreakLegend()
                        }
                    }

                    // Opportunities List
                    items(opportunities, key = { it.id }, contentType = { "opportunity" }) { opp ->
                        OpportunityFeedCard(
                            opportunity = opp,
                            badge = opp.badgeTitle(highlights),
                            onViewPlan = { onNavigateToDetail(opp) },
                            onToggleBookmark = { viewModel.toggleSavePlan(opp) }
                        )
                    }

                    // Extra leave cannot extend a break beyond the chosen dates.
                    val suggestedBudget = (leaveBudget + 3).coerceAtMost(annualAllowance)
                    if (dates == null && suggestedBudget > leaveBudget) item(key = "upsell") { Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(AmberSecondaryFixed, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.FlightTakeoff, null, tint = AmberOnSecondaryFixed, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = stringResource(R.string.upsell_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                            Text(
                                text = stringResource(R.string.upsell_body, suggestedBudget, annualAllowance),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextOnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Button(
                                onClick = { viewModel.setLeaveBudget(suggestedBudget) },
                                colors = actionButtonColors(),
                                shape = CircleShape
                            ) {
                                Text(stringResource(R.string.upsell_action, suggestedBudget), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } }

                    // The year's holidays to print or send alongside the chosen breaks
                    item(key = "calendar") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            HolidayCalendarButton(viewModel)
                        }
                    }

                    item(key = "disclaimer") {
                        Text(
                            text = stringResource(R.string.disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextOnSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                        )
                    }
                }

                UiStatus.LOADING -> item(key = "loading") {
                    // Loading Skeleton View
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = TealPrimary,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.loading_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TealPrimary
                                    )
                                    Text(
                                        text = if (slow) stringResource(R.string.holiday_connection_slow)
                                        else stringResource(R.string.loading_body, selectedCountry.localName(), selectedYear),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextOnSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Skeleton Card 1
                        SkeletonCard()
                        SkeletonCard()
                    }
                }

                UiStatus.EMPTY -> item(key = "empty") {
                    // Empty State View
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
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
                            Icon(Icons.Default.CalendarMonth, null, tint = TextOnSurfaceVariant, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = stringResource(R.string.empty_title),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                        Text(
                            text = if (dates != null) {
                                stringResource(R.string.dates_empty)
                            } else if (viewModel.seasonHasPassed(selectedSeason, selectedYear)) {
                                stringResource(R.string.empty_season_passed, selectedYear, selectedYear + 1)
                            } else {
                                pluralStringResource(R.plurals.empty_body, leaveBudget, leaveBudget, selectedCountry.localName())
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextOnSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.empty_tips_title), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TealPrimary)
                                Text(stringResource(R.string.empty_tip_more_days, annualAllowance), style = MaterialTheme.typography.bodySmall, color = TextOnSurfaceVariant)
                                if (dates == null) Text(stringResource(R.string.empty_tip_flexible), style = MaterialTheme.typography.bodySmall, color = TextOnSurfaceVariant)
                            }
                        }

                        Button(
                            onClick = { viewModel.resetFilters() },
                            colors = actionButtonColors(),
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_reset_filters), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                UiStatus.UNAVAILABLE, UiStatus.ERROR -> item(key = "error") {
                    val unavailable = uiStatus == UiStatus.UNAVAILABLE
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(ErrorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(if (unavailable) Icons.Default.CloudOff else Icons.Default.ErrorOutline, null, tint = OnErrorContainer, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = stringResource(if (unavailable) R.string.holidays_offline_empty_title else R.string.error_title),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimary
                        )
                        Text(
                            text = if (unavailable) stringResource(R.string.holidays_offline_empty_body, selectedCountry.localName())
                                else stringResource(R.string.error_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextOnSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Button(
                            onClick = { viewModel.refresh() },
                            colors = actionButtonColors(),
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_try_again), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.SortChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .weight(1f)
            .clip(CircleShape)
            .selectable(selected = isSelected, onClick = onClick),
        color = if (isSelected) SelectedFill else SurfaceLowest,
        border = if (isSelected) null else BorderStroke(1.dp, CardBorder),
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) OnSelectedFill else TextOnSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) OnSelectedFill else TextOnSurfaceVariant
            )
        }
    }
}

@Composable
private fun OpportunityFeedCard(
    opportunity: Opportunity,
    badge: String,
    onViewPlan: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    Card(
        onClick = onViewPlan,
        colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Category badge only: the numbers are in the stats row below
            Row(
                modifier = Modifier
                    .background(AmberSecondaryContainer, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = AmberOnSecondaryContainer, modifier = Modifier.size(14.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AmberOnSecondaryContainer,
                    maxLines = 1
                )
            }

            // Title & Dates
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = opportunity.suggestionDates(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TealPrimary
                )
                Text(
                    text = opportunity.title(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextOnSurfaceVariant
                )
            }

            // Wrap at larger font scales rather than clipping the last statistic.
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceContainerLow, RoundedCornerShape(10.dp))
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                itemVerticalAlignment = Alignment.Bottom,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatColumn(number = "${opportunity.totalDays}", label = stringResource(R.string.stat_total_days), color = TealPrimary)
                StatColumn(number = "${opportunity.leaveDays}", label = stringResource(R.string.stat_annual_leave), color = AmberSecondary)
                StatColumn(secondary = true, number = "${opportunity.publicHolidaysCount}", label = stringResource(R.string.stat_public_holidays), color = TealPrimaryContainer)
                // Gain in a quiet colour: useful context, not a headline
                StatColumn(secondary = true, number = stringResource(R.string.stat_gain_value, opportunity.gainPercent), label = stringResource(R.string.stat_gain), color = TextOnSurfaceVariant)
            }

            // Included Holidays Tags
            if (opportunity.holidayDays.isNotEmpty()) {
                // Wraps so long holiday names are shown in full instead of scrolling off the card
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.includes),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextOnSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    opportunity.includedHolidayLabels().forEach { hName ->
                        Row(
                            modifier = Modifier
                                .background(AmberSecondaryFixed, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(5.dp).background(AmberSecondary, CircleShape))
                            Text(
                                text = hName,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberOnSecondaryFixed
                            )
                        }
                    }
                }
            }

            // Visual Strip
            BreakVisualizerStrip(days = opportunity.days, showHeader = false)

            // Card Action Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onViewPlan,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    colors = actionButtonColors(),
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.action_view_plan), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(16.dp))
                    }
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(SurfaceContainer)
                ) {
                    Icon(
                        imageVector = if (opportunity.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = stringResource(if (opportunity.isSaved) R.string.cd_remove_saved else R.string.cd_save_plan),
                        modifier = bookmarkMotion(opportunity.id, opportunity.isSaved),
                        tint = if (opportunity.isSaved) AmberSecondary else TealPrimary
                    )
                }
            }
        }
    }
}

/** Align the summary pills while allowing larger system fonts. */
@Composable
private fun SummaryPill(background: Color, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 26.dp)
            .background(background, CircleShape)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelSmall) { content() }
    }
}

@Composable
private fun StatColumn(number: String, label: String, color: Color, secondary: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = number,
            style = if (secondary) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextOnSurfaceVariant
        )
    }
}

@Composable
private fun SkeletonCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceLowest),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.size(width = 140.dp, height = 20.dp).clip(CircleShape).background(SurfaceContainerHigh))
            Box(modifier = Modifier.size(width = 220.dp, height = 26.dp).clip(RoundedCornerShape(6.dp)).background(SurfaceContainerHigh))
            Box(modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceContainerLow))
            Box(modifier = Modifier.fillMaxWidth().height(42.dp).clip(CircleShape).background(SurfaceContainerHigh))
        }
    }
}
