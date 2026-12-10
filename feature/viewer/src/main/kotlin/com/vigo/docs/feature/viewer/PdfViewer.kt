package com.vigo.docs.feature.viewer

import com.vigo.docs.core.designsystem.ToolChip
import com.vigo.docs.core.designsystem.ToolStrip
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.common.ExternalActions
import com.vigo.docs.core.designsystem.DocumentInfoDialog
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.fadeInOnce
import com.vigo.docs.core.designsystem.scanEffect
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.PdfKind
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val InvertMatrix = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PdfViewer(
    state: ViewerState.Pdf,
    doc: Document,
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onOcr: (Long) -> Unit,
    extraTools: @Composable (Document) -> Unit,
) {
    val session = state.session
    val sizes = session.pageSizes
    val night by viewModel.nightMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = doc.lastPage.coerceIn(0, (sizes.size - 1).coerceAtLeast(0)))

    var barsVisible by rememberSaveable { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showGoTo by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var bannerDismissed by rememberSaveable { mutableStateOf(false) }

    val currentPage by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.firstOrNull { it.offset <= viewportCenter && it.offset + it.size >= viewportCenter }?.index
                ?: listState.firstVisibleItemIndex
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { currentPage }.distinctUntilChanged().collect { viewModel.onPageChanged(it) }
    }

    val bg = if (night) Color(0xFF111318) else MaterialTheme.colorScheme.surfaceContainerHighest

    Box(Modifier.fillMaxSize().background(bg)) {
        ZoomablePages(
            sizes = sizes.map { it.aspect },
            listState = listState,
            night = night,
            viewModel = viewModel,
            onTap = { barsVisible = !barsVisible },
        )

        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Column {
                TopAppBar(
                    title = { Text(doc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                    actions = {
                        if (state.kind != PdfKind.SCANNED) {
                            IconButton(onClick = { showSearch = true }) { Icon(Icons.Outlined.Search, stringResource(R.string.action_search)) }
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more)) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.DocumentScanner, null) },
                                    text = { Text(stringResource(R.string.action_ocr)) },
                                    onClick = { menu = false; onOcr(doc.id) },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Pages, null) },
                                    text = { Text(stringResource(R.string.action_go_to_page)) },
                                    onClick = { menu = false; showGoTo = true },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.DarkMode, null) },
                                    text = { Text(stringResource(if (night) R.string.action_night_off else R.string.action_night_on)) },
                                    onClick = { menu = false; viewModel.toggleNightMode() },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                    text = { Text(stringResource(R.string.action_copy_page_text)) },
                                    onClick = {
                                        menu = false
                                        scope.launch { copyPageText(context, viewModel.pageText(currentPage)) }
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                    text = { Text(stringResource(R.string.action_share)) },
                                    onClick = { menu = false; ExternalActions.share(context, listOf(doc.uri to doc.mimeType)) },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.OpenInNew, null) },
                                    text = { Text(stringResource(R.string.action_open_with)) },
                                    onClick = {
                                        menu = false
                                        if (!ExternalActions.openWith(context, doc.uri, doc.mimeType)) {
                                            Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                    text = { Text(stringResource(R.string.action_info)) },
                                    onClick = { menu = false; showInfo = true },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)),
                )
                if (!bannerDismissed && (state.kind == PdfKind.SCANNED || state.kind == PdfKind.MIXED)) {
                    ScanBanner(scanned = state.kind == PdfKind.SCANNED, onOcr = { onOcr(doc.id) }) { bannerDismissed = true }
                }
            }
        }

        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f), modifier = Modifier.fillMaxWidth()) {
              Column(Modifier.navigationBarsPadding()) {
                // Công cụ có nhãn rõ ràng thay cho hàng biểu tượng chật trên thanh tiêu đề
                ToolStrip(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    ToolChip(Icons.Outlined.DocumentScanner, stringResource(R.string.action_ocr), { onOcr(doc.id) })
                    extraTools(doc)
                    ToolChip(Icons.Outlined.Share, stringResource(R.string.action_share), { ExternalActions.share(context, listOf(doc.uri to doc.mimeType)) })
                }
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${currentPage + 1} / ${sizes.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showGoTo = true }.padding(8.dp),
                    )
                    if (sizes.size > 1) {
                        var dragValue by remember { mutableFloatStateOf(-1f) }
                        Slider(
                            value = if (dragValue >= 0) dragValue else currentPage.toFloat(),
                            onValueChange = { dragValue = it },
                            onValueChangeFinished = {
                                val target = dragValue.roundToInt()
                                dragValue = -1f
                                scope.launch { listState.scrollToItem(target) }
                            },
                            valueRange = 0f..(sizes.size - 1).toFloat(),
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    }
                }
              }
            }
        }
    }

    if (showSearch) {
        SearchSheet(viewModel = viewModel, onDismiss = { showSearch = false }) { page ->
            showSearch = false
            scope.launch { listState.scrollToItem(page) }
        }
    }
    if (showGoTo) {
        GoToPageDialog(pageCount = sizes.size, onDismiss = { showGoTo = false }) { page ->
            showGoTo = false
            scope.launch { listState.scrollToItem(page) }
        }
    }
    if (showInfo) DocumentInfoDialog(doc) { showInfo = false }
}

/**
 * Danh sách trang cuộn dọc, phóng to bằng hai ngón (1×–5×) hoặc chạm đúp.
 * Phóng to thay đổi bố cục thật (không chỉ kéo giãn ảnh), rồi render lại trang ở độ phân giải mới.
 */
@Composable
private fun ZoomablePages(
    sizes: List<Float>,
    listState: LazyListState,
    night: Boolean,
    viewModel: ViewerViewModel,
    onTap: () -> Unit,
) {
    var scale by rememberSaveable { mutableFloatStateOf(1f) }
    var renderScale by rememberSaveable { mutableFloatStateOf(1f) }
    val hScroll = rememberScrollState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportPx = constraints.maxWidth
        val contentWidthDp = with(density) { (viewportPx * scale).toDp() }
        val pagePx = ((viewportPx * renderScale) - with(density) { 24.dp.toPx() }).toInt().coerceAtLeast(100)

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var zoomed = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                val z = event.calculateZoom()
                                if (z != 1f) {
                                    scale = (scale * z).coerceIn(1f, 5f)
                                    zoomed = true
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (zoomed) renderScale = scale
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = {
                            scale = if (scale > 1.2f) 1f else 2.5f
                            renderScale = scale
                        },
                    )
                }
                .horizontalScroll(hScroll, enabled = scale > 1.01f),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.width(contentWidthDp).fillMaxHeight(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 108.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(sizes) { index, aspect ->
                    PdfPage(index = index, aspect = aspect, widthPx = pagePx, night = night, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun PdfPage(index: Int, aspect: Float, widthPx: Int, night: Boolean, viewModel: ViewerViewModel) {
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(viewModel.cachedPage(index)) }
    LaunchedEffect(index, widthPx) {
        viewModel.renderPage(index, widthPx)?.let { bitmap = it }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f / aspect.coerceIn(0.1f, 10f))
            .shadow(2.dp, RoundedCornerShape(2.dp))
            .background(if (night) Color.Black else Color.White),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            // Lần đầu hiện trang: mờ dần vào; các lần render nét hơn sau đó thay ngay, không nháy.
            val firstShown = remember(index) { b }
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = if (night) ColorFilter.colorMatrix(InvertMatrix) else null,
                modifier = Modifier.fillMaxSize().fadeInOnce(firstShown.generationId to index),
            )
        } else {
            Box(Modifier.fillMaxSize().scanEffect(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)))
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun ScanBanner(scanned: Boolean, onOcr: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DocumentScanner, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(if (scanned) R.string.banner_scanned else R.string.banner_mixed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOcr) { Text(stringResource(R.string.action_ocr_short)) }
            IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, stringResource(R.string.action_close)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchSheet(viewModel: ViewerViewModel, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hits by viewModel.searchHits.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(350)
        viewModel.search(query)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(460.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.pdf_search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            Spacer(Modifier.height(8.dp))
            if (query.isNotBlank() && !searching && hits.isEmpty()) {
                Text(stringResource(R.string.pdf_search_none), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            } else if (hits.isNotEmpty()) {
                Text(
                    stringResource(R.string.pdf_search_count, hits.sumOf { it.count }, hits.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            LazyColumn {
                items(hits) { hit ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(hit.pageIndex) }.padding(10.dp),
                    ) {
                        Text(stringResource(R.string.pdf_search_page, hit.pageIndex + 1, hit.count), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(hit.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoToPageDialog(pageCount: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var value by remember { mutableStateOf("") }
    val page = value.toIntOrNull()
    val valid = page != null && page in 1..pageCount
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_go_to_page)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.filter(Char::isDigit).take(6) },
                label = { Text(stringResource(R.string.go_to_page_range, pageCount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = value.isNotEmpty() && !valid,
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onGo(page!! - 1) }) { Text(stringResource(R.string.action_go)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun copyPageText(context: Context, text: String) {
    if (text.isBlank()) {
        Toast.makeText(context, R.string.page_no_text, Toast.LENGTH_LONG).show()
        return
    }
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("VIGO Docs", text.trim()))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}
