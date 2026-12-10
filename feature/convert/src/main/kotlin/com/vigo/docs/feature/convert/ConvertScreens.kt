package com.vigo.docs.feature.convert

import androidx.compose.foundation.layout.navigationBarsPadding
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.designsystem.DocumentRow
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.VigoColors
import com.vigo.docs.core.designsystem.color
import com.vigo.docs.core.designsystem.formatSize
import com.vigo.docs.core.designsystem.pressScale
import com.vigo.docs.core.designsystem.staggeredEnter
import com.vigo.docs.domain.convert.ConversionType
import com.vigo.docs.domain.convert.ImagePageSize
import com.vigo.docs.domain.model.DocCategory
import com.vigo.docs.domain.ocr.JobStatus

private data class Card(val type: ConversionType?, val from: String, val to: String, val category: DocCategory, val title: Int)

private val cards = listOf(
    Card(ConversionType.PDF_TO_DOCX, "PDF", "DOCX", DocCategory.PDF, R.string.cv_pdf_docx),
    Card(ConversionType.PDF_TO_XLSX, "PDF", "XLSX", DocCategory.PDF, R.string.cv_pdf_xlsx),
    Card(ConversionType.PDF_TO_JPG, "PDF", "JPG", DocCategory.PDF, R.string.cv_pdf_jpg),
    Card(ConversionType.PDF_TO_PNG, "PDF", "PNG", DocCategory.PDF, R.string.cv_pdf_png),
    Card(ConversionType.PDF_TO_TXT, "PDF", "TXT", DocCategory.PDF, R.string.cv_pdf_txt),
    Card(ConversionType.MERGE_PDF, "PDF+PDF", "PDF", DocCategory.PDF, R.string.cv_merge),
    Card(ConversionType.IMAGES_TO_PDF, "JPG/PNG", "PDF", DocCategory.IMAGE, R.string.cv_img_pdf),
    Card(null, "JPG/PNG", "DOCX/XLSX", DocCategory.IMAGE, R.string.cv_scan_office),
    Card(ConversionType.DOCX_TO_PDF, "DOCX", "PDF", DocCategory.DOCUMENT, R.string.cv_docx_pdf),
    Card(ConversionType.DOCX_TO_TXT, "DOCX", "TXT", DocCategory.DOCUMENT, R.string.cv_docx_txt),
    Card(ConversionType.DOCX_TO_HTML, "DOCX", "HTML", DocCategory.DOCUMENT, R.string.cv_docx_html),
    Card(ConversionType.XLSX_TO_PDF, "XLSX", "PDF", DocCategory.SHEET, R.string.cv_xlsx_pdf),
    Card(ConversionType.XLSX_TO_CSV, "XLSX", "CSV", DocCategory.SHEET, R.string.cv_xlsx_csv),
    Card(ConversionType.CSV_TO_XLSX, "CSV", "XLSX", DocCategory.SHEET, R.string.cv_csv_xlsx),
    Card(ConversionType.PPTX_TO_PDF, "PPTX", "PDF", DocCategory.SLIDE, R.string.cv_pptx_pdf),
    Card(ConversionType.TXT_TO_PDF, "TXT", "PDF", DocCategory.DOCUMENT, R.string.cv_txt_pdf),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConvertHomeScreen(onBack: () -> Unit, onSetup: (ConversionType, Long?) -> Unit, onOcr: () -> Unit, viewModel: ConvertHomeViewModel = hiltViewModel()) {
    val doc by viewModel.document.collectAsStateWithLifecycle()
    val list = doc?.let { d -> cards.filter { it.type?.accepts(d.format) == true } } ?: cards
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.convert_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    doc?.let { stringResource(R.string.convert_for_doc, it.name) } ?: stringResource(R.string.convert_subtitle),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (list.isEmpty()) item { Text(stringResource(R.string.convert_none_for_format), style = MaterialTheme.typography.bodyMedium) }
            // Chia nhóm theo loại tệp nguồn để dễ tìm
            val groups = list.groupBy { groupOf(it) }.toSortedMap()
            var idx = 0
            groups.forEach { (g, cs) ->
                item(key = "h$g") {
                    Text(stringResource(groupTitle(g)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                }
                cs.forEach { c ->
                val i = idx++
                item(key = c.title) {
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().staggeredEnter(i, true).pressScale(interaction, 0.97f).clip(RoundedCornerShape(16.dp))
                        .clickable(interaction, ripple()) { if (c.type == null) onOcr() else onSetup(c.type, viewModel.docId) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Badge(c.from, c.category.color())
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(horizontal = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Badge(c.to, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(c.title), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                }
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text, color = color, fontWeight = FontWeight.Bold, fontSize = 11.sp,
        modifier = Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

private fun groupOf(c: Card): Int = when (c.category) {
    DocCategory.PDF -> 0
    DocCategory.IMAGE -> 1
    DocCategory.DOCUMENT -> 2
    DocCategory.SHEET -> 3
    else -> 4
}

private fun groupTitle(g: Int) = when (g) {
    0 -> R.string.cv_group_pdf
    1 -> R.string.cv_group_image
    2 -> R.string.cv_group_doc
    3 -> R.string.cv_group_sheet
    else -> R.string.cv_group_slide
}

private fun ConversionType.title() = cards.firstOrNull { it.type == this }?.title ?: R.string.convert_title

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConvertSetupScreen(onBack: () -> Unit, onJob: (String) -> Unit, viewModel: ConvertSetupViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val candidates by viewModel.candidates.collectAsStateWithLifecycle()
    val type = viewModel.type
    val context = LocalContext.current
    var pickLibrary by remember { mutableStateOf(false) }
    val mimes = when (type) {
        ConversionType.IMAGES_TO_PDF -> arrayOf("image/*")
        ConversionType.DOCX_TO_PDF, ConversionType.DOCX_TO_TXT, ConversionType.DOCX_TO_HTML -> arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/octet-stream")
        ConversionType.XLSX_TO_PDF, ConversionType.XLSX_TO_CSV -> arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "application/octet-stream")
        ConversionType.CSV_TO_XLSX -> arrayOf("text/csv", "text/comma-separated-values", "text/plain")
        ConversionType.PPTX_TO_PDF -> arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation", "application/octet-stream")
        ConversionType.TXT_TO_PDF -> arrayOf("text/plain")
        else -> arrayOf("application/pdf")
    }
    val pickDevice = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) viewModel.addFromDevice(it) }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            viewModel.setTree(uri)
        }
    }
    val multiOut = !type.combinesInputs && ui.inputs.size > 1

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(type.title()), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                    if (type == ConversionType.MERGE_PDF && ui.inputs.size < 2) {
                        Text(stringResource(R.string.cv_merge_need_two), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Button(
                        enabled = ui.inputs.isNotEmpty() && !ui.importing && (type != ConversionType.MERGE_PDF || ui.inputs.size >= 2),
                        onClick = { viewModel.start()?.let(onJob) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(stringResource(R.string.cv_start)) }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(stringResource(R.string.cv_inputs, ui.inputs.size), style = MaterialTheme.typography.titleSmall)
            if (ui.importing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 4.dp))
            ui.inputs.forEachIndexed { i, d ->
                DocumentRow(
                    doc = d, onClick = {}, modifier = Modifier.padding(vertical = 3.dp),
                    trailing = {
                        Row {
                            if (type.combinesInputs) {
                                IconButton(onClick = { viewModel.move(i, -1) }, enabled = i > 0) { Icon(Icons.Outlined.KeyboardArrowUp, null) }
                                IconButton(onClick = { viewModel.move(i, 1) }, enabled = i < ui.inputs.lastIndex) { Icon(Icons.Outlined.KeyboardArrowDown, null) }
                            }
                            IconButton(onClick = { viewModel.remove(d.id) }) { Icon(Icons.Outlined.Close, stringResource(R.string.action_delete)) }
                        }
                    },
                )
            }
            if (ui.rejected > 0) Text(stringResource(R.string.cv_rejected, ui.rejected), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                OutlinedButton(onClick = { pickLibrary = true }) { Icon(Icons.Outlined.LibraryBooks, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cv_from_library)) }
                OutlinedButton(onClick = { pickDevice.launch(mimes) }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cv_from_device)) }
            }

            // ---- tuỳ chọn ----
            val o = ui.options
            when (type) {
                ConversionType.IMAGES_TO_PDF -> {
                    Text(stringResource(R.string.cv_page_size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(o.pageSize == ImagePageSize.A4, { viewModel.setOptions(o.copy(pageSize = ImagePageSize.A4)) }, label = { Text("A4") })
                        FilterChip(o.pageSize == ImagePageSize.FIT, { viewModel.setOptions(o.copy(pageSize = ImagePageSize.FIT)) }, label = { Text(stringResource(R.string.cv_fit_image)) })
                    }
                    SwitchRow(R.string.cv_combine, o.combine) { viewModel.setOptions(o.copy(combine = it)) }
                }
                ConversionType.PDF_TO_JPG, ConversionType.PDF_TO_PNG -> {
                    Text(stringResource(R.string.cv_dpi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(72, 150, 300).forEach { dpi -> FilterChip(o.dpi == dpi, { viewModel.setOptions(o.copy(dpi = dpi)) }, label = { Text("$dpi DPI") }) }
                    }
                    RangeField(o.pageRange) { viewModel.setOptions(o.copy(pageRange = it)) }
                    if (ui.treeUri == null) SwitchRow(R.string.cv_zip, o.zipImages) { viewModel.setOptions(o.copy(zipImages = it)) }
                }
                ConversionType.PDF_TO_DOCX, ConversionType.PDF_TO_TXT, ConversionType.PDF_TO_XLSX -> RangeField(o.pageRange) { viewModel.setOptions(o.copy(pageRange = it)) }
                else -> Unit
            }

            if (!multiOut) {
                OutlinedTextField(
                    ui.outputName, viewModel::setName, singleLine = true,
                    label = { Text(stringResource(R.string.exp_file_name)) }, suffix = { Text(".${type.outputExt}") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            } else {
                Text(stringResource(R.string.cv_multi_names), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }

            Text(stringResource(R.string.exp_location), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().clickable { viewModel.setTree(null) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(ui.treeUri == null, { viewModel.setTree(null) }); Text(stringResource(R.string.exp_loc_app))
            }
            Row(Modifier.fillMaxWidth().clickable { pickTree.launch(null) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(ui.treeUri != null, { pickTree.launch(null) })
                Column {
                    Text(stringResource(R.string.cv_loc_folder))
                    ui.treeUri?.let { Text(it.lastPathSegment.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Spacer(Modifier.weight(1f)); Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---- tóm tắt trước khi chuyển ----
            val inFormats = ui.inputs.map { it.format.label }.distinct().joinToString(", ").ifEmpty { "—" }
            val inSize = ui.inputs.sumOf { it.fileSize }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.cv_summary_in, inFormats, ui.inputs.size), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.cv_summary_out, type.outputExt.uppercase()), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.cv_summary_size, estimate(type, inSize)), style = MaterialTheme.typography.bodySmall)
                    if (type.layoutRisk) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = VigoColors.Warning, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(warning(type)), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (pickLibrary) LibraryPicker(candidates.filter { c -> ui.inputs.none { it.id == c.id } }, onDismiss = { pickLibrary = false }) { viewModel.addFromLibrary(it); pickLibrary = false }
}

private fun warning(t: ConversionType) = when (t) {
    ConversionType.PDF_TO_DOCX, ConversionType.PDF_TO_TXT -> R.string.cv_warn_pdf_text
    ConversionType.PDF_TO_XLSX -> R.string.cv_warn_pdf_xlsx
    ConversionType.DOCX_TO_PDF, ConversionType.XLSX_TO_PDF, ConversionType.PPTX_TO_PDF -> R.string.cv_warn_office_pdf
    else -> R.string.exp_warn_layout
}

private fun estimate(t: ConversionType, inSize: Long): String {
    if (inSize <= 0) return "—"
    val k = when (t) {
        ConversionType.PDF_TO_TXT, ConversionType.DOCX_TO_TXT, ConversionType.XLSX_TO_CSV -> 0.05
        ConversionType.PDF_TO_DOCX, ConversionType.PDF_TO_XLSX -> 0.15
        ConversionType.PDF_TO_JPG -> 1.5
        ConversionType.PDF_TO_PNG -> 4.0
        ConversionType.IMAGES_TO_PDF -> 0.8
        else -> 1.0
    }
    return "≈ " + formatSize((inSize * k).toLong())
}

@Composable
private fun SwitchRow(label: Int, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(value, onChange)
    }
}

@Composable
private fun RangeField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, singleLine = true,
        label = { Text(stringResource(R.string.cv_page_range)) },
        placeholder = { Text(stringResource(R.string.cv_page_range_hint)) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
private fun LibraryPicker(docs: List<com.vigo.docs.domain.model.Document>, onDismiss: () -> Unit, onPick: (Set<Long>) -> Unit) {
    var sel by remember { mutableStateOf(emptySet<Long>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cv_from_library)) },
        text = {
            if (docs.isEmpty()) Text(stringResource(R.string.cv_library_empty))
            else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(docs, key = { it.id }) { d ->
                    Row(Modifier.fillMaxWidth().clickable { sel = if (d.id in sel) sel - d.id else sel + d.id }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(d.id in sel, { sel = if (d.id in sel) sel - d.id else sel + d.id })
                        Text(d.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = sel.isNotEmpty(), onClick = { onPick(sel) }) { Text(stringResource(R.string.action_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun ConvertJobScreen(onBack: () -> Unit, onOpenDocument: (Long) -> Unit, viewModel: ConvertJobViewModel = hiltViewModel()) {
    val job by viewModel.job.collectAsStateWithLifecycle()
    val outputs by viewModel.outputs.collectAsStateWithLifecycle()
    val j = job
    LaunchedEffect(j?.status) { if (j?.status == JobStatus.DONE) viewModel.loadOutputs(j.outputs) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        when (j?.status) {
            JobStatus.DONE -> {
                Icon(Icons.Outlined.CheckCircle, null, tint = VigoColors.Sheet, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.cv_done, outputs.size), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(outputs, key = { it.id }) { d -> DocumentRow(d, onClick = { onOpenDocument(d.id) }, modifier = Modifier.padding(vertical = 3.dp)) }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_close)) }
            }
            JobStatus.FAILED, null -> {
                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(
                        when (j?.error) {
                            "PASSWORD" -> R.string.cv_err_password
                            "PARSE" -> R.string.cv_err_parse
                            "RANGE" -> R.string.cv_err_range
                            "READ" -> R.string.ocr_err_read
                            else -> R.string.cv_err_generic
                        },
                    ),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
            }
            JobStatus.CANCELLED -> { LaunchedEffect(Unit) { onBack() } }
            else -> {
                ScanningPaper(width = 110.dp)
                Spacer(Modifier.height(24.dp))
                val jj = j!!
                Text(stringResource(R.string.cv_running), style = MaterialTheme.typography.titleLarge)
                Text(jj.title, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(progress = { jj.progress }, modifier = Modifier.fillMaxWidth())
                if (jj.total > 0) Text("${jj.done} / ${jj.total}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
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

