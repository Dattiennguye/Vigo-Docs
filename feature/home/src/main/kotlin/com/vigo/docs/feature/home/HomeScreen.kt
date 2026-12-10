package com.vigo.docs.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ripple
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import com.vigo.docs.core.designsystem.LocalReducedMotion
import com.vigo.docs.core.designsystem.ProcessingOverlay
import com.vigo.docs.core.designsystem.VigoMotion
import com.vigo.docs.core.designsystem.pressScale
import com.vigo.docs.core.designsystem.staggeredEnter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Translate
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

/** Hiệu ứng mở đầu chỉ chạy lần đầu vào Trang chủ trong mỗi lần mở app. */
private object HomeIntro {
    private var played = false
    fun consume(): Boolean = (!played).also { played = true }
}

private data class Tool(val icon: ImageVector, val title: Int, val ready: Boolean, val tint: Color, val action: (() -> Unit)? = null)

@Composable
fun HomeScreen(
    onOpenDocument: (Long) -> Unit,
    onOpenLibrary: (focusSearch: Boolean) -> Unit,
    onSeeRecent: () -> Unit,
    onScan: () -> Unit = {},
    onOcrImages: () -> Unit = {},
    onOcrResults: () -> Unit = {},
    onPdfTools: () -> Unit = {},
    onConvert: () -> Unit = {},
    onAi: () -> Unit = {},
    onTranslate: () -> Unit = {},
    pdfToolsReady: Boolean = false,
    convertReady: Boolean = false,
    aiReady: Boolean = false,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val pick = rememberDocumentPicker { viewModel.import(it) }
    var comingSoon by rememberSaveable { mutableStateOf<Int?>(null) }
    val intro = remember { HomeIntro.consume() }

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
    val reduced = LocalReducedMotion.current
    val tools = listOf(
        Tool(Icons.Outlined.FolderOpen, R.string.tool_open, true, primary, pick),
        Tool(Icons.Outlined.DocumentScanner, R.string.tool_scan, true, Color(0xFF0E9F8E), onScan),
        Tool(Icons.Outlined.TextSnippet, R.string.tool_ocr, true, Color(0xFF7A4CE0), onOcrImages),
        Tool(Icons.Outlined.EditNote, R.string.tool_edit_pdf, pdfToolsReady, Color(0xFFE5484D), onPdfTools),
        Tool(Icons.Outlined.SwapHoriz, R.string.tool_convert, convertReady, Color(0xFFF2771A), onConvert),
        Tool(Icons.Outlined.Translate, R.string.tool_translate, true, Color(0xFF0B8BD9), onTranslate),
        Tool(Icons.Outlined.AutoAwesome, R.string.tool_ai, aiReady, Color(0xFF2F6FED), onAi),
    )

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 8.dp)) {
                    Row(Modifier.staggeredEnter(0, intro), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.vigo_logo),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(12.dp))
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
                        modifier = Modifier.staggeredEnter(1, intro).fillMaxWidth().clip(RoundedCornerShape(50)).clickable { onOpenLibrary(true) },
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
                    SectionHeader(stringResource(R.string.home_quick_actions), Modifier.staggeredEnter(2, intro)) {
                        TextButton(onClick = onOcrResults) { Text(stringResource(R.string.home_ocr_results)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    tools.chunked(4).forEachIndexed { r, row ->
                        // Các ô cùng hàng cao bằng nhau, cao theo nội dung (không cắt chữ khi phóng to cỡ chữ)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp).height(IntrinsicSize.Min)) {
                            row.forEachIndexed { c, t ->
                                ToolTile(
                                    tool = t,
                                    modifier = Modifier.weight(1f).staggeredEnter(3 + r * 4 + c, intro),
                                    onClick = { if (t.ready) t.action?.invoke() else comingSoon = t.title },
                                )
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    stringResource(R.string.home_recent),
                    modifier = Modifier.staggeredEnter(9, intro).padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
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
                itemsIndexed(list, key = { _, d -> d.id }) { i, doc ->
                    DocumentRow(
                        doc = doc,
                        onClick = { onOpenDocument(doc.id) },
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = if (reduced) null else tween(VigoMotion.MEDIUM),
                                placementSpec = if (reduced) null else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                                fadeOutSpec = if (reduced) null else tween(VigoMotion.SHORT),
                            )
                            .staggeredEnter(10 + i.coerceAtMost(6), intro)
                            .padding(horizontal = 12.dp, vertical = 3.dp),
                    )
                }
            }
        }
        AnimatedVisibility(importing, enter = fadeIn(), exit = fadeOut()) {
            ProcessingOverlay(stringResource(R.string.processing_title), stringResource(R.string.processing_body))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    comingSoon?.let { ComingSoonDialog(stringResource(it)) { comingSoon = null } }
}

@Composable
private fun ToolTile(tool: Tool, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 92.dp)
            .pressScale(interaction, 0.93f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 12.dp)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tool.tint.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(tool.icon, null, tint = tool.tint) }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(tool.title),
                    style = MaterialTheme.typography.labelMedium.copy(lineHeight = 15.sp),
                    textAlign = TextAlign.Center,
                    color = if (tool.ready) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!tool.ready) {
                    // nhãn "Sắp có" nằm dưới tên, không đè lên biểu tượng khi phóng to chữ
                    Text(
                        stringResource(R.string.badge_soon),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}
