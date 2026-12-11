package com.vigo.docs.feature.translate

import androidx.compose.foundation.layout.navigationBarsPadding
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.designsystem.DocumentRow
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.VigoColors
import com.vigo.docs.core.designsystem.pressScale
import com.vigo.docs.core.designsystem.scanEffect
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.translate.TranslateOutput
import java.io.File

// ===================== CHỌN NGÔN NGỮ =====================

@Composable
internal fun LanguageButton(code: String, autoLabel: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.pressScale(interaction).clip(RoundedCornerShape(50)).clickable(interaction, ripple(), onClick = onClick),
    ) {
        Text(
            if (code == AUTO) stringResource(R.string.tr_auto) else languageName(code).let { if (autoLabel) "$it ✓" else it },
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
internal fun LanguagePickerDialog(
    models: ModelsHolder,
    current: String,
    allowAuto: Boolean,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val downloaded by models.downloaded.collectAsStateWithLifecycle()
    val downloading by models.downloading.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val list = models.languages.filter { q.isBlank() || com.vigo.docs.domain.util.TextFold.matches(languageName(it) + " " + it, q) }
        .sortedByDescending { it in downloaded }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tr_choose_language)) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text(stringResource(R.string.tr_search_language)) }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 8.dp)) {
                    if (allowAuto && q.isBlank()) item {
                        LangRow(stringResource(R.string.tr_auto), selected = current == AUTO, status = null) { onPick(AUTO) }
                    }
                    items(list, key = { it }) { code ->
                        val status = when { code in downloading -> 1; code in downloaded -> 2; else -> 0 }
                        LangRow(languageName(code), selected = current == code, status = status) { onPick(code) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun LangRow(name: String, selected: Boolean, status: Int?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyLarge, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        when (status) {
            2 -> Icon(Icons.Outlined.CheckCircle, stringResource(R.string.tr_downloaded), tint = VigoColors.Sheet, modifier = Modifier.size(18.dp))
            1 -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            0 -> Icon(Icons.Outlined.Download, stringResource(R.string.tr_not_downloaded), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun MissingModelsCard(missing: List<String>, models: ModelsHolder, onDownload: (wifiOnly: Boolean) -> Unit) {
    val downloading by models.downloading.collectAsStateWithLifecycle()
    val failed by models.failed.collectAsStateWithLifecycle()
    var wifiOnly by rememberSaveable { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.tr_need_models, missing.joinToString(", ") { languageName(it) }), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.tr_model_size_note, missing.size * 30), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { wifiOnly = !wifiOnly }) {
                Switch(wifiOnly, { wifiOnly = it }); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.tr_wifi_only), style = MaterialTheme.typography.bodySmall)
            }
            if (failed != null) Text(stringResource(R.string.tr_download_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (missing.any { it in downloading }) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                Text(stringResource(if (wifiOnly) R.string.tr_downloading_wifi else R.string.tr_downloading), style = MaterialTheme.typography.labelSmall)
            } else {
                Button(onClick = { onDownload(wifiOnly) }, modifier = Modifier.padding(top = 6.dp)) {
                    Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.tr_download))
                }
            }
        }
    }
}

// ===================== DỊCH NHANH =====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(
    onBack: () -> Unit,
    onTranslateDocument: () -> Unit,
    onManageModels: () -> Unit,
    viewModel: QuickTranslateViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val downloaded by viewModel.models.downloaded.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pickFrom by remember { mutableStateOf(false) }
    var pickTo by remember { mutableStateOf(false) }
    var swapTurn by remember { mutableStateOf(0f) }
    val rotation by animateFloatAsState(swapTurn, label = "swap")

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? -> uri?.let(viewModel::recognizeImage) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraUri?.let { viewModel.recognizeImage(Uri.parse(it)) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tr_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                actions = { IconButton(onClick = onManageModels) { Icon(Icons.Outlined.Language, stringResource(R.string.tr_models)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ---- thanh ngôn ngữ ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                LanguageButton(ui.from, false, Modifier.weight(1f)) { pickFrom = true }
                IconButton(
                    onClick = { swapTurn += 180f; viewModel.swap() },
                    enabled = ui.from != AUTO || ui.detected != null,
                    modifier = Modifier.graphicsLayer { rotationZ = rotation },
                ) { Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.tr_swap)) }
                LanguageButton(ui.to, false, Modifier.weight(1f)) { pickTo = true }
            }
            if (ui.from == AUTO && ui.detected != null) {
                Text(stringResource(R.string.tr_detected, languageName(ui.detected!!)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            // ---- ô nhập ----
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                Column(Modifier.padding(14.dp).animateContentSize()) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp).then(if (ui.recognizing) Modifier.scanEffect() else Modifier)) {
                        BasicTextField(
                            value = ui.input, onValueChange = viewModel::setInput,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        )
                        if (ui.input.isEmpty()) Text(stringResource(R.string.tr_input_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { clipboard.getText()?.text?.let(viewModel::setInput) }) { Icon(Icons.Outlined.ContentPaste, stringResource(R.string.tr_paste)) }
                        IconButton(onClick = {
                            // Không để app văng nếu máy không có ứng dụng camera / lỗi cấp quyền ghi ảnh
                            try {
                                val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                dir.listFiles()?.forEach { it.delete() } // dọn ảnh chụp cũ
                                val f = File(dir, "tr_${System.currentTimeMillis()}.jpg")
                                val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                cameraUri = u.toString(); takePhoto.launch(u)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, R.string.tr_camera_unavailable, android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Icon(Icons.Outlined.CameraAlt, stringResource(R.string.tr_camera)) }
                        IconButton(onClick = { pickImage.launch("image/*") }) { Icon(Icons.Outlined.Image, stringResource(R.string.tr_from_image)) }
                        Spacer(Modifier.weight(1f))
                        Text("${ui.input.length}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ui.input.isNotEmpty()) IconButton(onClick = { viewModel.setInput("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.action_clear)) }
                    }
                }
            }

            if (ui.missing.isNotEmpty()) MissingModelsCard(ui.missing, viewModel.models) { viewModel.downloadMissing(it) }
            if (ui.unknown) Text(stringResource(R.string.tr_unknown_lang), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (ui.sameLang && ui.detected != null) {
                // Văn bản đã là ngôn ngữ đích → gợi ý một chạm đổi đích
                val alt = if (ui.to == "en") "vi" else "en"
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.tr_same_lang, languageName(ui.detected!!)), style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Button(onClick = { viewModel.setTo(alt) }) { Text(stringResource(R.string.tr_translate_to, languageName(alt))) }
                            OutlinedButton(onClick = { pickTo = true }) { Text(stringResource(R.string.tr_choose_language)) }
                        }
                    }
                }
            }

            // ---- kết quả ----
            AnimatedVisibility(ui.output.isNotEmpty() || ui.translating, enter = fadeIn(), exit = fadeOut()) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(languageName(ui.to), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (ui.translating) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        SelectionContainer { Text(ui.output, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) }
                        Row {
                            IconButton(onClick = { clipboard.setText(AnnotatedString(ui.output)) }) { Icon(Icons.Outlined.ContentCopy, stringResource(R.string.action_copy)) }
                            IconButton(onClick = {
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, ui.output)
                                context.startActivity(android.content.Intent.createChooser(send, null))
                            }) { Icon(Icons.Outlined.Share, stringResource(R.string.action_share)) }
                        }
                    }
                }
            }

            HorizontalDivider()
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().pressScale(interaction, 0.97f).clip(RoundedCornerShape(16.dp)).clickable(interaction, ripple(), onClick = onTranslateDocument),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.tr_doc_title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.tr_doc_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(stringResource(R.string.tr_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (downloaded.size <= 1) Text(stringResource(R.string.tr_first_time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (pickFrom) LanguagePickerDialog(viewModel.models, ui.from, allowAuto = true, onDismiss = { pickFrom = false }) { viewModel.setFrom(it); pickFrom = false }
    if (pickTo) LanguagePickerDialog(viewModel.models, ui.to, allowAuto = false, onDismiss = { pickTo = false }) { viewModel.setTo(it); pickTo = false }
}

// ===================== GÓI NGÔN NGỮ =====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateModelsScreen(onBack: () -> Unit, viewModel: ModelsViewModel = hiltViewModel()) {
    val m = viewModel.models
    val downloaded by m.downloaded.collectAsStateWithLifecycle()
    val downloading by m.downloading.collectAsStateWithLifecycle()
    var wifiOnly by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var q by remember { mutableStateOf("") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tr_models)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(stringResource(R.string.tr_models_desc, m.languages.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { wifiOnly = !wifiOnly }.padding(vertical = 6.dp)) {
                    Switch(wifiOnly, { wifiOnly = it }); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.tr_wifi_only))
                }
                OutlinedTextField(q, { q = it }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text(stringResource(R.string.tr_search_language)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
            }
            val list = m.languages.filter { q.isBlank() || com.vigo.docs.domain.util.TextFold.matches(languageName(it) + " " + it, q) }.sortedByDescending { it in downloaded }
            items(list, key = { it }) { code ->
                Row(Modifier.fillMaxWidth().animateItem().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(languageName(code), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when {
                                code == "en" -> stringResource(R.string.tr_builtin)
                                code in downloaded -> stringResource(R.string.tr_downloaded)
                                code in downloading -> stringResource(R.string.tr_downloading)
                                else -> stringResource(R.string.tr_size_each)
                            },
                            style = MaterialTheme.typography.bodySmall, color = if (code in downloaded) VigoColors.Sheet else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when {
                        code == "en" -> Unit
                        code in downloading -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        code in downloaded -> IconButton(onClick = { confirmDelete = code }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
                        else -> IconButton(onClick = { m.download(listOf(code), wifiOnly) }) { Icon(Icons.Outlined.Download, stringResource(R.string.tr_download)) }
                    }
                }
            }
        }
    }
    confirmDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.tr_delete_model, languageName(c))) },
            text = { Text(stringResource(R.string.tr_delete_model_body)) },
            confirmButton = { TextButton(onClick = { m.delete(c); confirmDelete = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

// ===================== DỊCH TÀI LIỆU =====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateDocScreen(onBack: () -> Unit, onJob: (String) -> Unit, viewModel: TranslateDocViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val downloaded by viewModel.models.downloaded.collectAsStateWithLifecycle()
    val candidates by viewModel.candidates.collectAsStateWithLifecycle()
    var pickFrom by remember { mutableStateOf(false) }
    var pickTo by remember { mutableStateOf(false) }
    var pickDoc by remember { mutableStateOf(false) }
    val pickDevice = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::importFromDevice) }
    val missing = remember(ui.from, ui.to, downloaded) { viewModel.missing() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tr_doc_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Button(
                    enabled = (ui.document != null || ui.ocrId != null) && missing.isEmpty() && !ui.importing && !(ui.from != AUTO && ui.from == ui.to),
                    onClick = { viewModel.start()?.let(onJob) },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
                ) { Text(stringResource(R.string.tr_start)) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val d = ui.document
            when {
                d != null -> DocumentRow(d, onClick = { pickDoc = true })
                ui.ocrId != null -> Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                    Text(ui.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth().padding(14.dp))
                }
                else -> Text(stringResource(R.string.tr_choose_doc), style = MaterialTheme.typography.bodyMedium)
            }
            if (ui.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDoc = true }) { Text(stringResource(R.string.cv_from_library)) }
                OutlinedButton(onClick = { pickDevice.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.cv_from_device)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LanguageButton(ui.from, false, Modifier.weight(1f)) { pickFrom = true }
                Icon(Icons.Outlined.SwapHoriz, null, Modifier.padding(horizontal = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                LanguageButton(ui.to, false, Modifier.weight(1f)) { pickTo = true }
            }
            if (missing.isNotEmpty()) MissingModelsCard(missing, viewModel.models) { viewModel.models.download(missing, it) }
            if (ui.from != AUTO && ui.from == ui.to) {
                Text(stringResource(R.string.tr_same_lang_pick), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            val outputs = when (d?.format) {
                DocFormat.XLSX, DocFormat.CSV -> listOf(TranslateOutput.XLSX, TranslateOutput.PDF)
                DocFormat.PPTX -> listOf(TranslateOutput.PDF)
                else -> listOf(TranslateOutput.DOCX, TranslateOutput.PDF, TranslateOutput.TXT)
            }
            Text(stringResource(R.string.tr_output), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                outputs.forEach { o -> FilterChip(ui.output == o, { viewModel.set { it.copy(output = o) } }, label = { Text(o.ext.uppercase()) }) }
            }
            Row(Modifier.fillMaxWidth().clickable { viewModel.set { it.copy(bilingual = !it.bilingual) } }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.tr_bilingual), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.tr_bilingual_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(ui.bilingual, { b -> viewModel.set { it.copy(bilingual = b) } })
            }
            if (d?.format == DocFormat.PDF) {
                OutlinedTextField(ui.pageRange, { r -> viewModel.set { it.copy(pageRange = r) } }, singleLine = true, label = { Text(stringResource(R.string.cv_page_range)) }, placeholder = { Text(stringResource(R.string.cv_page_range_hint)) }, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(ui.name, { n -> viewModel.set { it.copy(name = n) } }, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) }, modifier = Modifier.fillMaxWidth())
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(stringResource(R.string.tr_doc_note), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }
    }
    if (pickFrom) LanguagePickerDialog(viewModel.models, ui.from, true, { pickFrom = false }) { l -> viewModel.set { it.copy(from = l) }; pickFrom = false }
    if (pickTo) LanguagePickerDialog(viewModel.models, ui.to, false, { pickTo = false }) { l -> viewModel.set { it.copy(to = l) }; pickTo = false }
    if (pickDoc) {
        AlertDialog(
            onDismissRequest = { pickDoc = false },
            title = { Text(stringResource(R.string.cv_from_library)) },
            text = {
                if (candidates.isEmpty()) Text(stringResource(R.string.cv_library_empty))
                else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(candidates, key = { it.id }) { c -> DocumentRow(c, onClick = { viewModel.pickFromLibrary(c.id); pickDoc = false }, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            },
            confirmButton = { TextButton(onClick = { pickDoc = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
fun TranslateJobScreen(onBack: () -> Unit, onOpenDocument: (Long) -> Unit, onRetry: () -> Unit, viewModel: TranslateJobViewModel = hiltViewModel()) {
    val job by viewModel.job.collectAsStateWithLifecycle()
    val j = job
    LaunchedEffect(j?.status) { if (j?.status == JobStatus.DONE && j.outputId != null) onOpenDocument(j.outputId!!) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        when (j?.status) {
            JobStatus.FAILED, null -> {
                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                val err = j?.error.orEmpty()
                Text(
                    when {
                        err.startsWith("MODELS:") -> stringResource(R.string.tr_need_models, err.removePrefix("MODELS:").split(',').joinToString(", ") { languageName(it) })
                        err == "UNKNOWN_LANG" -> stringResource(R.string.tr_unknown_lang)
                        err == "PASSWORD" -> stringResource(R.string.cv_err_password)
                        err == "PARSE" -> stringResource(R.string.cv_err_parse)
                        err == "RANGE" -> stringResource(R.string.cv_err_range)
                        err == "UNSUPPORTED" -> stringResource(R.string.tr_unsupported)
                        err.startsWith("SAME_LANG:") -> stringResource(R.string.tr_same_lang_doc, languageName(err.removePrefix("SAME_LANG:")))
                        else -> stringResource(R.string.cv_err_generic)
                    },
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
                    if (err.startsWith("MODELS:") || err == "UNKNOWN_LANG" || err.startsWith("SAME_LANG:")) Button(onClick = onRetry) { Text(stringResource(R.string.tr_choose_again)) }
                }
            }
            JobStatus.CANCELLED -> LaunchedEffect(Unit) { onBack() }
            else -> {
                val j = j!!
                ScanningPaper(width = 110.dp)
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.tr_running), style = MaterialTheme.typography.titleLarge)
                Text(j.title, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                j.detected?.let { Text(stringResource(R.string.tr_detected, languageName(it)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(progress = { j.progress }, modifier = Modifier.fillMaxWidth())
                if (j.total > 0) Text("${j.done} / ${j.total}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ocr_background_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.action_cancel)) }
                    Button(onClick = onBack) { Text(stringResource(R.string.ocr_run_background)) }
                }
            }
        }
    }
}

