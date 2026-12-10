package com.vigo.docs.navigation

import com.vigo.docs.core.designsystem.ToolChip
import com.vigo.docs.feature.translate.TranslateDocScreen
import com.vigo.docs.feature.translate.TranslateJobScreen
import com.vigo.docs.feature.translate.TranslateModelsScreen
import com.vigo.docs.feature.translate.TranslateScreen
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import com.vigo.docs.core.designsystem.LocalReducedMotion
import com.vigo.docs.core.designsystem.ProcessingOverlay
import com.vigo.docs.core.designsystem.VigoMotion
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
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
import androidx.compose.runtime.setValue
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
import com.vigo.docs.feature.convert.ConvertHomeScreen
import com.vigo.docs.feature.convert.ConvertJobScreen
import com.vigo.docs.feature.convert.ConvertSetupScreen
import com.vigo.docs.feature.files.FilesScreen
import com.vigo.docs.feature.office.OfficeScreen
import com.vigo.docs.feature.pdf.PdfPickScreen
import com.vigo.docs.feature.pdf.PdfStudioScreen
import com.vigo.docs.feature.ocr.OcrJobScreen
import com.vigo.docs.feature.ocr.OcrListScreen
import com.vigo.docs.feature.ocr.OcrNewScreen
import com.vigo.docs.feature.ocr.OcrStudioScreen
import com.vigo.docs.feature.ocr.ScanScreen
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

    const val SCAN = "scan"
    const val OCR_NEW = "ocr/new?doc={doc}"
    const val OCR_JOB = "ocr/job/{job}"
    const val OCR_STUDIO = "ocr/studio/{id}"
    const val OCR_LIST = "ocr/list"
    fun ocrNew(doc: Long? = null) = "ocr/new?doc=${doc ?: ""}"
    fun ocrJob(job: String) = "ocr/job/$job"
    fun ocrStudio(id: Long) = "ocr/studio/$id"

    const val PDF_PICK = "pdf/pick"
    const val PDF_STUDIO = "pdf/studio/{id}"
    fun pdfStudio(id: Long) = "pdf/studio/$id"
    const val CONVERT = "convert?doc={doc}"
    const val CONVERT_SETUP = "convert/setup/{type}?doc={doc}"
    const val CONVERT_JOB = "convert/job/{job}"
    fun convert(doc: Long? = null) = "convert?doc=${doc ?: ""}"
    fun convertSetup(type: String, doc: Long?) = "convert/setup/$type?doc=${doc ?: ""}"
    fun convertJob(job: String) = "convert/job/$job"
    const val TRANSLATE = "translate?ocr={ocr}"
    const val TRANSLATE_DOC = "translate/doc?doc={doc}&ocr={ocr}"
    const val TRANSLATE_JOB = "translate/job/{job}"
    const val TRANSLATE_MODELS = "translate/models"
    fun translate() = "translate?ocr="
    fun translateDoc(doc: Long? = null, ocr: Long? = null) = "translate/doc?doc=${doc ?: ""}&ocr=${ocr ?: ""}"
    fun translateJob(job: String) = "translate/job/$job"
    const val OFFICE = "office/{id}"
    fun office(id: Long) = "office/$id"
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

private fun String?.isTab() = this != null && tabs.any { substringBefore('?') == it.baseRoute }
private fun String?.isViewer() = this != null && (startsWith("viewer") || startsWith("ocr/studio") || startsWith("office") || startsWith("pdf/studio"))

private const val NAV_MS = 300
private const val KEY_LEFT_AT = "left_at"
/** Quay lại app trong vòng 30 phút: giữ nguyên màn hình đang làm; lâu hơn: về Trang chủ. */
private const val SESSION_TIMEOUT_MS = 30 * 60 * 1000L

@Composable
fun VigoNavHost(showOnboarding: Boolean, openRequests: Flow<OpenRequest>, importing: Boolean = false) {
    val reduced = LocalReducedMotion.current
    val easing = VigoMotion.Emphasized
    val nav = rememberNavController()
    // Chốt màn hình bắt đầu một lần; tránh NavHost dựng lại khi cờ onboarding đổi.
    val startDestination = androidx.compose.runtime.remember { if (showOnboarding) Routes.ONBOARDING else Routes.HOME }
    val context = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val showBar = tabs.any { currentRoute.substringBefore('?') == it.baseRoute }

    // Rời app quá lâu → mở lại ở Trang chủ thay vì màn hình cũ.
    // (Trình sửa Word/PDF có thể còn thay đổi chưa lưu nên được giữ nguyên.)
    var resetToHome by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val prefs = context.getSharedPreferences("session", android.content.Context.MODE_PRIVATE)
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    val changing = (context as? android.app.Activity)?.isChangingConfigurations == true
                    if (!changing) prefs.edit().putLong(KEY_LEFT_AT, System.currentTimeMillis()).apply()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    val left = prefs.getLong(KEY_LEFT_AT, 0L)
                    prefs.edit().remove(KEY_LEFT_AT).apply()
                    if (left > 0 && System.currentTimeMillis() - left > SESSION_TIMEOUT_MS) resetToHome = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resetToHome) {
        if (!resetToHome) return@LaunchedEffect
        resetToHome = false
        val route = nav.currentDestination?.route.orEmpty()
        val keep = route == Routes.ONBOARDING || route == Routes.HOME || route == Routes.OFFICE || route == Routes.PDF_STUDIO
        if (!keep) {
            nav.navigate(Routes.HOME) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(Unit) {
        openRequests.collect { req ->
            when (req) {
                is OpenRequest.Document -> nav.navigate(Routes.viewer(req.id))
                OpenRequest.Library -> nav.navigateTab(Routes.files(), restore = false)
                OpenRequest.Failed -> Toast.makeText(context, context.getString(R.string.import_failed, 1), Toast.LENGTH_LONG).show()
            }
        }
    }

    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBar,
                enter = if (reduced) fadeIn() else slideInVertically(tween(NAV_MS, easing = easing)) { it } + fadeIn(),
                exit = if (reduced) fadeOut() else slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
            ) {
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
            // Chuyển màn hình: giữa các tab chỉ mờ chéo; mở màn hình con trượt nhẹ; mở tài liệu phóng nhẹ.
            enterTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                when {
                    reduced -> fadeIn(tween(150))
                    from.isTab() && to.isTab() -> fadeIn(tween(220, delayMillis = 60))
                    to.isViewer() -> fadeIn(tween(NAV_MS)) + scaleIn(tween(NAV_MS, easing = easing), initialScale = 0.94f)
                    else -> fadeIn(tween(NAV_MS)) + slideInHorizontally(tween(NAV_MS, easing = easing)) { it / 6 }
                }
            },
            exitTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                when {
                    reduced -> fadeOut(tween(120))
                    from.isTab() && to.isTab() -> fadeOut(tween(120))
                    to.isViewer() -> fadeOut(tween(200)) + scaleOut(tween(NAV_MS), targetScale = 1.02f)
                    else -> fadeOut(tween(200)) + slideOutHorizontally(tween(NAV_MS, easing = easing)) { -it / 10 }
                }
            },
            popEnterTransition = {
                val from = initialState.destination.route
                when {
                    reduced -> fadeIn(tween(150))
                    from.isViewer() -> fadeIn(tween(NAV_MS)) + scaleIn(tween(NAV_MS), initialScale = 1.02f)
                    else -> fadeIn(tween(NAV_MS)) + slideInHorizontally(tween(NAV_MS, easing = easing)) { -it / 10 }
                }
            },
            popExitTransition = {
                val from = initialState.destination.route
                when {
                    reduced -> fadeOut(tween(120))
                    from.isViewer() -> fadeOut(tween(220)) + scaleOut(tween(NAV_MS, easing = easing), targetScale = 0.94f)
                    else -> fadeOut(tween(220)) + slideOutHorizontally(tween(NAV_MS, easing = easing)) { it / 6 }
                }
            },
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
                        onScan = { nav.navigate(Routes.SCAN) },
                        onOcrImages = { nav.navigate(Routes.ocrNew()) },
                        onOcrResults = { nav.navigate(Routes.OCR_LIST) },
                        onPdfTools = { nav.navigate(Routes.PDF_PICK) },
                        onConvert = { nav.navigate(Routes.convert()) },
                        onTranslate = { nav.navigate(Routes.translate()) },
                        pdfToolsReady = true,
                        convertReady = true,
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
                    onOpenLanguagePacks = { nav.navigate(Routes.TRANSLATE_MODELS) },
                )
            }
            composable(Routes.VIEWER, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                ViewerScreen(
                    onBack = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) },
                    onOcr = { nav.navigate(Routes.ocrNew(it)) },
                    onOffice = { id -> nav.navigate(Routes.office(id)) { popUpTo(Routes.VIEWER) { inclusive = true } } },
                    extraTools = { doc ->
                        if (doc.format == com.vigo.docs.domain.model.DocFormat.PDF) {
                            ToolChip(androidx.compose.material.icons.Icons.Outlined.EditNote, stringResource(R.string.tool_edit_pdf), { nav.navigate(Routes.pdfStudio(doc.id)) })
                        }
                        ToolChip(androidx.compose.material.icons.Icons.Outlined.Translate, stringResource(R.string.tool_translate), { nav.navigate(Routes.translateDoc(doc.id)) })
                        ToolChip(androidx.compose.material.icons.Icons.Outlined.SwapHoriz, stringResource(R.string.tool_convert), { nav.navigate(Routes.convert(doc.id)) })
                    },
                )
            }
            composable(Routes.SCAN) {
                ScanScreen(
                    onBack = { nav.popBackStack() },
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) { popUpTo(Routes.SCAN) { inclusive = true } } },
                    onOcrJob = { job -> nav.navigate(Routes.ocrJob(job)) { popUpTo(Routes.SCAN) { inclusive = true } } },
                )
            }
            composable(Routes.OCR_NEW, arguments = listOf(navArgument("doc") { type = NavType.StringType; nullable = true; defaultValue = null })) {
                OcrNewScreen(
                    onBack = { nav.popBackStack() },
                    onOcrJob = { job -> nav.navigate(Routes.ocrJob(job)) { popUpTo(Routes.OCR_NEW) { inclusive = true } } },
                )
            }
            composable(Routes.OCR_JOB, arguments = listOf(navArgument("job") { type = NavType.StringType })) {
                OcrJobScreen(
                    onBack = { nav.popBackStack() },
                    onDone = { id -> nav.navigate(Routes.ocrStudio(id)) { popUpTo(Routes.OCR_JOB) { inclusive = true } } },
                )
            }
            composable(Routes.OCR_STUDIO, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                OcrStudioScreen(
                    onBack = { nav.popBackStack() },
                    onOpenDocument = { nav.navigate(Routes.viewer(it)) },
                    onTranslate = { nav.navigate(Routes.translateDoc(ocr = it)) },
                )
            }
            composable(Routes.OCR_LIST) {
                OcrListScreen(
                    onBack = { nav.popBackStack() },
                    onOpen = { nav.navigate(Routes.ocrStudio(it)) },
                    onNew = { nav.navigate(Routes.ocrNew()) },
                )
            }
            composable(Routes.PDF_PICK) {
                PdfPickScreen(onBack = { nav.popBackStack() }, onPicked = { id -> nav.navigate(Routes.pdfStudio(id)) { popUpTo(Routes.PDF_PICK) { inclusive = true } } })
            }
            composable(Routes.PDF_STUDIO, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                PdfStudioScreen(
                    onBack = { nav.popBackStack() },
                    onOpenDocument = { nav.navigate(Routes.viewer(it)) },
                    onOpenLibrary = { nav.navigateTab(Routes.files(filter = "EDITED"), restore = false) },
                )
            }
            composable(Routes.CONVERT, arguments = listOf(navArgument("doc") { type = NavType.StringType; nullable = true; defaultValue = null })) {
                ConvertHomeScreen(
                    onBack = { nav.popBackStack() },
                    onSetup = { type, doc -> nav.navigate(Routes.convertSetup(type.name, doc)) },
                    onOcr = { nav.navigate(Routes.ocrNew()) },
                )
            }
            composable(
                Routes.CONVERT_SETUP,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("doc") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                ConvertSetupScreen(onBack = { nav.popBackStack() }, onJob = { job -> nav.navigate(Routes.convertJob(job)) })
            }
            composable(Routes.CONVERT_JOB, arguments = listOf(navArgument("job") { type = NavType.StringType })) {
                ConvertJobScreen(onBack = { nav.popBackStack() }, onOpenDocument = { nav.navigate(Routes.viewer(it)) })
            }
            composable(Routes.OFFICE, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                OfficeScreen(onBack = { nav.popBackStack() }, onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) }, onTranslate = { nav.navigate(Routes.translateDoc(it)) })
            }
            composable(Routes.TRANSLATE, arguments = listOf(navArgument("ocr") { type = NavType.StringType; nullable = true; defaultValue = null })) {
                TranslateScreen(
                    onBack = { nav.popBackStack() },
                    onTranslateDocument = { nav.navigate(Routes.translateDoc()) },
                    onManageModels = { nav.navigate(Routes.TRANSLATE_MODELS) },
                )
            }
            composable(
                Routes.TRANSLATE_DOC,
                arguments = listOf(
                    navArgument("doc") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("ocr") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                TranslateDocScreen(onBack = { nav.popBackStack() }, onJob = { job -> nav.navigate(Routes.translateJob(job)) })
            }
            composable(Routes.TRANSLATE_JOB, arguments = listOf(navArgument("job") { type = NavType.StringType })) {
                TranslateJobScreen(
                    onBack = { nav.popBackStack() },
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) { popUpTo(Routes.TRANSLATE_JOB) { inclusive = true } } },
                    onRetry = { nav.popBackStack() },
                )
            }
            composable(Routes.TRANSLATE_MODELS) { TranslateModelsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.LICENSES) { LicensesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.popBackStack() }) }
        }
    }
    AnimatedVisibility(importing, enter = fadeIn(), exit = fadeOut()) {
        ProcessingOverlay(stringResource(R.string.processing_title), stringResource(R.string.processing_body))
    }
}
}
