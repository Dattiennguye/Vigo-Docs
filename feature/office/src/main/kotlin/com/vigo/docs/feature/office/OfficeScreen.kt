package com.vigo.docs.feature.office

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.EditOff
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.common.ExternalActions
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeScreen(onBack: () -> Unit, onOpenDocument: (Long) -> Unit, onTranslate: (Long) -> Unit = {}, viewModel: OfficeViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSave by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var slideshow by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is OfficeEvent.Saved -> { Toast.makeText(context, R.string.office_saved, Toast.LENGTH_SHORT).show(); onOpenDocument(e.id) }
                OfficeEvent.Failed -> Toast.makeText(context, R.string.exp_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    BackHandler(enabled = ui.dirty) { confirmLeave = true }

    val content = ui.content
    if (slideshow && content is OfficeContent.Slides) {
        Slideshow(content.p) { slideshow = false }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ui.doc?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        if (ui.editing) Text(stringResource(R.string.office_editing), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                },
                navigationIcon = { IconButton(onClick = { if (ui.dirty) confirmLeave = true else onBack() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    if (ui.editing) {
                        IconButton(onClick = viewModel::undo, enabled = ui.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.action_undo)) }
                        IconButton(onClick = viewModel::redo, enabled = ui.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.action_redo)) }
                    }
                    ui.doc?.let { d -> if (!ui.editing) IconButton(onClick = { onTranslate(d.id) }) { Icon(Icons.Outlined.Translate, stringResource(R.string.tool_translate)) } }
                    when (content) {
                        is OfficeContent.Slides -> IconButton(onClick = { slideshow = true }) { Icon(Icons.Outlined.Slideshow, stringResource(R.string.office_present)) }
                        null -> Unit
                        else -> IconButton(onClick = { viewModel.setEditing(!ui.editing) }) {
                            Icon(if (ui.editing) Icons.Outlined.EditOff else Icons.Outlined.Edit, stringResource(R.string.action_edit))
                        }
                    }
                    if (content != null) {
                        FilledTonalButton(onClick = { showSave = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                            Icon(Icons.Outlined.IosShare, null); Text(" " + stringResource(if (ui.dirty) R.string.action_save else R.string.ocr_export))
                        }
                    }
                    ui.doc?.let { d ->
                        IconButton(onClick = { if (!ExternalActions.openWith(context, d.uri, d.mimeType)) Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show() }) {
                            Icon(Icons.Outlined.OpenInNew, stringResource(R.string.action_open_with))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ui.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ScanningPaper() }
                ui.error || content == null -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.office_parse_error), textAlign = TextAlign.Center)
                }
                content is OfficeContent.Word -> WordView(content.doc, ui.editing, viewModel)
                content is OfficeContent.Sheets -> SheetView(content.wb, ui, viewModel)
                content is OfficeContent.Slides -> SlidesView(content.p)
            }
        }
    }

    if (showSave && content != null) {
        val formats = when (content) {
            is OfficeContent.Word -> listOf(SaveFormat.DOCX, SaveFormat.PDF, SaveFormat.HTML)
            is OfficeContent.Sheets -> listOf(SaveFormat.XLSX, SaveFormat.CSV, SaveFormat.PDF)
            is OfficeContent.Slides -> listOf(SaveFormat.PDF)
        }
        var fmt by remember { mutableStateOf(formats.first()) }
        var name by remember { mutableStateOf(ui.doc?.name?.substringBeforeLast('.')?.let { if (ui.dirty) "$it (đã sửa)" else it }.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text(stringResource(R.string.office_save_title)) },
            text = {
                Column {
                    formats.forEach { f ->
                        Row(Modifier.fillMaxWidth().clickable { fmt = f }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(fmt == f, { fmt = f }); Text(f.ext.uppercase())
                        }
                    }
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.exp_file_name)) }, suffix = { Text(".${fmt.ext}") })
                    Text(stringResource(R.string.office_save_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { showSave = false; viewModel.saveAs(fmt, name.trim()) }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showSave = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.office_unsaved_title)) },
            text = { Text(stringResource(R.string.office_unsaved_body)) },
            confirmButton = { TextButton(onClick = { confirmLeave = false; showSave = true }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false; onBack() }) { Text(stringResource(R.string.office_discard)) } },
        )
    }
}

