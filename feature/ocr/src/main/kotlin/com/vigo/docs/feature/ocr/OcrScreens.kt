package com.vigo.docs.feature.ocr

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.horizontalScroll
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.vigo.docs.core.designsystem.EmptyState
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.dateTime
import com.vigo.docs.core.designsystem.pressScale
import com.vigo.docs.core.designsystem.staggeredEnter
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.ocr.JobStatus
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.ScanMode
import java.io.File

private fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun ScanMode.title() = when (this) {
    ScanMode.COLOR -> R.string.scan_mode_color
    ScanMode.BW_TEXT -> R.string.scan_mode_bw
    ScanMode.RECEIPT -> R.string.scan_mode_receipt
    ScanMode.ID_CARD -> R.string.scan_mode_id
    ScanMode.BOOK -> R.string.scan_mode_book
    ScanMode.CONTRACT -> R.string.scan_mode_contract
}

private fun ScanMode.desc() = when (this) {
    ScanMode.COLOR -> R.string.scan_mode_color_desc
    ScanMode.BW_TEXT -> R.string.scan_mode_bw_desc
    ScanMode.RECEIPT -> R.string.scan_mode_receipt_desc
    ScanMode.ID_CARD -> R.string.scan_mode_id_desc
    ScanMode.BOOK -> R.string.scan_mode_book_desc
    ScanMode.CONTRACT -> R.string.scan_mode_contract_desc
}

private fun ScanMode.icon(): ImageVector = when (this) {
    ScanMode.COLOR -> Icons.Outlined.Palette
    ScanMode.BW_TEXT -> Icons.Outlined.Contrast
    ScanMode.RECEIPT -> Icons.AutoMirrored.Outlined.ReceiptLong
    ScanMode.ID_CARD -> Icons.Outlined.Badge
    ScanMode.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    ScanMode.CONTRACT -> Icons.Outlined.Gavel
}

internal fun OcrLanguage.label() = when (this) {
    OcrLanguage.LATIN -> R.string.lang_ocr_latin
    OcrLanguage.CHINESE -> R.string.lang_ocr_zh
    OcrLanguage.JAPANESE -> R.string.lang_ocr_ja
    OcrLanguage.KOREAN -> R.string.lang_ocr_ko
}

@Composable
private fun LanguagePicker(value: OcrLanguage, onChange: (OcrLanguage) -> Unit) {
    Text(stringResource(R.string.ocr_language), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OcrLanguage.entries.forEach { l ->
            FilterChip(selected = value == l, onClick = { onChange(l) }, label = { Text(stringResource(l.label()), fontSize = 12.sp, maxLines = 1) })
        }
    }
    if (value != OcrLanguage.LATIN) {
        Text(stringResource(R.string.ocr_lang_download_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =================== QUÉT TÀI LIỆU ===================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    onBack: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onOcrJob: (String) -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var scannerError by remember { mutableStateOf(false) }
    var language by rememberSaveable { mutableStateOf(OcrLanguage.LATIN) }

    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val r = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pages = r?.pages?.map { it.imageUri }.orEmpty()
            if (pages.isNotEmpty()) viewModel.onScanned(pages, r?.pdf?.uri)
        }
    }
    // Máy không có Google Play services: chọn ảnh chụp sẵn
    val galleryFallback = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.onScanned(uris, null)
    }

    fun launch(mode: ScanMode) {
        viewModel.chooseMode(mode)
        val activity = context.findActivity() ?: return
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(mode.pageLimit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
            .addOnSuccessListener { sender -> scanLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
            .addOnFailureListener { scannerError = true }
    }

    LaunchedEffect(s.savedDocumentId) { s.savedDocumentId?.let(onOpenDocument) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (s.pages.isEmpty()) R.string.scan_title else R.string.scan_review_title)) },
                navigationIcon = { IconButton(onClick = { if (s.pages.isNotEmpty()) viewModel.reset() else onBack() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        if (s.pages.isEmpty()) {
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text(stringResource(R.string.scan_choose_mode), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                ScanMode.entries.chunked(2).forEachIndexed { r, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                        row.forEachIndexed { c, m -> ModeCard(m, Modifier.weight(1f).staggeredEnter(r * 2 + c, true)) { launch(m) } }
                    }
                }
                if (scannerError) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(stringResource(R.string.scan_unavailable), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            TextButton(onClick = { galleryFallback.launch(arrayOf("image/*")) }) { Text(stringResource(R.string.scan_pick_photos)) }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.padding(padding).fillMaxSize()) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(s.pages, key = { _, u -> u.toString() }) { i, uri ->
                        Box(Modifier.animateItem()) {
                            Surface(shape = RoundedCornerShape(10.dp), shadowElevation = 2.dp) {
                                AsyncImage(uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(0.72f))
                            }
                            Text(
                                "${i + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            IconButton(onClick = { viewModel.removePage(i) }, modifier = Modifier.align(Alignment.TopEnd).size(32.dp)) {
                                Icon(Icons.Outlined.Close, stringResource(R.string.action_delete), Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(50)).padding(2.dp))
                            }
                        }
                    }
                }
                Surface(shadowElevation = 8.dp) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        if (s.saving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
                        OutlinedTextField(s.name, viewModel::setName, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        LanguagePicker(language) { language = it }
                        if (s.error) Text(stringResource(R.string.scan_save_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { s.mode?.let(::launch) }, enabled = !s.saving) {
                                Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(18.dp))
                            }
                            OutlinedButton(onClick = viewModel::save, enabled = !s.saving, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scan_save_pdf)) }
                            Button(onClick = { onOcrJob(viewModel.startOcr(language)) }, enabled = !s.saving, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.scan_ocr)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeCard(mode: ScanMode, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.pressScale(interaction).clip(RoundedCornerShape(18.dp)).clickable(interaction, ripple(), onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(mode.icon(), null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(mode.title()), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(mode.desc()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 2)
        }
    }
}

// =================== BẮT ĐẦU OCR ===================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrNewScreen(onBack: () -> Unit, onOcrJob: (String) -> Unit, viewModel: OcrNewViewModel = hiltViewModel()) {
    val doc by viewModel.document.collectAsStateWithLifecycle()
    val images by viewModel.images.collectAsStateWithLifecycle()
    var language by rememberSaveable { mutableStateOf(OcrLanguage.LATIN) }
    var clean by rememberSaveable { mutableStateOf(false) }
    var allPages by rememberSaveable { mutableStateOf(true) }
    var from by rememberSaveable { mutableStateOf("1") }
    var to by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { viewModel.addImages(it) }
    var autoPicked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (viewModel.documentId == null && !autoPicked) { autoPicked = true; pick.launch(arrayOf("image/*")) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ocr_new_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        // Nút bắt đầu luôn nằm sẵn ở đáy màn hình, không phải cuộn tìm
        bottomBar = {
            val d = doc
            val canStart = viewModel.documentId != null || images.isNotEmpty()
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Button(
                    enabled = canStart,
                    onClick = {
                        val pages = if (allPages || d == null) null else {
                            val a = (from.toIntOrNull() ?: 1).coerceIn(1, d.pageCount)
                            val b = (to.toIntOrNull() ?: d.pageCount).coerceIn(a, d.pageCount)
                            (a - 1 until b).toList()
                        }
                        viewModel.start(language, clean, pages)?.let(onOcrJob)
                    },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
                ) { Text(stringResource(R.string.ocr_start)) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            val d = doc
            if (viewModel.documentId != null && d != null) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (d.format == DocFormat.PDF) Text(stringResource(R.string.meta_pages, d.pageCount), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (d.format == DocFormat.PDF && d.pageCount > 1) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.ocr_pages), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(allPages, { allPages = true }); Text(stringResource(R.string.ocr_all_pages, d.pageCount)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(!allPages, { allPages = false }); Text(stringResource(R.string.ocr_page_range))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(from, { from = it.filter(Char::isDigit).take(4) }, singleLine = true, modifier = Modifier.width(72.dp), enabled = !allPages)
                        Text(" – ")
                        OutlinedTextField(to, { to = it.filter(Char::isDigit).take(4) }, singleLine = true, modifier = Modifier.width(72.dp), enabled = !allPages, placeholder = { Text("${d.pageCount}") })
                    }
                }
            } else {
                if (images.isEmpty()) {
                    EmptyState(Icons.Outlined.TextSnippet, stringResource(R.string.ocr_pick_title), stringResource(R.string.ocr_pick_body), actionLabel = stringResource(R.string.ocr_pick_images)) {
                        pick.launch(arrayOf("image/*"))
                    }
                } else {
                    Text(stringResource(R.string.ocr_images_n, images.size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        images.forEachIndexed { i, u ->
                            Box(Modifier.size(width = 108.dp, height = 144.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Text(
                                    "${i + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                IconButton(onClick = { viewModel.removeImage(u) }, modifier = Modifier.align(Alignment.TopEnd)) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.action_delete), Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), RoundedCornerShape(50)).padding(3.dp))
                                }
                            }
                        }
                        // ô "thêm ảnh" ngay cạnh các ảnh đã chọn
                        Surface(
                            shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(width = 108.dp, height = 144.dp).clip(RoundedCornerShape(12.dp)).clickable { pick.launch(arrayOf("image/*")) },
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(28.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.ocr_add_images), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            LanguagePicker(language) { language = it }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clickable { clean = !clean }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(clean, { clean = it })
                Column {
                    Text(stringResource(R.string.ocr_clean), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.ocr_clean_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.ocr_privacy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// =================== TIẾN TRÌNH ===================

@Composable
fun OcrJobScreen(onBack: () -> Unit, onDone: (Long) -> Unit, viewModel: OcrJobViewModel = hiltViewModel()) {
    val job by viewModel.job.collectAsStateWithLifecycle()
    val j = job
    LaunchedEffect(j?.status) {
        if (j?.status == JobStatus.DONE && j.resultId != null) { viewModel.dismiss(); onDone(j.resultId!!) }
        if (j?.status == JobStatus.CANCELLED) { viewModel.dismiss(); onBack() }
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (j == null || j.status == JobStatus.FAILED) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.ocr_failed_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(
                    when (j?.error) {
                        "PASSWORD" -> R.string.ocr_err_password
                        "MODEL_DOWNLOAD" -> R.string.ocr_err_model
                        "UNSUPPORTED" -> R.string.ocr_err_unsupported
                        "READ" -> R.string.ocr_err_read
                        else -> R.string.ocr_err_generic
                    },
                ),
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            OutlinedButton(onClick = { viewModel.dismiss(); onBack() }) { Text(stringResource(R.string.action_back)) }
        } else {
            ScanningPaper(width = 120.dp)
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.ocr_running), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(j.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(20.dp))
            LinearProgressIndicator(progress = { j.progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
            Spacer(Modifier.height(8.dp))
            Text(
                if (j.totalPages > 0) stringResource(R.string.ocr_progress, (j.donePages + 1).coerceAtMost(j.totalPages), j.totalPages) else stringResource(R.string.ocr_preparing),
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.ocr_background_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.action_cancel)) }
                Button(onClick = onBack) { Text(stringResource(R.string.ocr_run_background)) }
            }
        }
    }
}

// =================== DANH SÁCH KẾT QUẢ ===================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrListScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, onNew: () -> Unit, viewModel: OcrListViewModel = hiltViewModel()) {
    val results by viewModel.results.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<Long?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ocr_results_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                actions = { TextButton(onClick = onNew) { Text(stringResource(R.string.ocr_new_title)) } },
            )
        },
    ) { padding ->
        val list = results
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(running, key = { it.id }) { j ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.animateItem()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(j.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                            TextButton(onClick = { viewModel.cancel(j.id) }) { Text(stringResource(R.string.action_cancel)) }
                        }
                        LinearProgressIndicator(progress = { j.progress }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.ocr_progress, j.donePages, j.totalPages), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (list != null && list.isEmpty() && running.isEmpty()) {
                item { EmptyState(Icons.Outlined.TextSnippet, stringResource(R.string.ocr_results_empty), stringResource(R.string.ocr_results_empty_body), actionLabel = stringResource(R.string.ocr_new_title), onAction = onNew) }
            }
            items(list.orEmpty(), key = { it.id }) { r ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.animateItem().clip(RoundedCornerShape(14.dp)).clickable { onOpen(r.id) }) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp, 62.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            r.thumbnailPath?.let { AsyncImage(File(it), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(R.string.meta_pages, r.pageCount) + " · " + stringResource(R.string.ocr_confidence, (r.confidence * 100).toInt()) + " · " + dateTime(r.updatedAt),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { confirm = r.id }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
                    }
                }
            }
        }
    }
    confirm?.let { id -> ConfirmDialog(R.string.ocr_delete_result, R.string.ocr_delete_result_body, { confirm = null }) { viewModel.delete(id); confirm = null } }
}
