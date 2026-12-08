package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.screens.details.ConnectedDetailsScreen
import com.example.ui.screens.feedback.FeedbackScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.premium.PremiumScreen
import com.example.ui.screens.servers.ServerListScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.tools.AdBlockerScreen
import com.example.ui.screens.tools.DataUsageScreen
import com.example.ui.screens.tools.SpeedTestScreen
import com.example.ui.screens.tools.SplitTunnelingScreen
import com.example.ui.screens.tools.ToolsHubScreen

@Composable
fun SafeNetNavHost(
    canRequestAds: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val currentTab: TopTab? = when {
        currentDest?.hasRoute<SafeNetRoute.Home>() == true -> TopTab.HOME
        currentDest?.hasRoute<SafeNetRoute.Servers>() == true -> TopTab.SERVERS
        currentDest?.hasRoute<SafeNetRoute.Tools>() == true -> TopTab.TOOLS
        currentDest?.hasRoute<SafeNetRoute.Settings>() == true -> TopTab.SETTINGS
        else -> null
    }

    fun navigateToTopTab(tab: TopTab) {
        val route: SafeNetRoute = when (tab) {
            TopTab.HOME -> SafeNetRoute.Home
            TopTab.SERVERS -> SafeNetRoute.Servers
            TopTab.TOOLS -> SafeNetRoute.Tools
            TopTab.SETTINGS -> SafeNetRoute.Settings
        }
        navController.navigate(route) {
            popUpTo(SafeNetRoute.Home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = SafeNetRoute.Splash,
            enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } }
        ) {
            composable<SafeNetRoute.Splash> {
                SplashScreen(
                    onNavigateToOnboarding = {
                        navController.navigate(SafeNetRoute.Onboarding) {
                            popUpTo(SafeNetRoute.Splash) { inclusive = true }
                        }
                    },
                    onNavigateToHome = {
                        navController.navigate(SafeNetRoute.Home) {
                            popUpTo(SafeNetRoute.Splash) { inclusive = true }
                        }
                    }
                )
            }

            composable<SafeNetRoute.Onboarding> {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(SafeNetRoute.Home) {
                            popUpTo(SafeNetRoute.Onboarding) { inclusive = true }
                        }
                    }
                )
            }

            composable<SafeNetRoute.Home> {
                HomeScreen(
                    onOpenServers = { navigateToTopTab(TopTab.SERVERS) },
                    onOpenConnectedDetails = { navController.navigate(SafeNetRoute.ConnectedDetails) },
                    onOpenPremium = { navController.navigate(SafeNetRoute.Premium) }
                )
            }

            composable<SafeNetRoute.Servers> {
                ServerListScreen(
                    canRequestAds = canRequestAds,
                    onNavigateBackToHome = { navigateToTopTab(TopTab.HOME) },
                    onNavigateToPremium = { navController.navigate(SafeNetRoute.Premium) }
                )
            }

            composable<SafeNetRoute.Tools> {
                ToolsHubScreen(
                    onOpenAdBlocker = { navController.navigate(SafeNetRoute.AdBlocker) },
                    onOpenSplitTunneling = { navController.navigate(SafeNetRoute.SplitTunneling) },
                    onOpenSpeedTest = { navController.navigate(SafeNetRoute.SpeedTest) },
                    onOpenDataUsage = { navController.navigate(SafeNetRoute.DataUsage) },
                    onOpenPremium = { navController.navigate(SafeNetRoute.Premium) }
                )
            }

            composable<SafeNetRoute.Settings> {
                SettingsScreen(
                    canRequestAds = canRequestAds,
                    onOpenPremium = { navController.navigate(SafeNetRoute.Premium) },
                    onOpenFeedback = { navController.navigate(SafeNetRoute.Feedback) }
                )
            }

            composable<SafeNetRoute.ConnectedDetails> {
                ConnectedDetailsScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.SplitTunneling> {
                SplitTunnelingScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.AdBlocker> {
                AdBlockerScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.SpeedTest> {
                SpeedTestScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.DataUsage> {
                DataUsageScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.Premium> {
                PremiumScreen(onBack = { navController.popBackStack() })
            }

            composable<SafeNetRoute.Feedback> {
                FeedbackScreen(onBack = { navController.popBackStack() })
            }
        }

        AnimatedVisibility(
            visible = currentTab != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            currentTab?.let { tab ->
                FloatingGlassBottomBar(
                    currentTab = tab,
                    onTabSelected = ::navigateToTopTab
                )
            }
        }
    }
}
