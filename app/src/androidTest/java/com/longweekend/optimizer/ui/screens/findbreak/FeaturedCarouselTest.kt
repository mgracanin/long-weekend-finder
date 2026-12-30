package com.longweekend.optimizer.ui.screens.findbreak

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.optimizer.GuidedPick
import com.longweekend.optimizer.optimizer.PickReason
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FeaturedCarouselTest {
    @get:Rule val compose = createComposeRule()

    private val status = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    private val arrival = mutableStateOf(1f)
    private val picks = PickReason.entries.mapIndexed { index, reason ->
        val date = LocalDate.of(2028, index + 1, 1)
        GuidedPick(Opportunity("plan$index", 4, 1, 1, date, date.plusDays(3), emptyList()), reason)
    }

    private fun show(count: Int, language: String = "en", save: (Opportunity) -> Unit = {}) {
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(language)) }
            val context = LocalContext.current.createConfigurationContext(config)
            CompositionLocalProvider(LocalConfiguration provides config, LocalResources provides context.resources) {
                FeaturedCarousel(picks.take(count), arrival, null, save, {})
            }
        }
    }

    private fun saveVisibleCard(label: String) {
        // The pager preloads adjacent cards outside the viewport.
        val saves = compose.onAllNodesWithContentDescription(label)
        saves.fetchSemanticsNodes().indices.map { saves[it] }.single { it.isDisplayed() }.performClick()
    }

    @Test fun singlePickHasNoPagerOrLiveAnnouncement() {
        show(1)
        compose.onNodeWithText("LONGEST BREAK").assertIsDisplayed()
        compose.onNode(status).assertDoesNotExist()
        compose.onNodeWithContentDescription("Next recommendation").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous recommendation").assertDoesNotExist()
    }

    @Test fun arrowUpdatesOneStatusAndSaveTargetsTheSettledPlan() {
        var saved: Opportunity? = null
        show(2) { saved = it }
        compose.onNode(status).assertContentDescriptionEquals("Recommendation 1 of 2. Longest break")
        compose.onNodeWithContentDescription("Previous recommendation").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next recommendation").performClick()
        compose.onNode(status).assertContentDescriptionEquals("Recommendation 2 of 2. Best value")
        compose.onNodeWithContentDescription("Next recommendation").assertIsNotEnabled()
        saveVisibleCard("Save plan")
        compose.runOnIdle { assertEquals(picks[1].plan, saved) }
        compose.onNodeWithContentDescription("Previous recommendation").performClick()
        compose.onNode(status).assertContentDescriptionEquals("Recommendation 1 of 2. Longest break")
    }

    @Test fun bookmarkAndStateRestorationKeepTheSecondPosition() {
        val restoration = StateRestorationTester(compose)
        val items = mutableStateOf(picks)
        restoration.setContent {
            FeaturedCarousel(items.value, arrival, null, save = { plan ->
                items.value = items.value.map {
                    if (it.plan.id == plan.id) it.copy(plan = plan.copy(isSaved = true)) else it
                }
            }, open = {})
        }
        compose.onNode(hasScrollAction()).performTouchInput { swipeLeft() }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val second = context.getString(R.string.feature_position, 2, 4, context.getString(R.string.feature_value))
        compose.onNode(status).assertContentDescriptionEquals(second)
        saveVisibleCard(context.getString(R.string.cd_save_plan))
        compose.runOnIdle { assertEquals(listOf(false, true, false, false), items.value.map { it.plan.isSaved }) }
        compose.onNode(status).assertContentDescriptionEquals(second)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(status).assertContentDescriptionEquals(second)
    }

    @Test fun croatianSwipeReadsPositionAndReason() {
        show(4, "hr")
        compose.onNode(status).assertContentDescriptionEquals("Prijedlog 1 od 4. Najviše slobodnih dana")
        compose.onNode(hasScrollAction()).performTouchInput { swipeLeft() }
        compose.onNode(status).assertContentDescriptionEquals("Prijedlog 2 od 4. Najbolji omjer")
    }
}
