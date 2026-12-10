package com.vigo.docs.feature.settings

import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Translate
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.designsystem.EmptyState
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.dateTime
import com.vigo.docs.core.designsystem.formatSize
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.MotionPreference
import com.vigo.docs.domain.model.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenLicenses: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenLanguagePacks: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val s by viewModel.state.collectAsStateWithLifecycle()
    val cache by viewModel.cacheBytes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var themeDialog by remember { mutableStateOf(false) }
    var langDialog by remember { mutableStateOf(false) }
    var motionDialog by remember { mutableStateOf(false) }
    var confirmHistory by remember { mutableStateOf(false) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_META_DATA).versionName }.getOrNull() ?: ""
    }

    val themeLabel = stringResource(
        when (s.theme) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        },
    )
    val langLabel = stringResource(
        when (viewModel.language) {
            AppLanguage.SYSTEM -> R.string.lang_system
            AppLanguage.VI -> R.string.lang_vi
            AppLanguage.EN -> R.string.lang_en
        },
    )

    val motionLabel = stringResource(
        when (s.motion) {
            MotionPreference.AUTO -> R.string.motion_auto
            MotionPreference.FULL -> R.string.motion_full
            MotionPreference.REDUCED -> R.string.motion_reduced
        },
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Group(stringResource(R.string.settings_appearance)) {
                SettingRow(Icons.Outlined.DarkMode, stringResource(R.string.settings_theme), themeLabel) { themeDialog = true }
                SettingRow(Icons.Outlined.Language, stringResource(R.string.settings_language), langLabel) { langDialog = true }
                SettingRow(Icons.Outlined.Animation, stringResource(R.string.settings_motion), motionLabel) { motionDialog = true }
            }
            Group(stringResource(R.string.settings_data)) {
                SettingRow(Icons.Outlined.Translate, stringResource(R.string.tr_models), stringResource(R.string.settings_language_packs_desc), onOpenLanguagePacks)
                SettingRow(Icons.Outlined.CleaningServices, stringResource(R.string.settings_clear_cache), formatSize(cache)) {
                    viewModel.clearCache()
                    android.widget.Toast.makeText(ctx, R.string.settings_cache_cleared, android.widget.Toast.LENGTH_SHORT).show()
                }
                SettingRow(Icons.Outlined.DeleteSweep, stringResource(R.string.settings_clear_history), null) { confirmHistory = true }
            }
            Group(stringResource(R.string.settings_about)) {
                SettingRow(Icons.Outlined.PrivacyTip, stringResource(R.string.settings_privacy), null, onOpenPrivacy)
                SettingRow(Icons.Outlined.Description, stringResource(R.string.settings_licenses), null, onOpenLicenses)
                SettingRow(Icons.Outlined.Info, stringResource(R.string.settings_version), version, null)
            }
            Text(
                stringResource(R.string.settings_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    if (themeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark),
            selected = s.theme,
            onDismiss = { themeDialog = false },
        ) { viewModel.setTheme(it); themeDialog = false }
    }
    if (langDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = listOf(AppLanguage.SYSTEM to R.string.lang_system, AppLanguage.VI to R.string.lang_vi, AppLanguage.EN to R.string.lang_en),
            selected = viewModel.language,
            onDismiss = { langDialog = false },
        ) { langDialog = false; viewModel.setLanguage(it) }
    }
    if (motionDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_motion),
            options = listOf(
                MotionPreference.AUTO to R.string.motion_auto,
                MotionPreference.FULL to R.string.motion_full,
                MotionPreference.REDUCED to R.string.motion_reduced,
            ),
            selected = s.motion,
            onDismiss = { motionDialog = false },
        ) { viewModel.setMotion(it); motionDialog = false }
    }
    if (confirmHistory) {
        AlertDialog(
            onDismissRequest = { confirmHistory = false },
            title = { Text(stringResource(R.string.settings_clear_history)) },
            text = { Text(stringResource(R.string.clear_history_body)) },
            confirmButton = { TextButton(onClick = { viewModel.clearHistory(); confirmHistory = false }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmHistory = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp),
    )
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column { content() }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        // Giá trị nằm dưới tiêu đề: không bị chen ép khi chữ dài hoặc cỡ chữ lớn
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, Int>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(value) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = { onPick(value) })
                        Text(stringResource(label))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

private fun HistoryAction.label() = when (this) {
    HistoryAction.IMPORT -> R.string.hist_import
    HistoryAction.OPEN -> R.string.hist_open
    HistoryAction.RENAME -> R.string.hist_rename
    HistoryAction.FAVORITE -> R.string.hist_favorite
    HistoryAction.UNFAVORITE -> R.string.hist_unfavorite
    HistoryAction.TRASH -> R.string.hist_trash
    HistoryAction.RESTORE -> R.string.hist_restore
    HistoryAction.REMOVE -> R.string.hist_remove
    HistoryAction.SCAN -> R.string.hist_scan
    HistoryAction.OCR -> R.string.hist_ocr
    HistoryAction.EXPORT -> R.string.hist_export
    HistoryAction.CONVERT -> R.string.hist_convert
    HistoryAction.PDF_EDIT -> R.string.hist_pdf_edit
    HistoryAction.TRANSLATE -> R.string.hist_translate
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpenDocument: (Long) -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_history)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val list = entries
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(
                Icons.Outlined.History, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                items(list, key = { it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth()
                            .let { m -> if (e.documentId != null && e.action != HistoryAction.REMOVE) m.clickable { onOpenDocument(e.documentId!!) } else m }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.documentName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text(
                                stringResource(e.action.label()) + " · " + dateTime(e.createdAt),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class License(val name: String, val license: String, val use: String)

private val licenses = listOf(
    License("AndroidX / Jetpack Compose / Material 3", "Apache License 2.0", "Giao diện, điều hướng, vòng đời"),
    License("Room, DataStore", "Apache License 2.0", "Lưu thư viện tài liệu và cài đặt"),
    License("Dagger Hilt", "Apache License 2.0", "Dependency injection"),
    License("Kotlin, kotlinx.coroutines", "Apache License 2.0", "Ngôn ngữ & xử lý bất đồng bộ"),
    License("Coil", "Apache License 2.0", "Hiển thị ảnh"),
    License("PdfBox-Android (Apache PDFBox)", "Apache License 2.0", "Đọc lớp chữ PDF, mở PDF có mật khẩu"),
    License("Android PdfRenderer (PDFium)", "BSD-3-Clause (một phần Android)", "Hiển thị trang PDF"),
    License("Google ML Kit Text Recognition v2", "Điều khoản ML Kit của Google (miễn phí)", "Nhận dạng chữ trên thiết bị"),
    License("Google ML Kit Document Scanner", "Điều khoản ML Kit của Google (miễn phí)", "Quét tài liệu bằng camera"),
    License("Google ML Kit Translation", "Điều khoản ML Kit của Google (miễn phí)", "Dịch văn bản trên thiết bị, ~59 ngôn ngữ"),
    License("Google ML Kit Language Identification", "Điều khoản ML Kit của Google (miễn phí)", "Tự nhận diện ngôn ngữ"),
    License("DejaVu Sans", "Bitstream Vera / DejaVu License (tự do)", "Font nhúng cho lớp chữ PDF tiếng Việt"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_licenses)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            items(licenses) { l ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(l.name, style = MaterialTheme.typography.titleSmall)
                    Text(l.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(l.use, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_privacy)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
