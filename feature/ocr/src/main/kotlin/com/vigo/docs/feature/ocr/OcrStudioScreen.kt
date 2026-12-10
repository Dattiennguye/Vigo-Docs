package com.vigo.docs.feature.ocr

import androidx.compose.ui.unit.isSpecified
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontStyle
import com.vigo.docs.core.designsystem.composeFamily
import com.vigo.docs.core.designsystem.AlignChoice
import com.vigo.docs.core.designsystem.TextFormatBar
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.vigo.docs.domain.ocr.Retouch
import androidx.compose.ui.graphics.asImageBitmap
import com.vigo.docs.domain.ocr.Inpaint
import com.vigo.docs.domain.ocr.Box as OcrBox
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.core.designsystem.ScanningPaper
import com.vigo.docs.core.designsystem.VigoColors
import com.vigo.docs.core.designsystem.fadeInOnce
import com.vigo.docs.domain.ocr.Align
import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.OcrBlock
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrPage
import com.vigo.docs.domain.ocr.plainText
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

private val Amber = Color(0xFFF5A524)

internal fun BlockType.label() = when (this) {
    BlockType.PARAGRAPH -> R.string.block_paragraph
    BlockType.HEADING -> R.string.block_heading
    BlockType.LIST_ITEM -> R.string.block_list
    BlockType.TABLE -> R.string.block_table
    BlockType.HEADER -> R.string.block_header
    BlockType.FOOTER -> R.string.block_footer
    BlockType.PAGE_NUMBER -> R.string.block_page_number
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrStudioScreen(
    onBack: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onTranslate: (Long) -> Unit = {},
    viewModel: OcrStudioViewModel = hiltViewModel(),
) {
    val translateScope = androidx.compose.runtime.rememberCoroutineScope()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val doc = ui.doc
    var menu by remember { mutableStateOf(false) }
    var showReplace by remember { mutableStateOf(false) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val addImages = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { viewModel.appendImages(it) }

    BackHandler(enabled = ui.multi.isNotEmpty() || ui.editing != null) {
        if (ui.editing != null) viewModel.endEdit() else viewModel.clearMulti()
    }

    if (ui.loading) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { ScanningPaper() }
        return
    }
    if (doc == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.error_not_found), textAlign = TextAlign.Center)
                TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
            }
        }
        return
    }
    val page = doc.pages.getOrNull(ui.page)

    Scaffold(
        topBar = {
            if (ui.multi.isNotEmpty()) {
                TopAppBar(
                    title = { Text(stringResource(R.string.selected_n, ui.multi.size)) },
                    navigationIcon = { IconButton(onClick = viewModel::clearMulti) { Icon(Icons.Outlined.Close, stringResource(R.string.action_close)) } },
                    actions = {
                        IconButton(onClick = { viewModel.merge(ui.multi) }) { Icon(Icons.Outlined.MergeType, stringResource(R.string.ocr_merge)) }
                        IconButton(onClick = { viewModel.setType(ui.multi, BlockType.HEADING) }) { Icon(Icons.Outlined.Title, stringResource(R.string.block_heading)) }
                        IconButton(onClick = { viewModel.setType(ui.multi, BlockType.PARAGRAPH) }) { Icon(Icons.Outlined.Notes, stringResource(R.string.block_paragraph)) }
                        IconButton(onClick = { viewModel.deleteBlocks(ui.multi) }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Column(Modifier.clickable { showRename = true }) {
                            Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(if (ui.saving) R.string.ocr_saving else R.string.ocr_saved),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) } },
                    actions = {
                        IconButton(onClick = viewModel::undo, enabled = ui.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.action_undo)) }
                        IconButton(onClick = viewModel::redo, enabled = ui.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.action_redo)) }
                        FilledTonalButton(onClick = { showExport = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                            Icon(Icons.Outlined.IosShare, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.ocr_export))
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more)) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                MenuItem(Icons.Outlined.FindReplace, R.string.ocr_find_replace) { menu = false; showReplace = true }
                                MenuItem(Icons.Outlined.ContentCopy, R.string.ocr_copy_all) { menu = false; copy(context, doc.plainText()) }
                                MenuItem(Icons.Outlined.Translate, R.string.tr_translate_result) { menu = false; translateScope.launch { viewModel.flushSave(); onTranslate(viewModel.documentId) } }
                                MenuItem(Icons.Outlined.Spellcheck, if (ui.showLowConfidence) R.string.ocr_hide_low else R.string.ocr_show_low) { menu = false; viewModel.toggleLowConfidence() }
                                MenuItem(Icons.Outlined.Compare, if (ui.compare) R.string.ocr_compare_off else R.string.ocr_compare_on) { menu = false; viewModel.toggleCompare() }
                                HorizontalDivider()
                                MenuItem(Icons.Outlined.AddPhotoAlternate, R.string.ocr_add_pages) { menu = false; addImages.launch(arrayOf("image/*")) }
                                if (doc.pages.size > 1) {
                                    MenuItem(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, R.string.ocr_move_page_left) { menu = false; viewModel.movePage(-1) }
                                    MenuItem(Icons.AutoMirrored.Outlined.KeyboardArrowRight, R.string.ocr_move_page_right) { menu = false; viewModel.movePage(1) }
                                    MenuItem(Icons.Outlined.DeleteOutline, R.string.ocr_delete_page) { menu = false; confirmDeletePage = true }
                                }
                                HorizontalDivider()
                                MenuItem(Icons.Outlined.Delete, R.string.ocr_delete_result) { menu = false; confirmDeleteAll = true }
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (ui.appending) LinearProgressIndicator(Modifier.fillMaxWidth())
            StudioToolbar(doc, ui, onPage = viewModel::setPage, onLayout = viewModel::setLayout)
            if (page == null) return@Column
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            when (ui.layout) {
                StudioLayout.IMAGE -> ImagePane(page, ui, Modifier.fillMaxSize(), onTapBlock = viewModel::select)
                StudioLayout.TEXT -> TextPane(page, ui, viewModel, Modifier.fillMaxSize())
                StudioLayout.SPLIT -> SplitPane(landscape, { m -> ImagePane(page, ui, m, onTapBlock = viewModel::select) }, { m -> TextPane(page, ui, viewModel, m) })
            }
        }
    }

    if (showReplace) FindReplaceDialog(viewModel) { showReplace = false }
    if (showRename) RenameTitleDialog(doc.title, onDismiss = { showRename = false }) { viewModel.rename(it); showRename = false }
    if (showExport) ExportSheet(doc, viewModel, onDismiss = { showExport = false; viewModel.resetExport() }, onOpenDocument = onOpenDocument)
    if (confirmDeletePage) ConfirmDialog(R.string.ocr_delete_page, R.string.ocr_delete_page_body, { confirmDeletePage = false }) { viewModel.deletePage(); confirmDeletePage = false }
    if (confirmDeleteAll) ConfirmDialog(R.string.ocr_delete_result, R.string.ocr_delete_result_body, { confirmDeleteAll = false }) { confirmDeleteAll = false; viewModel.delete(onBack) }
}

@Composable
private fun MenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) =
    DropdownMenuItem(leadingIcon = { Icon(icon, null) }, text = { Text(stringResource(label)) }, onClick = onClick)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioToolbar(doc: OcrDocument, ui: StudioUi, onPage: (Int) -> Unit, onLayout: (StudioLayout) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        if (doc.pages.size > 1) {
            val listState = rememberLazyListState()
            LaunchedEffect(ui.page) { listState.animateScrollToItem(ui.page.coerceAtLeast(0)) }
            LazyRow(state = listState, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(doc.pages, key = { _, p -> p.id }) { i, p ->
                    val sel = i == ui.page
                    Box(
                        Modifier.size(width = 40.dp, height = 52.dp).clip(RoundedCornerShape(6.dp))
                            .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                            .clickable { onPage(i) },
                    ) {
                        AsyncImage(File(p.imagePath), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Text(
                            "${i + 1}", fontSize = 10.sp, color = Color.White,
                            modifier = Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(topStart = 4.dp)).padding(horizontal = 3.dp),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val low = doc.lowConfidenceWordCount()
            Text(
                stringResource(R.string.ocr_confidence, (doc.averageConfidence * 100).toInt()) +
                    if (low > 0) " · " + stringResource(R.string.ocr_low_words, low) else "",
                style = MaterialTheme.typography.labelMedium,
                color = if (low > 0) VigoColors.Warning else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SingleChoiceSegmentedButtonRow {
                val opts = listOf(StudioLayout.SPLIT to R.string.ocr_layout_split, StudioLayout.IMAGE to R.string.ocr_layout_image, StudioLayout.TEXT to R.string.ocr_layout_text)
                opts.forEachIndexed { i, (l, label) ->
                    SegmentedButton(
                        selected = ui.layout == l,
                        onClick = { onLayout(l) },
                        shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                        icon = {},
                        label = { Text(stringResource(label), fontSize = 12.sp) },
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Chia đôi có thanh kéo: dọc khi cầm đứng, ngang khi xoay ngang / máy tính bảng. */
@Composable
private fun SplitPane(landscape: Boolean, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    var ratio by rememberSaveable { mutableFloatStateOf(0.45f) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = with(density) { if (landscape) maxWidth.toPx() else maxHeight.toPx() }
        val handle = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(landscape) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val d = if (landscape) drag.x else drag.y
                    ratio = (ratio + d / total).coerceIn(0.15f, 0.85f)
                }
            }
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                first(Modifier.weight(ratio).fillMaxHeight())
                Box(handle.width(14.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(4.dp, 36.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outline))
                }
                second(Modifier.weight(1f - ratio).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                first(Modifier.weight(ratio).fillMaxWidth())
                Box(handle.height(14.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outline))
                }
                second(Modifier.weight(1f - ratio).fillMaxWidth())
            }
        }
    }
}

/**
 * Ảnh gốc + khung các vùng chữ. Chạm một vùng → chọn đoạn tương ứng bên văn bản.
 * Phóng to / kéo bằng hai ngón. Khung vẽ trong pha draw (không dựng lại giao diện).
 */
@Composable
private fun ImagePane(page: OcrPage, ui: StudioUi, modifier: Modifier, onTapBlock: (String?) -> Unit) {
    var scale by remember(page.id) { mutableFloatStateOf(1f) }
    var offset by remember(page.id) { mutableStateOf(Offset.Zero) }
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clip(RoundedCornerShape(0.dp))
            .pointerInput(page.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    offset = if (scale <= 1f) Offset.Zero else offset + pan
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
            },
        ) {
            val boxW = constraints.maxWidth.toFloat()
            val boxH = constraints.maxHeight.toFloat()
            val k = min(boxW / page.width, boxH / page.height)
            val dx = (boxW - page.width * k) / 2
            val dy = (boxH - page.height * k) / 2
            val selected = ui.selected
            val multi = ui.multi
            val preview = rememberRetouchPreview(page)
            AsyncImage(
                model = File(page.imagePath),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .fadeInOnce(page.id)
                    .drawWithContent {
                        drawContent()
                        preview?.let { drawRetouch(it, page, k, dx, dy) }
                        for (b in page.blocks) {
                            val isSel = b.id == selected || b.id in multi
                            val tl = Offset(dx + b.box.left * k, dy + b.box.top * k)
                            val sz = Size(b.box.width * k, b.box.height * k)
                            if (isSel) drawRect(primary.copy(alpha = 0.18f), tl, sz)
                            drawRect(
                                color = if (isSel) primary else if (b.edited) VigoColors.Sheet.copy(alpha = 0.7f) else primary.copy(alpha = 0.35f),
                                topLeft = tl, size = sz,
                                style = Stroke(width = if (isSel) 2.5.dp.toPx() else 1.dp.toPx()),
                            )
                        }
                    }
                    .pointerInput(page.id) {
                        detectTapGestures { pos ->
                            val x = (pos.x - dx) / k
                            val y = (pos.y - dy) / k
                            val hit = page.blocks.filter { it.box.contains(x, y) }.minByOrNull { it.box.width.toLong() * it.box.height }
                            onTapBlock(hit?.id)
                        }
                    },
            )
        }
        if (page.blocks.isEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
                Text(stringResource(R.string.ocr_no_text), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }
    }
}

/** Bản xem trước: các mảnh ảnh đã xoá chữ (tái tạo nền) + màu mực cho chữ mới. */
private class RetouchPreview(
    val plan: Retouch.PagePlan,
    val patched: androidx.compose.ui.graphics.ImageBitmap?,
    val regions: List<OcrBox>,
    val scaleX: Float,
    val scaleY: Float,
    val ink: List<Int>,
)

private class PatchResult(val key: Any, val image: androidx.compose.ui.graphics.ImageBitmap, val regions: List<OcrBox>, val ink: Map<OcrBox, Int>)

@Composable
private fun rememberRetouchPreview(page: OcrPage): RetouchPreview? {
    val bmp by produceState<android.graphics.Bitmap?>(null, page.imagePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(page.imagePath, o)
                var s = 1
                while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1100) s *= 2
                android.graphics.BitmapFactory.decodeFile(page.imagePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = s })
            }.getOrNull()
        }
    }
    val b = bmp ?: return null
    val plan = remember(page) { Retouch.plan(page) }
    if (plan.isEmpty) return null
    val sx = b.width.toFloat() / page.width.coerceAtLeast(1)
    val sy = b.height.toFloat() / page.height.coerceAtLeast(1)
    // Tái tạo nền chỉ khi vùng xoá thay đổi (không chạy lại mỗi lần gõ phím); giữ bản cũ trong lúc tính để không nháy.
    val key = Triple(b, plan.cover, plan.draws.map { it.sampleBox })
    var patch by remember(page.id) { mutableStateOf<PatchResult?>(null) }
    LaunchedEffect(key) {
        patch = withContext(Dispatchers.Default) {
            val px = { x: Int, y: Int -> b.getPixel((x * sx).toInt().coerceIn(0, b.width - 1), (y * sy).toInt().coerceIn(0, b.height - 1)) }
            val ink = (plan.draws.map { it.sampleBox }).distinct().associateWith { Retouch.sampleColors(page.width, page.height, it, px).ink }
            val colors = plan.cover.map { Retouch.sampleColors(page.width, page.height, it, px) }
            val work = b.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
            val regions = plan.cover.mapIndexed { k, box ->
                val c = Retouch.coverBox(box, page.width, page.height)
                val ib = OcrBox((c.left * sx).toInt(), (c.top * sy).toInt(), (c.right * sx).toInt().coerceAtMost(work.width), (c.bottom * sy).toInt().coerceAtMost(work.height))
                val r = Inpaint.region(ib, work.width, work.height)
                if (ib.width > 1 && ib.height > 1) {
                    val arr = IntArray(r.width * r.height)
                    work.getPixels(arr, 0, r.width, r.left, r.top, r.width, r.height)
                    Inpaint.eraseText(arr, r.width, r.height, OcrBox(ib.left - r.left, ib.top - r.top, ib.right - r.left, ib.bottom - r.top), colors[k].background, colors[k].ink)
                    work.setPixels(arr, 0, r.width, r.left, r.top, r.width, r.height)
                }
                r
            }
            PatchResult(key, work.asImageBitmap(), regions, ink)
        }
    }
    val p = patch
    return RetouchPreview(
        plan, p?.image, p?.regions.orEmpty(), sx, sy,
        plan.draws.map { d -> p?.ink?.get(d.sampleBox) ?: Retouch.BLACK },
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRetouch(p: RetouchPreview, page: OcrPage, k: Float, dx: Float, dy: Float) {
    val img = p.patched
    if (img != null) for (r in p.regions) {
        // vùng (toạ độ ảnh xem trước) → toạ độ màn hình
        drawImage(
            img,
            srcOffset = androidx.compose.ui.unit.IntOffset(r.left, r.top),
            srcSize = androidx.compose.ui.unit.IntSize(r.width, r.height),
            dstOffset = androidx.compose.ui.unit.IntOffset((dx + r.left / p.scaleX * k).toInt(), (dy + r.top / p.scaleY * k).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize((r.width / p.scaleX * k).toInt() + 1, (r.height / p.scaleY * k).toInt() + 1),
        )
    }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    drawIntoCanvas { canvas ->
        p.plan.draws.forEachIndexed { i, d ->
            if (d.text.isEmpty()) return@forEachIndexed
            paint.color = p.ink[i]
            paint.typeface = android.graphics.Typeface.create(d.font.androidFamily(), (if (d.bold) 1 else 0) or (if (d.italic) 2 else 0))
            val w = d.box.width * k
            val h = d.box.height * k
            val measure = { s: String, size: Float -> paint.textSize = size; paint.measureText(s) }
            val fit = Retouch.fit(d.text, w, if (d.grow) Float.MAX_VALUE else h, d.maxSize * k, measure = measure)
            paint.textSize = fit.size
            val lineH = fit.size * 1.15f
            var y = dy + d.box.top * k + ((h - fit.lines.size * lineH).coerceAtLeast(0f)) / 2 + fit.size
            for (line in fit.lines) {
                val lw = paint.measureText(line)
                val x = dx + d.box.left * k + when (d.align) { Align.CENTER -> (w - lw) / 2; Align.RIGHT -> w - lw; else -> 0f }.coerceAtLeast(0f)
                canvas.nativeCanvas.drawText(line, x, y, paint)
                y += lineH
            }
        }
    }
}

@Composable
private fun TextPane(page: OcrPage, ui: StudioUi, vm: OcrStudioViewModel, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(ui.selected, page.id) {
        val i = page.blocks.indexOfFirst { it.id == ui.selected }
        if (i >= 0) listState.animateScrollToItem(i)
    }
    LazyColumn(
        state = listState,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(page.blocks, key = { _, b -> b.id }) { i, b ->
            BlockCard(
                block = b,
                ui = ui,
                vm = vm,
                isFirst = i == 0,
                isLast = i == page.blocks.lastIndex,
                modifier = Modifier.animateItem(),
            )
        }
        item {
            TextButton(onClick = { vm.addBlockAfter(page.blocks.lastOrNull()?.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.ocr_add_paragraph))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlockCard(block: OcrBlock, ui: StudioUi, vm: OcrStudioViewModel, isFirst: Boolean, isLast: Boolean, modifier: Modifier) {
    val selected = block.id == ui.selected || block.id in ui.multi
    val editing = ui.editing == block.id
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = { if (ui.multi.isNotEmpty()) vm.toggleMulti(block.id) else if (selected && block.type != BlockType.TABLE) vm.beginEdit(block.id) else vm.select(block.id) },
                onLongClick = { vm.toggleMulti(block.id) },
            )
            .animateContentSize(),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ui.multi.isNotEmpty()) Checkbox(checked = block.id in ui.multi, onCheckedChange = { vm.toggleMulti(block.id) }, modifier = Modifier.size(32.dp))
                Text(
                    stringResource(block.type.label()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                if (block.edited) {
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ocr_edited), style = MaterialTheme.typography.labelSmall, color = VigoColors.Sheet)
                }
                Spacer(Modifier.weight(1f))
                if (block.type != BlockType.TABLE && ui.multi.isEmpty()) {
                    IconButton(onClick = { if (editing) vm.endEdit() else vm.beginEdit(block.id) }, modifier = Modifier.size(36.dp)) {
                        Icon(if (editing) Icons.Outlined.Close else Icons.Outlined.Edit, stringResource(R.string.action_edit), Modifier.size(18.dp))
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more), Modifier.size(18.dp)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (block.type != BlockType.TABLE) {
                            MenuItem(Icons.Outlined.Title, R.string.block_heading) { menu = false; vm.setType(setOf(block.id), BlockType.HEADING) }
                            MenuItem(Icons.Outlined.Notes, R.string.block_paragraph) { menu = false; vm.setType(setOf(block.id), BlockType.PARAGRAPH) }
                        }
                        if (!isFirst) MenuItem(Icons.Outlined.KeyboardArrowUp, R.string.ocr_move_up) { menu = false; vm.moveBlock(block.id, -1) }
                        if (!isLast) MenuItem(Icons.Outlined.KeyboardArrowDown, R.string.ocr_move_down) { menu = false; vm.moveBlock(block.id, 1) }
                        MenuItem(Icons.Outlined.Add, R.string.ocr_add_paragraph_below) { menu = false; vm.addBlockAfter(block.id) }
                        MenuItem(Icons.Outlined.ContentCopy, R.string.action_copy) { menu = false; copy(context, block.plainText()) }
                        MenuItem(Icons.Outlined.DeleteOutline, R.string.action_delete) { menu = false; vm.deleteBlocks(setOf(block.id)) }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            val textStyle = when (block.type) {
                BlockType.HEADING -> MaterialTheme.typography.titleMedium
                BlockType.HEADER, BlockType.FOOTER, BlockType.PAGE_NUMBER -> MaterialTheme.typography.bodySmall
                else -> MaterialTheme.typography.bodyMedium
            }
            val align = when (block.style.align) { Align.CENTER -> TextAlign.Center; Align.RIGHT -> TextAlign.End; Align.JUSTIFY -> TextAlign.Justify; Align.LEFT -> TextAlign.Start }
            // Áp định dạng người dùng chọn vào chữ hiển thị trên thẻ
            val st = block.style
            val styled = textStyle.copy(
                fontFamily = st.font.composeFamily(),
                fontSize = if (textStyle.fontSize.isSpecified) textStyle.fontSize * st.sizeScale else textStyle.fontSize,
                lineHeight = if (textStyle.lineHeight.isSpecified) textStyle.lineHeight * st.sizeScale else textStyle.lineHeight,
                fontWeight = if (st.bold || block.type == BlockType.HEADING) FontWeight.Bold else textStyle.fontWeight,
                fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal,
                textAlign = align,
            )
            when {
                block.type == BlockType.TABLE && block.table != null -> TableEditor(block, vm)
                editing -> {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                    // Giữ trạng thái gõ (vùng đang soạn của bàn phím tiếng Việt, vị trí con trỏ) ngay tại đây;
                    // chỉ đẩy nội dung lên ViewModel. Nếu đọc ngược giá trị từ ViewModel, bàn phím Telex/VNI
                    // bị mất dấu và chữ gõ vào "không ăn".
                    var field by remember(block.id) { mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length))) }
                    val sent = remember(block.id) { ArrayDeque<String>() }
                    LaunchedEffect(block.text) {
                        // chỉ nhận thay đổi từ bên ngoài (hoàn tác, thay thế tất cả…), bỏ qua giá trị do chính ô này gửi
                        if (block.text != field.text && block.text !in sent) field = TextFieldValue(block.text, TextRange(block.text.length))
                    }
                    // Thanh định dạng: kiểu chữ, cỡ chữ, căn lề, đậm, nghiêng
                    val ids = setOf(block.id)
                    TextFormatBar(
                        font = st.font, onFont = { f -> vm.setStyle(ids) { it.copy(font = f) } },
                        sizeLabel = "${st.effectiveSizePt.roundToInt()} pt",
                        onSmaller = { vm.setStyle(ids) { it.copy(sizeScale = (it.sizeScale / 1.12f).coerceAtLeast(0.4f)) } },
                        onLarger = { vm.setStyle(ids) { it.copy(sizeScale = (it.sizeScale * 1.12f).coerceAtMost(4f)) } },
                        align = when (st.align) { Align.LEFT -> AlignChoice.LEFT; Align.CENTER -> AlignChoice.CENTER; Align.RIGHT -> AlignChoice.RIGHT; Align.JUSTIFY -> AlignChoice.JUSTIFY },
                        onAlign = { a -> vm.setStyle(ids) { it.copy(align = when (a) { AlignChoice.LEFT -> Align.LEFT; AlignChoice.CENTER -> Align.CENTER; AlignChoice.RIGHT -> Align.RIGHT; AlignChoice.JUSTIFY -> Align.JUSTIFY }) } },
                        bold = st.bold || block.type == BlockType.HEADING, onBold = { vm.setStyle(ids) { it.copy(bold = !it.bold) } },
                        italic = st.italic, onItalic = { vm.setStyle(ids) { it.copy(italic = !it.italic) } },
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 6.dp),
                    )
                    BasicTextField(
                        value = field,
                        onValueChange = { v ->
                            field = v
                            if (v.text != block.text) {
                                sent.addLast(v.text); while (sent.size > 30) sent.removeFirst()
                                vm.editText(block.id, v.text)
                            }
                        },
                        textStyle = styled.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp).focusRequester(focus)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp),
                    )
                }
                else -> {
                    val low = ui.showLowConfidence && !block.edited
                    val amber = Amber.copy(alpha = 0.35f)
                    val annotated = remember(block.text, low) {
                        if (!low) buildAnnotatedString { append(block.text) } else buildAnnotatedString {
                            // tô nền các từ có độ tin cậy thấp để người dùng kiểm tra
                            val lowWords = block.lines.flatMap { it.words }.filter { it.confidence < OcrDocument.LOW_CONFIDENCE }.map { it.text }.toMutableList()
                            val tokens = Regex("""\S+|\s+""").findAll(block.text).map { it.value }
                            for (t in tokens) {
                                if (t.isNotBlank() && lowWords.remove(t)) withStyle(SpanStyle(background = amber, textDecoration = TextDecoration.Underline)) { append(t) }
                                else append(t)
                            }
                        }
                    }
                    Text(
                        if (block.text.isEmpty()) buildAnnotatedString { append(stringResource(R.string.ocr_empty_block)) } else annotated,
                        style = styled,
                        color = if (block.text.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                    )
                }
            }
            AnimatedVisibility(ui.compare && block.edited && block.type != BlockType.TABLE, enter = fadeIn(), exit = fadeOut()) {
                Column(Modifier.padding(top = 8.dp, end = 8.dp)) {
                    Text(stringResource(R.string.ocr_original), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        block.originalText, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough,
                    )
                }
            }
        }
    }
}

@Composable
private fun TableEditor(block: OcrBlock, vm: OcrStudioViewModel) {
    val t = block.table ?: return
    var editCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    Box(Modifier.fillMaxWidth().padding(end = 8.dp).horizontalScroll(rememberScrollState())) {
        Column(Modifier.border(1.dp, MaterialTheme.colorScheme.outline)) {
            for (r in 0 until t.rows) {
                Row {
                    var c = 0
                    while (c < t.cols) {
                        val cell = t.cell(r, c)
                        val span = (cell?.colSpan ?: 1).coerceIn(1, t.cols - c)
                        val rr = r
                        val cc = c
                        Text(
                            cell?.text.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .width(110.dp * span)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .background(if (r == 0) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                                .clickable { editCell = rr to cc }
                                .padding(6.dp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        c += span
                    }
                }
            }
        }
    }
    editCell?.let { (r, c) ->
        CellDialog(
            initial = t.text(r, c),
            canSplit = (t.cell(r, c)?.colSpan ?: 1) > 1,
            onDismiss = { editCell = null },
            onSave = { vm.editCell(block.id, r, c, it); editCell = null },
            onAction = { a ->
                when (a) {
                    CellAction.ROW_BELOW -> vm.addRow(block.id, r)
                    CellAction.DELETE_ROW -> vm.deleteRow(block.id, r)
                    CellAction.COL_RIGHT -> vm.addColumn(block.id, c)
                    CellAction.DELETE_COL -> vm.deleteColumn(block.id, c)
                    CellAction.MERGE_RIGHT -> vm.mergeCellRight(block.id, r, c)
                    CellAction.SPLIT -> vm.splitCell(block.id, r, c)
                }
                editCell = null
            },
        )
    }
}

private enum class CellAction(val label: Int) {
    ROW_BELOW(R.string.table_row_below), DELETE_ROW(R.string.table_delete_row),
    COL_RIGHT(R.string.table_col_right), DELETE_COL(R.string.table_delete_col),
    MERGE_RIGHT(R.string.table_merge_right), SPLIT(R.string.table_split),
}

@Composable
private fun CellDialog(initial: String, canSplit: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit, onAction: (CellAction) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.table_edit_cell)) },
        text = {
            Column {
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                CellAction.entries.filter { it != CellAction.SPLIT || canSplit }.chunked(2).forEach { row ->
                    Row {
                        row.forEach { a -> TextButton(onClick = { onAction(a) }, modifier = Modifier.weight(1f)) { Text(stringResource(a.label), fontSize = 12.sp, maxLines = 1) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun FindReplaceDialog(vm: OcrStudioViewModel, onDismiss: () -> Unit) {
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val count = remember(find, ignoreCase) { vm.countMatches(find, ignoreCase) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ocr_find_replace)) },
        text = {
            Column {
                OutlinedTextField(find, { find = it }, label = { Text(stringResource(R.string.find_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(replace, { replace = it }, label = { Text(stringResource(R.string.replace_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ignoreCase, { ignoreCase = it })
                    Text(stringResource(R.string.ignore_case), style = MaterialTheme.typography.bodySmall)
                }
                if (find.isNotEmpty()) Text(stringResource(R.string.matches_n, count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = {
            TextButton(enabled = count > 0, onClick = {
                val n = vm.replaceAll(find, replace, ignoreCase)
                Toast.makeText(context, context.getString(R.string.replaced_n, n), Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text(stringResource(R.string.replace_all)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RenameTitleDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var v by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = { OutlinedTextField(v, { v = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = v.isNotBlank(), onClick = { onSave(v) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun ConfirmDialog(title: Int, body: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

internal fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("VIGO Docs", text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

internal fun com.vigo.docs.domain.model.TextFont.androidFamily(): android.graphics.Typeface = when (this) {
    com.vigo.docs.domain.model.TextFont.SANS -> android.graphics.Typeface.SANS_SERIF
    com.vigo.docs.domain.model.TextFont.SERIF -> android.graphics.Typeface.SERIF
    com.vigo.docs.domain.model.TextFont.MONO -> android.graphics.Typeface.MONOSPACE
}
