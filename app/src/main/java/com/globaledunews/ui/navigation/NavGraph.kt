package com.globaledunews.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.globaledunews.ui.screens.BookmarksScreen
import com.globaledunews.ui.screens.DailyDigestScreen
import com.globaledunews.ui.screens.DetailScreen
import com.globaledunews.ui.screens.FeedScreen
import com.globaledunews.ui.screens.OnboardingScreen
import com.globaledunews.ui.screens.SettingsScreen
import com.globaledunews.ui.screens.SubmitSourceScreen
import com.globaledunews.ui.viewmodel.BookmarksViewModel
import com.globaledunews.ui.viewmodel.DailyDigestViewModel
import com.globaledunews.ui.viewmodel.DetailViewModel
import com.globaledunews.ui.viewmodel.FeedViewModel
import com.globaledunews.ui.viewmodel.SettingsViewModel

object Routes {
    const val ONBOARDING = "onboarding"
    const val FEED = "feed"
    const val DIGEST = "digest"
    const val BOOKMARKS = "bookmarks"
    const val SETTINGS = "settings"
    const val SUBMIT_SOURCE = "submit_source"
    const val DETAIL = "detail/{articleId}"
    fun detail(articleId: String) = "detail/$articleId"
}

@Composable
fun GlobalEduNewsNavHost(
    onboardingCompleted: Boolean,
    deepLinkArticleId: String?,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    LaunchedEffect(deepLinkArticleId) {
        if (!deepLinkArticleId.isNullOrBlank()) {
            navController.navigate(Routes.detail(deepLinkArticleId))
        }
    }

    val topLevelRoutes = setOf(Routes.FEED, Routes.DIGEST, Routes.BOOKMARKS, Routes.SETTINGS)

    Scaffold(
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.FEED,
                        onClick = { navController.navigate(Routes.FEED) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Newspaper, contentDescription = "Feed") },
                        label = { Text("Feed") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.DIGEST,
                        onClick = { navController.navigate(Routes.DIGEST) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Today, contentDescription = "Daily Digest") },
                        label = { Text("Digest") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.BOOKMARKS,
                        onClick = { navController.navigate(Routes.BOOKMARKS) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Bookmark, contentDescription = "Saved") },
                        label = { Text("Saved") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = if (onboardingCompleted) Routes.FEED else Routes.ONBOARDING,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen { regions, langs ->
                    settingsViewModel.completeOnboarding(regions, langs)
                    navController.navigate(Routes.FEED) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            }
            composable(Routes.FEED) {
                val vm: FeedViewModel = hiltViewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                FeedScreen(
                    uiState = state,
                    onSelectTab = vm::selectTab,
                    onSearchChange = vm::updateSearchQuery,
                    onRefresh = vm::refresh,
                    onLoadMore = vm::loadMore,
                    onArticleClick = { navController.navigate(Routes.detail(it)) },
                    onToggleBookmark = vm::toggleBookmark,
                    onApplyFilters = vm::updateFilters
                )
            }
            composable(Routes.DIGEST) {
                val vm: DailyDigestViewModel = hiltViewModel()
                val articles by vm.digestArticles.collectAsStateWithLifecycle()
                DailyDigestScreen(
                    articles = articles,
                    onArticleClick = { navController.navigate(Routes.detail(it)) }
                )
            }
            composable(Routes.BOOKMARKS) {
                val vm: BookmarksViewModel = hiltViewModel()
                val articles by vm.bookmarkedArticles.collectAsStateWithLifecycle()
                BookmarksScreen(
                    articles = articles,
                    onArticleClick = { navController.navigate(Routes.detail(it)) },
                    onRemoveBookmark = vm::removeBookmark
                )
            }
            composable(Routes.SETTINGS) {
                val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
                SettingsScreen(
                    prefs = prefs,
                    onThemeChange = settingsViewModel::setThemeMode,
                    onTextScaleChange = settingsViewModel::setTextScale,
                    onSyncChange = settingsViewModel::updateSyncSettings,
                    onNotifChange = settingsViewModel::updateNotificationSettings,
                    onOpenSubmitSource = { navController.navigate(Routes.SUBMIT_SOURCE) }
                )
            }
            composable(Routes.SUBMIT_SOURCE) {
                SubmitSourceScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("articleId") { type = NavType.StringType })
            ) {
                val vm: DetailViewModel = hiltViewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                DetailScreen(
                    uiState = state,
                    onBack = { navController.popBackStack() },
                    onToggleBookmark = vm::toggleBookmark,
                    onToggleRead = vm::toggleReadStatus
                )
            }
        }
    }
}
