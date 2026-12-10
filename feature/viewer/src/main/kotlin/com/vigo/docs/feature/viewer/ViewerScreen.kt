package com.vigo.docs.feature.viewer

import androidx.compose.foundation.layout.navigationBarsPadding
import com.vigo.docs.core.designsystem.ToolStrip
import com.vigo.docs.core.designsystem.ToolChip
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.vigo.docs.core.common.ExternalActions
import com.vigo.docs.core.designsystem.DocumentInfoDialog
import com.vigo.docs.core.designsystem.DocumentThumb
import com.vigo.docs.core.designsystem.FormatBadge
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.formatSize
import com.vigo.docs.domain.model.DocCategory
import com.vigo.docs.domain.model.Document

@Composable
fun ViewerScreen(
    onBack: () -> Unit,
    onOcr: (Long) -> Unit = {},
    onOffice: (Long) -> Unit = {},
    extraTools: @Composable (Document) -> Unit = {},
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val live by viewModel.document.collectAsStateWithLifecycle()

    when (val s = state) {
        ViewerState.Loading -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            ScanningPaper(width = 96.dp)
        }
        is ViewerState.Pdf -> PdfViewer(s, live ?: s.doc, viewModel, onBack, onOcr, extraTools)
        is ViewerState.NeedPassword -> SimpleScaffold(s.doc, onBack) { PasswordContent(s.wrong, viewModel::submitPassword) }
        is ViewerState.Image -> SimpleScaffold(live ?: s.doc, onBack, onOcr = { onOcr(s.doc.id) }, tools = extraTools) { ImageContent(s.doc) }
        is ViewerState.Text -> SimpleScaffold(live ?: s.doc, onBack, tools = extraTools) { TextContent(s) }
        is ViewerState.Csv -> SimpleScaffold(live ?: s.doc, onBack, tools = extraTools) { CsvContent(s) }
        is ViewerState.External -> SimpleScaffold(live ?: s.doc, onBack) { ExternalContent(live ?: s.doc) }
        is ViewerState.Office -> {
            LaunchedEffect(s.doc.id) { onOffice(s.doc.id) }
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { ScanningPaper(width = 96.dp) }
        }
        is ViewerState.Error -> SimpleScaffold(s.doc, onBack) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(16.dp))
                Text(stringResource(s.message), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleScaffold(
    doc: Document?,
    onBack: () -> Unit,
    onOcr: (() -> Unit)? = null,
    tools: (@Composable (Document) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(doc?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    if (doc != null) {
                        IconButton(onClick = { ExternalActions.share(context, listOf(doc.uri to doc.mimeType)) }) {
                            Icon(Icons.Outlined.Share, stringResource(R.string.action_share))
                        }
                        IconButton(onClick = { showInfo = true }) { Icon(Icons.Outlined.Info, stringResource(R.string.action_info)) }
                    }
                },
            )
        },
        bottomBar = {
            if (doc != null && (tools != null || onOcr != null)) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                    ToolStrip(Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = PaddingValues(12.dp)) {
                        if (onOcr != null) ToolChip(Icons.Outlined.DocumentScanner, stringResource(R.string.action_ocr), onOcr)
                        tools?.invoke(doc)
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) { content() }
    }
    if (showInfo && doc != null) DocumentInfoDialog(doc) { showInfo = false }
}

@Composable
private fun PasswordContent(wrong: Boolean, onSubmit: (String) -> Unit) {
    var pw by rememberSaveable { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(80.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.password_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.password_body), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = pw,
            onValueChange = { pw = it },
            singleLine = true,
            isError = wrong,
            supportingText = if (wrong) ({ Text(stringResource(R.string.password_wrong)) }) else null,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null)
                }
            },
            label = { Text(stringResource(R.string.password_label)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onSubmit(pw) }, enabled = pw.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text(stringResource(R.string.action_open))
        }
    }
}

@Composable
private fun ImageContent(doc: Document) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    offset = if (scale == 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                })
            },
    ) {
        AsyncImage(
            model = android.net.Uri.parse(doc.uri),
            contentDescription = doc.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale; scaleY = scale
                translationX = offset.x; translationY = offset.y
            },
        )
    }
}

@Composable
private fun TextContent(s: ViewerState.Text) {
    Column(Modifier.fillMaxSize()) {
        if (s.truncated) Notice(stringResource(R.string.text_truncated))
        SelectionContainer {
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                itemsIndexed(s.lines) { _, line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CsvContent(s: ViewerState.Csv) {
    val cellWidth = 140.dp
    Column(Modifier.fillMaxSize()) {
        if (s.truncated) Notice(stringResource(R.string.csv_truncated))
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            LazyColumn(Modifier.width(cellWidth * s.columns.coerceAtLeast(1) + 48.dp).fillMaxHeight()) {
                if (s.rows.isNotEmpty()) {
                    stickyHeader {
                        CsvRow(0, s.rows.first(), s.columns, cellWidth, header = true)
                    }
                }
                itemsIndexed(s.rows.drop(1)) { i, row -> CsvRow(i + 1, row, s.columns, cellWidth, header = false) }
            }
        }
    }
}

@Composable
private fun CsvRow(index: Int, row: List<String>, columns: Int, cellWidth: androidx.compose.ui.unit.Dp, header: Boolean) {
    Column {
        Row(
            Modifier.background(if (header) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface),
        ) {
            Text(
                if (header) "" else index.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(48.dp).padding(8.dp),
            )
            repeat(columns) { c ->
                Text(
                    row.getOrNull(c).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(cellWidth).padding(8.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ExternalContent(doc: Document) {
    val context = LocalContext.current
    val isOffice = doc.format.category in setOf(DocCategory.DOCUMENT, DocCategory.SHEET, DocCategory.SLIDE)
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        DocumentThumb(doc, size = 88.dp)
        Spacer(Modifier.height(18.dp))
        Text(doc.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FormatBadge(doc.format)
            Spacer(Modifier.width(8.dp))
            Text(formatSize(doc.fileSize), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
            Text(
                stringResource(if (isOffice) R.string.external_office_note else R.string.external_note, doc.format.label),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                if (!ExternalActions.openWith(context, doc.uri, doc.mimeType)) {
                    Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(Icons.Outlined.OpenInNew, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_open_with))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { ExternalActions.share(context, listOf(doc.uri to doc.mimeType)) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(Icons.Outlined.Share, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_share))
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
