package com.vigo.docs.feature.pdf

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.fadeInOnce
import com.vigo.docs.core.designsystem.formatSize
import com.vigo.docs.core.designsystem.scanEffect
import com.vigo.docs.domain.pdf.CompressLevel
import com.vigo.docs.domain.pdf.PageRanges
import com.vigo.docs.domain.pdf.PdfOp
import com.vigo.docs.domain.pdf.Protection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfStudioScreen(onBack: () -> Unit, onOpenDocument: (Long) -> Unit, onOpenLibrary: () -> Unit, viewModel: PdfStudioViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSave by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    // Có thay đổi chưa lưu → hỏi trước khi thoát (tránh mất công sửa)
    androidx.activity.compose.BackHandler(enabled = ui.canUndo && !ui.busy) { confirmLeave = true }
    if (confirmLeave) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.office_unsaved_title)) },
            text = { Text(stringResource(R.string.office_unsaved_body)) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmLeave = false; showSave = true }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmLeave = false; onBack() }) { Text(stringResource(R.string.office_discard)) } },
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is StudioEvent.Saved -> onOpenDocument(e.documentId)
                is StudioEvent.SavedMany -> { Toast.makeText(context, context.getString(R.string.pdf_saved_many, e.count), Toast.LENGTH_LONG).show(); onOpenLibrary() }
                is StudioEvent.Message -> Toast.makeText(context, e.res, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ui.work?.name ?: stringResource(R.string.pdf_studio), maxLines = 1, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = { if (ui.canUndo && !ui.busy) confirmLeave = true else onBack() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = ui.canUndo && !ui.busy) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.action_undo)) }
                    IconButton(onClick = viewModel::redo, enabled = ui.canRedo && !ui.busy) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.action_redo)) }
                    FilledTonalButton(onClick = { showSave = true }, enabled = ui.work != null && !ui.busy && ui.pending.isEmpty(), contentPadding = PaddingValues(horizontal = 14.dp)) {
                        Text(stringResource(R.string.pdf_save_new))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ScanningPaper() }
                ui.needPassword -> PasswordPane(ui.wrongPassword) { viewModel.open(it) }
                ui.error || ui.work == null -> Text(stringResource(R.string.error_open), Modifier.padding(32.dp), textAlign = TextAlign.Center)
                else -> {
                    PrimaryTabRow(selectedTabIndex = ui.tab.ordinal) {
                        listOf(R.string.pdf_tab_pages, R.string.pdf_tab_annotate, R.string.pdf_tab_security).forEachIndexed { i, t ->
                            Tab(selected = ui.tab.ordinal == i, onClick = { viewModel.setTab(StudioTab.entries[i]) }, text = { Text(stringResource(t)) })
                        }
                    }
                    AnimatedVisibility(ui.busy, enter = fadeIn(), exit = fadeOut()) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    when (ui.tab) {
                        StudioTab.PAGES -> PagesTab(ui, viewModel)
                        StudioTab.ANNOTATE -> AnnotateTab(ui, viewModel)
                        StudioTab.SECURITY -> SecurityTab(ui, viewModel)
                    }
                }
            }
        }
    }

    if (showSave) SaveDialog(ui, viewModel) { showSave = false }
}

@Composable
private fun PasswordPane(wrong: Boolean, onSubmit: (String) -> Unit) {
    var pw by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.password_body), textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            pw, { pw = it }, singleLine = true, isError = wrong, visualTransformation = PasswordVisualTransformation(),
            label = { Text(stringResource(R.string.password_label)) },
            supportingText = if (wrong) ({ Text(stringResource(R.string.password_wrong)) }) else null,
        )
        Button(onClick = { onSubmit(pw) }, enabled = pw.isNotEmpty()) { Text(stringResource(R.string.action_open)) }
    }
}

@Composable
internal fun PageThumb(vm: PdfStudioViewModel, page: Int, version: Int, aspect: Float, modifier: Modifier = Modifier, widthPx: Int = 320) {
    var bmp by remember(page, version) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, version) { bmp = vm.thumbnail(page, widthPx) }
    Box(modifier.aspectRatio(1f / aspect.coerceIn(0.2f, 5f)).background(Color.White), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize().fadeInOnce(b.generationId))
        else Box(Modifier.fillMaxSize().scanEffect())
    }
}

// ================= TAB TRANG =================

@Composable
private fun PagesTab(ui: PdfStudioUi, vm: PdfStudioViewModel) {
    val w = ui.work ?: return
    val sel = ui.selection
    var insertMenu by remember { mutableStateOf(false) }
    var showSplit by remember { mutableStateOf(false) }
    var showExtract by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val anchor = sel.maxOrNull() ?: (w.pageCount - 1)
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.apply(PdfOp.InsertImages(anchor, uris.map { it.toString() }))
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.apply(PdfOp.InsertPdf(anchor, uri.toString()))
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (sel.isEmpty()) stringResource(R.string.pdf_pages_hint) else stringResource(R.string.selected_n, sel.size),
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp),
            )
            ToolChip(Icons.Outlined.SelectAll, R.string.action_select_all) { vm.selectAll() }
            ToolChip(Icons.AutoMirrored.Outlined.RotateLeft, R.string.pdf_rotate_left, enabled = sel.isNotEmpty()) { vm.apply(PdfOp.Rotate(sel, -90), clearSelection = false) }
            ToolChip(Icons.AutoMirrored.Outlined.RotateRight, R.string.pdf_rotate_right, enabled = sel.isNotEmpty()) { vm.apply(PdfOp.Rotate(sel, 90), clearSelection = false) }
            ToolChip(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, R.string.pdf_move_earlier, enabled = sel.size == 1 && sel.first() > 0) {
                val p = sel.first(); vm.apply(PdfOp.Move(p, p - 1), clearSelection = true)
            }
            ToolChip(Icons.AutoMirrored.Outlined.KeyboardArrowRight, R.string.pdf_move_later, enabled = sel.size == 1 && sel.first() < w.pageCount - 1) {
                val p = sel.first(); vm.apply(PdfOp.Move(p, p + 1), clearSelection = true)
            }
            ToolChip(Icons.Outlined.DeleteOutline, R.string.action_delete, enabled = sel.isNotEmpty() && sel.size < w.pageCount) { confirmDelete = true }
            Box {
                ToolChip(Icons.Outlined.PostAdd, R.string.pdf_insert) { insertMenu = true }
                DropdownMenu(insertMenu, { insertMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.pdf_insert_blank)) }, leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) }, onClick = { insertMenu = false; vm.apply(PdfOp.InsertBlank(anchor)) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.pdf_insert_images)) }, leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, null) }, onClick = { insertMenu = false; pickImages.launch(arrayOf("image/*")) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.pdf_insert_pdf)) }, leadingIcon = { Icon(Icons.Outlined.FileCopy, null) }, onClick = { insertMenu = false; pickPdf.launch(arrayOf("application/pdf")) })
                }
            }
            ToolChip(Icons.Outlined.FileCopy, R.string.pdf_extract, enabled = sel.isNotEmpty()) { showExtract = true }
            ToolChip(Icons.Outlined.CallSplit, R.string.pdf_split, enabled = w.pageCount > 1) { showSplit = true }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(List(w.pageCount) { it }, key = { _, i -> "${w.version}-$i" }) { _, i ->
                val selected = i in sel
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.toggle(i) }) {
                    Box {
                        PageThumb(
                            vm, i, w.version, ui.pageSizes.getOrNull(i)?.aspect ?: 1.414f,
                            Modifier.fillMaxWidth().shadow(if (selected) 6.dp else 2.dp, RoundedCornerShape(4.dp))
                                .border(if (selected) 3.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(4.dp))
                                .graphicsLayer { val s = if (selected) 0.95f else 1f; scaleX = s; scaleY = s },
                        )
                        if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color.White, CircleShape))
                    }
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.pdf_delete_pages_title, sel.size)) },
            text = { Text(stringResource(R.string.pdf_delete_pages_body)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.apply(PdfOp.Delete(sel)) }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showExtract) {
        NameDialog(R.string.pdf_extract, "${w.name} (${PageRanges.format(sel.toList())})", onDismiss = { showExtract = false }) {
            showExtract = false; vm.extract(sel.sorted(), it)
        }
    }
    if (showSplit) SplitDialog(w.pageCount, w.name, onDismiss = { showSplit = false }) { groups, base -> showSplit = false; vm.split(groups, base) }
}

@Composable
internal fun ToolChip(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 10.dp)) {
        Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(label), fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
internal fun NameDialog(title: Int, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { OutlinedTextField(v, { v = it }, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) }, suffix = { Text(".pdf") }) },
        confirmButton = { TextButton(enabled = v.isNotBlank(), onClick = { onOk(v.trim()) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SplitDialog(pageCount: Int, name: String, onDismiss: () -> Unit, onSplit: (List<List<Int>>, String) -> Unit) {
    var mode by remember { mutableStateOf(0) }
    var every by remember { mutableStateOf("1") }
    var ranges by remember { mutableStateOf("") }
    val groups: List<List<Int>>? = when (mode) {
        0 -> every.toIntOrNull()?.takeIf { it in 1 until pageCount }?.let { PageRanges.chunks(pageCount, it) }
        else -> ranges.split(Regex("[;|/]")).map { it.trim() }.filter { it.isNotEmpty() }.map { PageRanges.parse(it, pageCount) ?: return@map null }.let { l -> if (l.isEmpty() || l.any { it == null }) null else l.filterNotNull() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_split)) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(mode == 0, { mode = 0 }); Text(stringResource(R.string.pdf_split_every))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(every, { every = it.filter(Char::isDigit).take(4) }, singleLine = true, modifier = Modifier.width(72.dp), enabled = mode == 0, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    Text(" " + stringResource(R.string.pdf_pages_unit))
                }
                Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(mode == 1, { mode = 1 }); Text(stringResource(R.string.pdf_split_ranges)) }
                OutlinedTextField(ranges, { ranges = it }, enabled = mode == 1, placeholder = { Text("1-3; 4-6; 7") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text(
                    if (groups != null) stringResource(R.string.pdf_split_result, groups.size) else stringResource(R.string.pdf_split_invalid, pageCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (groups != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = { TextButton(enabled = groups != null, onClick = { onSplit(groups!!, name) }) { Text(stringResource(R.string.pdf_split)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ================= TAB BẢO MẬT & TỐI ƯU =================

@Composable
private fun SecurityTab(ui: PdfStudioUi, vm: PdfStudioViewModel) {
    val w = ui.work ?: return
    var showWatermark by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf(false) }
    var showProtect by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                stringResource(R.string.pdf_info, w.pageCount, formatSize(ui.fileSize)) +
                    if (w.encrypted) "\n" + stringResource(R.string.pdf_was_encrypted) else "",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(14.dp),
            )
        }
        ActionCard(Icons.Outlined.Lock, R.string.pdf_protect, R.string.pdf_protect_desc) { showProtect = true }
        if (w.encrypted) ActionCard(Icons.Outlined.LockOpen, R.string.pdf_unlock, R.string.pdf_unlock_desc) { vm.save("${w.name} (không mật khẩu)", null, null) }
        ActionCard(Icons.Outlined.WaterDrop, R.string.pdf_watermark, R.string.pdf_watermark_desc) { showWatermark = true }
        ActionCard(Icons.Outlined.Compress, R.string.pdf_compress, R.string.pdf_compress_desc) { showCompress = true }
    }
    if (showProtect) ProtectDialog(w.name, onDismiss = { showProtect = false }) { name, p -> showProtect = false; vm.save(name, null, p) }
    if (showWatermark) WatermarkDialog(onDismiss = { showWatermark = false }) { op -> showWatermark = false; vm.apply(op) }
    if (showCompress) {
        var level by remember { mutableStateOf(CompressLevel.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showCompress = false },
            title = { Text(stringResource(R.string.pdf_compress)) },
            text = {
                Column {
                    CompressLevel.entries.forEach { l ->
                        Row(Modifier.fillMaxWidth().clickable { level = l }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(level == l, { level = l })
                            Text(stringResource(when (l) { CompressLevel.LOW -> R.string.compress_low; CompressLevel.MEDIUM -> R.string.compress_medium; CompressLevel.HIGH -> R.string.compress_high }))
                        }
                    }
                    Text(stringResource(R.string.compress_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showCompress = false; vm.apply(PdfOp.Compress(level)) }) { Text(stringResource(R.string.pdf_compress)) } },
            dismissButton = { TextButton(onClick = { showCompress = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ActionCard(icon: ImageVector, title: Int, desc: Int, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProtectDialog(name: String, onDismiss: () -> Unit, onOk: (String, Protection) -> Unit) {
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var print by remember { mutableStateOf(true) }
    var copy by remember { mutableStateOf(false) }
    var fileName by remember { mutableStateOf("$name (bảo mật)") }
    val valid = pw.length >= 4 && pw == pw2
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_protect)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(fileName, { fileName = it }, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) })
                OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text(stringResource(R.string.password_label)) }, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(
                    pw2, { pw2 = it }, singleLine = true, label = { Text(stringResource(R.string.password_confirm)) }, visualTransformation = PasswordVisualTransformation(),
                    isError = pw2.isNotEmpty() && pw != pw2,
                )
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(print, { print = it }); Text(stringResource(R.string.pdf_allow_print)) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(copy, { copy = it }); Text(stringResource(R.string.pdf_allow_copy)) }
                Text(stringResource(R.string.pdf_protect_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(enabled = valid && fileName.isNotBlank(), onClick = { onOk(fileName.trim(), Protection(pw, pw, print, copy)) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun WatermarkDialog(onDismiss: () -> Unit, onOk: (PdfOp.Watermark) -> Unit) {
    var text by remember { mutableStateOf("VIGO") }
    var opacity by remember { mutableFloatStateOf(0.2f) }
    var size by remember { mutableFloatStateOf(60f) }
    var color by remember { mutableStateOf(0xFF808080.toInt()) }
    val colors = listOf(0xFF808080.toInt(), 0xFFE5484D.toInt(), 0xFF3346D3.toInt(), 0xFF1F9D55.toInt())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_watermark)) },
        text = {
            Column {
                OutlinedTextField(text, { text = it }, singleLine = true, label = { Text(stringResource(R.string.watermark_text)) })
                Text(stringResource(R.string.watermark_opacity, (opacity * 100).toInt()), style = MaterialTheme.typography.labelMedium)
                Slider(opacity, { opacity = it }, valueRange = 0.05f..0.8f)
                Text(stringResource(R.string.watermark_size, size.toInt()), style = MaterialTheme.typography.labelMedium)
                Slider(size, { size = it }, valueRange = 20f..140f)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.forEach { c ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                                .border(if (c == color) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onOk(PdfOp.Watermark(text.trim(), opacity, size, color)) }) { Text(stringResource(R.string.action_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SaveDialog(ui: PdfStudioUi, vm: PdfStudioViewModel, onDismiss: () -> Unit) {
    val w = ui.work ?: return
    var name by remember { mutableStateOf("${w.name} (đã sửa)") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) { vm.save(name, uri, null); onDismiss() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_save_new)) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) }, suffix = { Text(".pdf") })
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.pdf_save_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (w.encrypted) Text(stringResource(R.string.pdf_save_encrypted_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { pick.launch("${name.trim()}.pdf") }) { Text(stringResource(R.string.exp_loc_pick)) }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.save(name.trim(), null, null); onDismiss() }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

