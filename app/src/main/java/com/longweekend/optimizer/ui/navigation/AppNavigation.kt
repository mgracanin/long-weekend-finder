package com.longweekend.optimizer.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import androidx.compose.ui.res.stringResource
import com.longweekend.optimizer.R
import com.longweekend.optimizer.model.Opportunity
import com.longweekend.optimizer.ui.screens.findbreak.FindABreakScreen
import com.longweekend.optimizer.ui.screens.holidays.HolidayCalendarScreen
import com.longweekend.optimizer.ui.screens.onboarding.OnboardingScreen
import com.longweekend.optimizer.ui.screens.plandetails.PlanDetailsScreen
import com.longweekend.optimizer.ui.screens.profile.ProfileScreen
import com.longweekend.optimizer.ui.screens.saved.SavedPlansScreen
import com.longweekend.optimizer.ui.screens.suggestedbreaks.SuggestedBreaksScreen
import com.longweekend.optimizer.ui.theme.*
import com.longweekend.optimizer.viewmodel.MainViewModel

sealed class Screen(val route: String) {
    object Discover : Screen("discover")
    object Suggested : Screen("suggested")
    object Detail : Screen("detail")
    object Saved : Screen("saved")
    object Profile : Screen("profile")
    object Holidays : Screen("holidays")
}

private fun bottomTab(route: String?): Screen? = when (route) {
    Screen.Discover.route, Screen.Suggested.route -> Screen.Discover
    Screen.Holidays.route -> Screen.Holidays
    Screen.Saved.route -> Screen.Saved
    else -> null
}

internal fun isTabSwitch(from: String?, to: String?): Boolean {
    val source = bottomTab(from) ?: return false
    val target = bottomTab(to) ?: return false
    return source != target
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.switchesTabs() =
    isTabSwitch(initialState.destination.route, targetState.destination.route)

@Composable
fun AppNavigation(
    viewModel: MainViewModel
) {
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
    var showFirstPlan by remember { mutableStateOf(false) }
    if (!onboardingDone) {
        OnboardingScreen(viewModel) { plan ->
            viewModel.selectOpportunity(plan)
            showFirstPlan = true
        }
        return
    }

    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val navController = rememberNavController()
    LaunchedEffect(showFirstPlan) {
        if (showFirstPlan) {
            navController.navigate(Screen.Detail.route)
            showFirstPlan = false
        }
    }
    // Switching tabs keeps each tab's place; tapping the tab you're on goes back to its start
    val openTab: (String, Boolean) -> Unit = { route, isCurrent ->
        if (isCurrent) {
            navController.popBackStack(route, inclusive = false)
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openDetail: (Opportunity) -> Unit = { opp ->
        viewModel.selectOpportunity(opp)
        navController.navigate(Screen.Detail.route)
    }
    val openProfile: () -> Unit = {
        navController.navigate(Screen.Profile.route) { launchSingleTop = true }
    }

    Scaffold(
        // Each destination already paints its own opaque surface.
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = TextOnSurface,
        // Each screen's top bar pads for the status bar itself; this scaffold only handles the bottom
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            val entry by navController.currentBackStackEntryAsState()
            val tab = bottomTab(entry?.destination?.route)
            if (tab != null) {
                // Flat bar with a hairline on top, matching the cards
                val divider = CardBorder
                NavigationBar(
                    containerColor = SurfaceLowest,
                    tonalElevation = 0.dp,
                    modifier = Modifier.drawBehind {
                        drawLine(divider, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                    }
                ) {
                    val isDiscover = tab == Screen.Discover
                    NavigationBarItem(
                        selected = isDiscover,
                        onClick = { openTab(Screen.Discover.route, isDiscover) },
                        icon = {
                            Icon(
                                imageVector = if (isDiscover) Icons.Default.Explore else Icons.Outlined.Explore,
                                contentDescription = stringResource(R.string.nav_discover),
                                tint = if (isDiscover) TealPrimary else TextOnSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                stringResource(R.string.nav_discover),
                                color = if (isDiscover) TealPrimary else TextOnSurfaceVariant,
                                fontWeight = if (isDiscover) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = TealPrimaryFixed.copy(alpha = 0.5f)
                        )
                    )

                    val isHolidays = tab == Screen.Holidays
                    NavigationBarItem(
                        selected = isHolidays,
                        onClick = { openTab(Screen.Holidays.route, isHolidays) },
                        icon = {
                            Icon(
                                imageVector = if (isHolidays) Icons.Default.CalendarMonth else Icons.Outlined.CalendarMonth,
                                contentDescription = stringResource(R.string.cd_nav_holidays),
                                tint = if (isHolidays) TealPrimary else TextOnSurfaceVariant
                            )
                        },
                        label = {
                            Text(
                                stringResource(R.string.nav_holidays),
                                color = if (isHolidays) TealPrimary else TextOnSurfaceVariant,
                                fontWeight = if (isHolidays) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = TealPrimaryFixed.copy(alpha = 0.5f)
                        )
                    )

                    val isSaved = tab == Screen.Saved
                    NavigationBarItem(
                        selected = isSaved,
                        onClick = { openTab(Screen.Saved.route, isSaved) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    val savedPlans by viewModel.savedPlans.collectAsStateWithLifecycle()
                                    if (savedPlans.isNotEmpty()) {
                                        Badge(
                                            containerColor = AmberSecondary,
                                            contentColor = AmberOnSecondary
                                        ) {
                                            Text("${savedPlans.size}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(R.string.nav_saved),
                                    tint = if (isSaved) TealPrimary else TextOnSurfaceVariant
                                )
                            }
                        },
                        label = {
                            Text(
                                stringResource(R.string.nav_saved),
                                color = if (isSaved) TealPrimary else TextOnSurfaceVariant,
                                fontWeight = if (isSaved) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = TealPrimaryFixed.copy(alpha = 0.5f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Discover.route,
            // Consume what this scaffold already padded so the screens' own scaffolds don't pad it again
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            // The bar animates selection. Avoid compositing two full screens on a tab switch.
            // NavHost uses these same transitions for pops unless a destination overrides them.
            enterTransition = {
                // Only the detail screen animates over its parent, including on Back.
                if (switchesTabs() || initialState.destination.route == Screen.Detail.route) {
                    EnterTransition.None
                } else fadeIn(tween(SCREEN_FADE_IN_MS))
            },
            exitTransition = {
                if (switchesTabs() || targetState.destination.route == Screen.Detail.route) {
                    ExitTransition.None
                } else fadeOut(tween(SCREEN_FADE_OUT_MS))
            }
        ) {
            composable(Screen.Discover.route) {
                FindABreakScreen(
                    viewModel = viewModel,
                    onHolidays = { openTab(Screen.Holidays.route, false) },
                    onSaved = { openTab(Screen.Saved.route, false) },
                    onNavigateToSuggested = {
                        navController.navigate(Screen.Suggested.route)
                    },
                    onNavigateToDetail = openDetail,
                    onNavigateToProfile = openProfile
                )
            }

            composable(Screen.Suggested.route) {
                SuggestedBreaksScreen(
                    viewModel = viewModel,
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onNavigateToDetail = openDetail,
                    onNavigateToProfile = openProfile
                )
            }

            composable(
                Screen.Detail.route,
                enterTransition = {
                    fadeIn(tween(110)) + slideInHorizontally(tween(200)) { direction * it / 28 }
                },
                popExitTransition = {
                    fadeOut(tween(140)) + slideOutHorizontally(tween(150)) { direction * it / 28 }
                }
            ) {
                val opportunity = viewModel.selectedOpportunity.collectAsStateWithLifecycle().value
                if (opportunity != null) {
                    PlanDetailsScreen(
                        opportunity = opportunity,
                        viewModel = viewModel,
                        onNavigateBack = {
                            navController.popBackStack()
                        },
                        onOpenSaved = { openTab(Screen.Saved.route, false) }
                    )
                } else {
                    // Navigation is a side effect; it must not run during composition
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }

            composable(Screen.Holidays.route) {
                HolidayCalendarScreen(
                    viewModel = viewModel,
                    onOpenPlan = openDetail,
                    onNavigateToProfile = openProfile
                )
            }

            composable(Screen.Profile.route) {
                ProfileScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Saved.route) {
                SavedPlansScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = openDetail,
                    onNavigateToProfile = openProfile,
                    onNavigateToDiscover = {
                        navController.navigate(Screen.Discover.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}

private const val SCREEN_FADE_IN_MS = 150
private const val SCREEN_FADE_OUT_MS = 100
