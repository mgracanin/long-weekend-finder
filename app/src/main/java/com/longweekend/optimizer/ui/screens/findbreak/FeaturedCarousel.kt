package com.longweekend.optimizer.ui.screens.findbreak

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.optimizer.GuidedPick
import com.longweekend.optimizer.ui.theme.TealPrimary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
internal fun FeaturedCarousel(
    picks: List<GuidedPick>,
    arrival: State<Float>,
    scenery: State<Float>?,
    save: (Opportunity) -> Unit,
    open: (Opportunity) -> Unit
) {
    if (picks.isEmpty()) return
    if (picks.size == 1) {
        val pick = picks.first()
        FeaturedBreak(pick, arrival, scenery, { save(pick.plan) }, { open(pick.plan) })
        return
    }
    // Retain position across saves and detail navigation, reset for a new set of dates.
    key(picks.map { it.plan.id }) {
        val pager = rememberPagerState { picks.size }
        // Only measure the visible card when a year changes. Leave a frame
        // between off-screen layouts so a slow measure doesn't delay the next one.
        var neighbours by remember { mutableIntStateOf(0) }
        LaunchedEffect(pager) {
            while (neighbours < picks.lastIndex) {
                if (neighbours > 0) withFrameNanos { }
                withFrameNanos { }
                snapshotFlow {
                    arrival.value == 1f && (scenery == null || scenery.value == 1f) &&
                        !pager.isScrollInProgress
                }.first { it }
                neighbours++
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth(),
                beyondViewportPageCount = neighbours,
                pageSpacing = 12.dp,
                verticalAlignment = Alignment.Top
            ) { page ->
                val pick = picks[page]
                FeaturedBreak(pick, arrival, scenery, { save(pick.plan) }, { open(pick.plan) })
            }
            CarouselControls(pager)
        }
    }
}

// Limit page changes to the controls. Update once the gesture has settled.
@Composable
private fun CarouselControls(pager: PagerState) {
    val scope = rememberCoroutineScope()
    val current = pager.settledPage
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(enabled = current > 0, onClick = {
            scope.launch { pager.animateScrollToPage(current - 1) }
        }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.feature_previous))
        }
        Row(Modifier.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(pager.pageCount) { index ->
                val active = index == current
                Spacer(Modifier.size(if (active) 20.dp else 6.dp, 6.dp)
                    .background(TealPrimary.copy(alpha = if (active) 1f else .3f), CircleShape))
            }
        }
        IconButton(enabled = current < pager.pageCount - 1, onClick = {
            scope.launch { pager.animateScrollToPage(current + 1) }
        }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.feature_next))
        }
    }
}
