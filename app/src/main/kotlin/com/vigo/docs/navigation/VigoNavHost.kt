package com.vigo.docs.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vigo.docs.OpenRequest
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.feature.files.FilesScreen
import com.vigo.docs.feature.home.HomeScreen
import com.vigo.docs.feature.home.OnboardingScreen
import com.vigo.docs.feature.settings.HistoryScreen
import com.vigo.docs.feature.settings.LicensesScreen
import com.vigo.docs.feature.settings.PrivacyScreen
import com.vigo.docs.feature.settings.SettingsScreen
import com.vigo.docs.feature.viewer.ViewerScreen
import kotlinx.coroutines.flow.Flow

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val FILES = "files?filter={filter}&focus={focus}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val VIEWER = "viewer/{id}"
    const val LICENSES = "licenses"
    const val PRIVACY = "privacy"

    fun files(filter: String? = null, focus: Boolean = false) =
        "files?filter=${filter ?: ""}&focus=$focus"

    fun viewer(id: Long) = "viewer/$id"
}

private data class Tab(val route: String, val baseRoute: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "home", R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.files(), "files", R.string.nav_files, Icons.Outlined.Folder, Icons.Filled.Folder),
    Tab(Routes.HISTORY, "history", R.string.nav_history, Icons.Outlined.History, Icons.Filled.History),
    Tab(Routes.SETTINGS, "settings", R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
)

private fun NavHostController.navigateTab(route: String, restore: Boolean = true) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = restore }
        launchSingleTop = true
        restoreState = restore
    }
}

@Composable
fun VigoNavHost(showOnboarding: Boolean, openRequests: Flow<OpenRequest>) {
    val nav = rememberNavController()
    // Chốt màn hình bắt đầu một lần; tránh NavHost dựng lại khi cờ onboarding đổi.
    val startDestination = androidx.compose.runtime.remember { if (showOnboarding) Routes.ONBOARDING else Routes.HOME }
    val context = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val showBar = tabs.any { currentRoute.substringBefore('?') == it.baseRoute }

    LaunchedEffect(Unit) {
        openRequests.collect { req ->
            when (req) {
                is OpenRequest.Document -> nav.navigate(Routes.viewer(req.id))
                OpenRequest.Library -> nav.navigateTab(Routes.files(), restore = false)
                OpenRequest.Failed -> Toast.makeText(context, context.getString(R.string.import_failed, 1), Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute.substringBefore('?') == tab.baseRoute
                        NavigationBarItem(
                            selected = selected,
                            onClick = { if (!selected) nav.navigateTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = startDestination,
            modifier = Modifier.padding(inner).consumeWindowInsets(inner),
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onDone = {
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.HOME) {
                androidx.compose.foundation.layout.Box(Modifier.statusBarsPadding()) {
                    HomeScreen(
                        onOpenDocument = { nav.navigate(Routes.viewer(it)) },
                        onOpenLibrary = { focus -> nav.navigateTab(Routes.files(focus = focus), restore = false) },
                        onSeeRecent = { nav.navigateTab(Routes.files(filter = "RECENT"), restore = false) },
                    )
                }
            }
            composable(
                Routes.FILES,
                arguments = listOf(
                    navArgument("filter") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("focus") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                FilesScreen(
                    focusSearch = entry.arguments?.getBoolean("focus") ?: false,
                    onOpenDocument = { nav.navigate(Routes.viewer(it)) },
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(onOpenDocument = { nav.navigate(Routes.viewer(it)) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenLicenses = { nav.navigate(Routes.LICENSES) },
                    onOpenPrivacy = { nav.navigate(Routes.PRIVACY) },
                )
            }
            composable(Routes.VIEWER, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                ViewerScreen(onBack = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) })
            }
            composable(Routes.LICENSES) { LicensesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
