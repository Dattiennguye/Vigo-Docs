package com.vigo.docs.feature.ocr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.common.ExternalActions
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.VigoColors
import com.vigo.docs.core.designsystem.formatSize
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.ExportFormat
import com.vigo.docs.domain.ocr.OcrDocument

private data class FormatInfo(val format: ExportFormat, val title: Int, val desc: Int, val warning: Int?)

private val formats = listOf(
    FormatInfo(ExportFormat.PDF_SEARCHABLE, R.string.exp_pdf, R.string.exp_pdf_desc, null),
    FormatInfo(ExportFormat.PDF_CLEAN, R.string.exp_pdf_clean, R.string.exp_pdf_clean_desc, null),
    FormatInfo(ExportFormat.DOCX, R.string.exp_docx, R.string.exp_docx_desc, R.string.exp_warn_layout),
    FormatInfo(ExportFormat.XLSX, R.string.exp_xlsx, R.string.exp_xlsx_desc, R.string.exp_warn_xlsx),
    FormatInfo(ExportFormat.TXT, R.string.exp_txt, R.string.exp_txt_desc, R.string.exp_warn_txt),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportSheet(doc: OcrDocument, vm: OcrStudioViewModel, onDismiss: () -> Unit, onOpenDocument: (Long) -> Unit) {
    val state by vm.export.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var format by rememberSaveable { mutableStateOf(ExportFormat.PDF_SEARCHABLE) }
    var name by rememberSaveable { mutableStateOf(doc.title) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var estimate by remember { mutableStateOf<Long?>(null) }
    val hasTables = remember(doc) { doc.pages.any { p -> p.blocks.any { it.type == BlockType.TABLE } } }
    LaunchedEffect(format) { estimate = null; estimate = vm.estimate(format) }

    val pickTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        if (uri != null) vm.export(format, name, uri)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            when (val s = state) {
                ExportState.Running -> Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ScanningPaper(width = 80.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.exp_running), style = MaterialTheme.typography.titleMedium)
                }
                is ExportState.Done -> Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.CheckCircle, null, tint = VigoColors.Sheet, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.exp_done), style = MaterialTheme.typography.titleMedium)
                    Text(formatSize(s.result.sizeBytes), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { ExternalActions.share(context, listOf(s.result.uri to s.format.mime)) }) { Text(stringResource(R.string.action_share)) }
                        Button(onClick = { s.result.documentId?.let(onOpenDocument); onDismiss() }) { Text(stringResource(R.string.action_open)) }
                    }
                }
                ExportState.Failed, ExportState.Idle -> {
                    Text(stringResource(R.string.exp_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.exp_input, doc.pages.size),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    formats.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable { format = f.format }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = format == f.format, onClick = { format = f.format })
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(f.title), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(f.desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    val info = formats.first { it.format == format }
                    val warning = if (format == ExportFormat.XLSX && hasTables) null else info.warning
                    if (warning != null) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, null, tint = VigoColors.Warning, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(warning), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text(stringResource(R.string.exp_file_name)) },
                        suffix = { Text(".${format.extension}") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.exp_location), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Row(Modifier.fillMaxWidth().clickable { custom = false }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(!custom, { custom = false }); Text(stringResource(R.string.exp_loc_app), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(Modifier.fillMaxWidth().clickable { custom = true }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(custom, { custom = true }); Text(stringResource(R.string.exp_loc_pick), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        stringResource(R.string.exp_summary, stringResource(info.title), estimate?.let { "≈ " + formatSize(it) } ?: "…"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    if (s == ExportState.Failed) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                            Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.exp_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            if (custom) pickTarget.launch("${name.trim()}.${format.extension}") else vm.export(format, name.trim(), null)
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(stringResource(R.string.ocr_export)) }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
