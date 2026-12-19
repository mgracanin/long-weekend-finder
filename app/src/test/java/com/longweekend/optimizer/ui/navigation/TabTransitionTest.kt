package com.longweekend.optimizer.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabTransitionTest {
    @Test
    fun switchesBetweenDifferentTabsInBothDirections() {
        for (discover in listOf(Screen.Discover, Screen.Suggested)) {
            for (peer in listOf(Screen.Holidays, Screen.Saved)) {
                assertTrue(isTabSwitch(discover.route, peer.route))
                assertTrue(isTabSwitch(peer.route, discover.route))
            }
        }
        assertTrue(isTabSwitch(Screen.Holidays.route, Screen.Saved.route))
        assertTrue(isTabSwitch(Screen.Saved.route, Screen.Holidays.route))
    }

    @Test
    fun preservesNavigationWithinDiscoverAndToFocusedScreens() {
        assertFalse(isTabSwitch(Screen.Discover.route, Screen.Suggested.route))
        assertFalse(isTabSwitch(Screen.Suggested.route, Screen.Discover.route))
        for (tab in listOf(Screen.Discover, Screen.Suggested, Screen.Holidays, Screen.Saved)) {
            assertFalse(isTabSwitch(tab.route, tab.route))
            for (route in listOf(null, Screen.Detail.route, Screen.Profile.route)) {
                assertFalse(isTabSwitch(tab.route, route))
                assertFalse(isTabSwitch(route, tab.route))
            }
        }
    }
}
