package com.longweekend.optimizer.ui.screens.findbreak

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.longweekend.optimizer.ui.components.bookmarkMotion
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.optimizer.GuidedPick
import com.longweekend.optimizer.optimizer.PickReason
import com.longweekend.optimizer.ui.text.*
import com.longweekend.optimizer.ui.theme.*

internal val PickReason.labelRes: Int
    get() = when (this) {
        PickReason.LONGEST -> R.string.feature_longest
        PickReason.VALUE -> R.string.feature_value
        PickReason.SUMMER -> R.string.badge_summer_short
        PickReason.SOON -> R.string.coming_up
    }

@Composable
internal fun FeaturedBreak(
    pick: GuidedPick,
    arrival: State<Float>,
    scenery: State<Float>?,
    save: () -> Unit,
    open: () -> Unit
) {
    val opp = pick.plan
    val landscape = when (opp.startDate.monthValue) {
        12, 1, 2 -> Landscape.CABIN
        in 6..8 -> Landscape.COAST
        else -> Landscape.HILLS
    }
    val palette = LocalAppColors.current
    val coast = when (palette) {
        OledAppColors -> MidnightCoast
        DarkAppColors -> EveningCoast
        else -> if (pick.reason == PickReason.VALUE) TwilightCoast else when (landscape) {
            Landscape.CABIN -> WinterCoast
            Landscape.HILLS -> MeadowCoast
            Landscape.COAST -> DayCoast
        }
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = coast.sky,
        contentColor = coast.ink,
        border = if (palette == OledAppColors) BorderStroke(1.dp, CardBorder) else null
    ) {
        Box(Modifier.fillMaxWidth()) {
            Coastline(coast, scenery, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(104.dp), landscape)
            Column(Modifier.graphicsLayer {
                // The column's children do not overlap. Avoid a card-sized offscreen buffer.
                compositingStrategy = CompositingStrategy.ModulateAlpha
                translationY = 5.dp.toPx() * (1f - arrival.value)
                alpha = .72f + .28f * arrival.value
            }.padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 28.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = AmberSecondaryContainer, contentColor = AmberOnSecondaryContainer,
                        shape = RoundedCornerShape(9.dp), modifier = Modifier.weight(1f, fill = false)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val icon = when (pick.reason) {
                                PickReason.LONGEST -> Icons.Default.DateRange
                                PickReason.VALUE -> Icons.Default.StarBorder
                                PickReason.SUMMER -> Icons.Default.WbSunny
                                PickReason.SOON -> Icons.Default.Schedule
                            }
                            Icon(icon, null, Modifier.size(15.dp))
                            Text(stringResource(pick.reason.labelRes).uppercase(appLocale()),
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = save) {
                        Icon(if (opp.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            stringResource(if (opp.isSaved) R.string.cd_remove_saved else R.string.cd_save_plan),
                            modifier = bookmarkMotion(opp.id, opp.isSaved),
                            tint = coast.ink)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.feature_off, daysText(opp.totalDays)),
                    fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.feature_cost, daysText(opp.leaveDays)),
                    fontSize = 18.sp, lineHeight = 25.sp)
                Spacer(Modifier.height(26.dp))
                Text(opp.compactDates(), fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                val names = opp.holidayDays.map { it.holidayLabel(opp.countryCode) }.distinct()
                Spacer(Modifier.height(4.dp))
                Text(names.joinToString(" + "), minLines = 2, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(20.dp))
                Button(onClick = open, colors = ButtonDefaults.buttonColors(containerColor = coast.button, contentColor = coast.buttonInk),
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.action_view_plan), fontWeight = FontWeight.Bold)
                    ForwardArrow()
                }
            }
        }
    }
}

@Composable
private fun Opportunity.compactDates(short: Boolean = false): String {
    if (startDate.year != endDate.year) return dateRangeText()
    val start = if (startDate.month == endDate.month) formatDate(startDate, R.string.feature_day)
        else formatDate(startDate, R.string.pattern_day_month)
    val end = formatDate(endDate, if (short) R.string.pattern_day_month else R.string.feature_end)
    return "$start – $end"
}

@Composable
internal fun ForwardArrow() {
    Spacer(Modifier.width(10.dp))
    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp))
}

@Composable
internal fun IdeaRow(opp: Opportunity, open: () -> Unit) {
    DiscoverRow(opp.mainHolidayLabel(), stringResource(R.string.short_trade, daysText(opp.totalDays), daysText(opp.leaveDays)), open) {
        Surface(color = AmberSecondaryFixed, contentColor = AmberOnSecondaryFixed, shape = RoundedCornerShape(10.dp)) {
            Text(opp.compactDates(short = true), Modifier.width(78.dp).padding(7.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SummaryRow(icon: ImageVector, title: String, detail: String, open: () -> Unit) {
    DiscoverRow(title, detail, open) { Icon(icon, null, tint = TealPrimary) }
}

@Composable
private fun DiscoverRow(title: String, detail: String, open: () -> Unit, leading: @Composable () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = SurfaceLowest,
        contentColor = TextOnSurface, border = BorderStroke(1.dp, CardBorder)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextOnSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}
