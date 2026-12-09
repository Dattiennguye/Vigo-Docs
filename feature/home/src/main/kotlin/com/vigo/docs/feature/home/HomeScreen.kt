package com.vigo.docs.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.designsystem.ComingSoonDialog
import com.vigo.docs.core.designsystem.DocumentRow
import com.vigo.docs.core.designsystem.EmptyState
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.SectionHeader
import com.vigo.docs.core.designsystem.rememberDocumentPicker

private data class Tool(val icon: ImageVector, val title: Int, val ready: Boolean, val tint: Color)

@Composable
fun HomeScreen(
    onOpenDocument: (Long) -> Unit,
    onOpenLibrary: (focusSearch: Boolean) -> Unit,
    onSeeRecent: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val pick = rememberDocumentPicker { viewModel.import(it) }
    var comingSoon by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                is HomeEvent.Open -> onOpenDocument(e.id)
                HomeEvent.ShowLibrary -> onOpenLibrary(false)
                is HomeEvent.ImportFailed -> snackbar.showSnackbar(context.getString(R.string.import_failed, e.count))
            }
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val tools = listOf(
        Tool(Icons.Outlined.FolderOpen, R.string.tool_open, true, primary),
        Tool(Icons.Outlined.DocumentScanner, R.string.tool_scan, false, Color(0xFF0E9F8E)),
        Tool(Icons.Outlined.TextSnippet, R.string.tool_ocr, false, Color(0xFF7A4CE0)),
        Tool(Icons.Outlined.EditNote, R.string.tool_edit_pdf, false, Color(0xFFE5484D)),
        Tool(Icons.Outlined.SwapHoriz, R.string.tool_convert, false, Color(0xFFF2771A)),
        Tool(Icons.Outlined.AutoAwesome, R.string.tool_ai, false, Color(0xFF2F6FED)),
    )

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(primary),
                            contentAlignment = Alignment.Center,
                        ) { Text("V", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black, fontSize = 20.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).clickable { onOpenLibrary(true) },
                    ) {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    SectionHeader(stringResource(R.string.home_quick_actions))
                    Spacer(Modifier.height(12.dp))
                    tools.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                            row.forEach { t ->
                                ToolTile(
                                    tool = t,
                                    modifier = Modifier.weight(1f),
                                    onClick = { if (t.ready) pick() else comingSoon = t.title },
                                )
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    stringResource(R.string.home_recent),
                    modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    if (!recent.isNullOrEmpty()) TextButton(onClick = onSeeRecent) { Text(stringResource(R.string.action_see_all)) }
                }
            }
            val list = recent
            if (list != null && list.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = stringResource(R.string.home_empty_title),
                        message = stringResource(R.string.home_empty_body),
                        actionLabel = stringResource(R.string.tool_open),
                        onAction = pick,
                    )
                }
            } else if (list != null) {
                items(list, key = { it.id }) { doc ->
                    DocumentRow(
                        doc = doc,
                        onClick = { onOpenDocument(doc.id) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (importing) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    comingSoon?.let { ComingSoonDialog(stringResource(it)) { comingSoon = null } }
}

@Composable
private fun ToolTile(tool: Tool, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.aspectRatio(1f).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize().padding(10.dp)) {
            if (!tool.ready) {
                Text(
                    stringResource(R.string.badge_soon),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tool.tint.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(tool.icon, null, tint = tool.tint) }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(tool.title),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}
