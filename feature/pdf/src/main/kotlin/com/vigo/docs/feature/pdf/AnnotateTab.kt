package com.vigo.docs.feature.pdf

import com.vigo.docs.core.designsystem.toTextAlign
import com.vigo.docs.core.designsystem.composeFamily
import com.vigo.docs.core.designsystem.AlignChoice
import com.vigo.docs.core.designsystem.TextFormatBar
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.domain.pdf.MarkKind
import com.vigo.docs.domain.pdf.NPoint
import com.vigo.docs.domain.pdf.NRect
import com.vigo.docs.domain.pdf.Stamp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private enum class Tool(val icon: ImageVector, val label: Int) {
    PEN(Icons.Outlined.Draw, R.string.ann_pen),
    HIGHLIGHT(Icons.Outlined.BorderColor, R.string.ann_highlight),
    UNDERLINE(Icons.Outlined.FormatUnderlined, R.string.ann_underline),
    STRIKE(Icons.Outlined.FormatStrikethrough, R.string.ann_strike),
    TEXT(Icons.Outlined.TextFields, R.string.ann_text),
    NOTE(Icons.Outlined.StickyNote2, R.string.ann_note),
    IMAGE(Icons.Outlined.Image, R.string.ann_image),
    SIGN(Icons.Outlined.Gesture, R.string.ann_sign),
    SELECT(Icons.Outlined.OpenWith, R.string.ann_select),
}

private val palette = listOf(0xFFE5484D.toInt(), 0xFFF5D90A.toInt(), 0xFF3346D3.toInt(), 0xFF1F9D55.toInt(), 0xFF151821.toInt())

private fun NRect.norm() = NRect(min(left, right), min(top, bottom), max(left, right), max(top, bottom))
private fun NRect.contains(p: NPoint) = p.x in left..right && p.y in top..bottom
private fun NRect.offset(dx: Float, dy: Float) = NRect(left + dx, top + dy, right + dx, bottom + dy)
private fun NRect.scale(k: Float): NRect {
    val cx = (left + right) / 2; val cy = (top + bottom) / 2
    val hw = (right - left) / 2 * k; val hh = (bottom - top) / 2 * k
    return NRect(cx - hw, cy - hh, cx + hw, cy + hh)
}

private fun Stamp.rect(): NRect? = when (this) {
    is Stamp.Mark -> rect
    is Stamp.TextBox -> rect
    is Stamp.Picture -> rect
    is Stamp.Ink -> null
}

private fun Stamp.withRect(r: NRect): Stamp = when (this) {
    is Stamp.Mark -> copy(rect = r)
    is Stamp.TextBox -> copy(rect = r)
    is Stamp.Picture -> copy(rect = r)
    is Stamp.Ink -> this
}

@Composable
internal fun AnnotateTab(ui: PdfStudioUi, vm: PdfStudioViewModel) {
    val w = ui.work ?: return
    val page = ui.annotatePage
    var tool by remember { mutableStateOf(Tool.PEN) }
    var color by remember { mutableStateOf(palette[0]) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var textAt by remember { mutableStateOf<NPoint?>(null) }
    var showSign by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            if (bmp != null) {
                val scaled = if (max(bmp.width, bmp.height) > 1600) {
                    val k = 1600f / max(bmp.width, bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
                } else bmp
                vm.placePicture(vm.savePicture(scaled), page, scaled.height.toFloat() / scaled.width)
                tool = Tool.SELECT; selected = ui.pending.size
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tool.entries.forEach { t ->
                FilterChip(
                    selected = tool == t,
                    onClick = {
                        tool = t
                        selected = null
                        if (t == Tool.IMAGE) pickImage.launch("image/*")
                        if (t == Tool.SIGN) showSign = true
                    },
                    leadingIcon = { Icon(t.icon, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(t.label), fontSize = 12.sp) },
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            palette.forEach { c ->
                Box(
                    Modifier.padding(end = 8.dp).size(26.dp).clip(CircleShape).background(Color(c))
                        .border(if (c == color) 3.dp else 1.dp, if (c == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { color = c },
                )
            }
            Spacer(Modifier.weight(1f))
            val sel = selected
            if (sel != null && sel in ui.pending.indices) {
                IconButton(onClick = { ui.pending[sel].rect()?.let { vm.replaceStamp(sel, ui.pending[sel].withRect(it.scale(0.85f))) } }) { Icon(Icons.Outlined.Remove, null) }
                IconButton(onClick = { ui.pending[sel].rect()?.let { vm.replaceStamp(sel, ui.pending[sel].withRect(it.scale(1.15f))) } }) { Icon(Icons.Outlined.Add, null) }
                IconButton(onClick = { vm.removeStamp(sel); selected = null }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
            } else {
                IconButton(onClick = vm::undoStamp, enabled = ui.pending.isNotEmpty()) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.action_undo)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.setAnnotatePage(page - 1); selected = null }, enabled = page > 0) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null) }
            Text(stringResource(R.string.ocr_progress, page + 1, w.pageCount), style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { vm.setAnnotatePage(page + 1); selected = null }, enabled = page < w.pageCount - 1) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) }
            Spacer(Modifier.weight(1f))
            Button(onClick = { vm.applyStamps(); selected = null }, enabled = ui.pending.isNotEmpty() && !ui.busy, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text(stringResource(R.string.ann_apply, ui.pending.size))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest).verticalScroll(rememberScrollState(), enabled = tool == Tool.SELECT && selected == null).padding(12.dp)) {
            val aspect = ui.pageSizes.getOrNull(page)?.aspect ?: 1.414f
            AnnotCanvas(
                vm = vm, ui = ui, page = page, aspect = aspect, tool = tool, color = color,
                selected = selected, onSelect = { selected = it }, onTextAt = { textAt = it },
            )
        }
    }

    textAt?.let { at ->
        TextStampDialog(note = tool == Tool.NOTE, onDismiss = { textAt = null }) { text, fmt ->
            val size = fmt.size
            val ps = ui.pageSizes.getOrNull(page)
            val pageH = (ps?.heightPt ?: 842).toFloat()
            val lines = text.lines().size.coerceAtLeast(1) + text.length / 40
            val h = (lines * size * 1.3f + 10f) / pageH
            vm.addStamp(Stamp.TextBox(page, NRect(at.x, at.y, (at.x + 0.45f).coerceAtMost(0.98f), (at.y + h).coerceAtMost(0.99f)), text, size, if (tool == Tool.NOTE) 0xFF151821.toInt() else color, note = tool == Tool.NOTE,
                font = fmt.font, bold = fmt.bold, italic = fmt.italic,
                align = when (fmt.align) { AlignChoice.CENTER -> com.vigo.docs.domain.ocr.Align.CENTER; AlignChoice.RIGHT -> com.vigo.docs.domain.ocr.Align.RIGHT; else -> com.vigo.docs.domain.ocr.Align.LEFT }))
            textAt = null
        }
    }
    if (showSign) {
        SignatureDialog(onDismiss = { showSign = false; tool = Tool.SELECT }) { bmp ->
            vm.placePicture(vm.savePicture(bmp), page, bmp.height.toFloat() / bmp.width)
            showSign = false; tool = Tool.SELECT; selected = ui.pending.size
        }
    }
}

@Composable
private fun AnnotCanvas(
    vm: PdfStudioViewModel, ui: PdfStudioUi, page: Int, aspect: Float, tool: Tool, color: Int,
    selected: Int?, onSelect: (Int?) -> Unit, onTextAt: (NPoint) -> Unit,
) {
    val w = ui.work ?: return
    var bmp by remember(page, w.version) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, w.version) { bmp = vm.thumbnail(page, 1400) }
    val current = remember { mutableStateListOf<NPoint>() }
    var dragRect by remember { mutableStateOf<NRect?>(null) }
    val images = remember { HashMap<String, ImageBitmap>() }
    val measurer = rememberTextMeasurer()
    val pending = ui.pending
    val latestPending by androidx.compose.runtime.rememberUpdatedState(pending)
    val latestSelected by androidx.compose.runtime.rememberUpdatedState(selected)

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f / aspect).shadow(3.dp).background(Color.White)) {
            bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(tool, page) {
                        fun n(o: Offset) = NPoint((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
                        when (tool) {
                            Tool.PEN -> detectDragGestures(
                                onDragStart = { current.clear(); current.add(n(it)) },
                                onDrag = { c, _ -> c.consume(); current.add(n(c.position)) },
                                onDragEnd = {
                                    if (current.isNotEmpty()) vm.addStamp(Stamp.Ink(page, listOf(current.toList()), color, 2.5f))
                                    current.clear()
                                },
                            )
                            Tool.HIGHLIGHT, Tool.UNDERLINE, Tool.STRIKE -> {
                                var start = NPoint(0f, 0f)
                                detectDragGestures(
                                    onDragStart = { start = n(it); dragRect = NRect(start.x, start.y, start.x, start.y) },
                                    onDrag = { c, _ -> c.consume(); val p = n(c.position); dragRect = NRect(start.x, start.y, p.x, p.y) },
                                    onDragEnd = {
                                        val r = dragRect?.norm()
                                        if (r != null && (r.right - r.left) > 0.01f) {
                                            val kind = when (tool) { Tool.HIGHLIGHT -> MarkKind.HIGHLIGHT; Tool.UNDERLINE -> MarkKind.UNDERLINE; else -> MarkKind.STRIKE }
                                            val fixed = if (r.bottom - r.top < 0.012f) NRect(r.left, r.top - 0.008f, r.right, r.bottom + 0.008f) else r
                                            vm.addStamp(Stamp.Mark(page, fixed, kind, if (kind == MarkKind.HIGHLIGHT && color == palette[0]) palette[1] else color))
                                        }
                                        dragRect = null
                                    },
                                )
                            }
                            Tool.TEXT, Tool.NOTE -> detectTapGestures { onTextAt(n(it)) }
                            Tool.SELECT, Tool.IMAGE, Tool.SIGN -> {
                                detectTapGestures { o ->
                                    val p = n(o)
                                    val hit = latestPending.indices.reversed().firstOrNull { i -> latestPending[i].page == page && latestPending[i].rect()?.contains(p) == true }
                                    onSelect(hit)
                                }
                            }
                        }
                    }
                    .pointerInput(tool, page, "move") {
                        if (tool == Tool.SELECT || tool == Tool.IMAGE || tool == Tool.SIGN) {
                            detectDragGestures { c, d ->
                                val i = latestSelected ?: return@detectDragGestures
                                val s = latestPending.getOrNull(i) ?: return@detectDragGestures
                                val r = s.rect() ?: return@detectDragGestures
                                c.consume()
                                vm.replaceStamp(i, s.withRect(r.offset(d.x / size.width, d.y / size.height)))
                            }
                        }
                    },
            ) {
                val W = size.width
                val H = size.height
                pending.forEachIndexed { i, s ->
                    if (s.page != page) return@forEachIndexed
                    when (s) {
                        is Stamp.Ink -> s.strokes.forEach { st ->
                            val path = Path()
                            st.forEachIndexed { j, p -> if (j == 0) path.moveTo(p.x * W, p.y * H) else path.lineTo(p.x * W, p.y * H) }
                            drawPath(path, Color(s.argb), style = Stroke(width = s.widthPt / 595f * W, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        is Stamp.Mark -> {
                            val r = s.rect
                            when (s.kind) {
                                MarkKind.HIGHLIGHT -> drawRect(Color(s.argb).copy(alpha = 0.35f), Offset(r.left * W, r.top * H), Size((r.right - r.left) * W, (r.bottom - r.top) * H))
                                MarkKind.UNDERLINE -> drawLine(Color(s.argb), Offset(r.left * W, r.bottom * H), Offset(r.right * W, r.bottom * H), 2.dp.toPx())
                                MarkKind.STRIKE -> drawLine(Color(s.argb), Offset(r.left * W, (r.top + r.bottom) / 2 * H), Offset(r.right * W, (r.top + r.bottom) / 2 * H), 2.dp.toPx())
                            }
                        }
                        is Stamp.TextBox -> {
                            val r = s.rect
                            if (s.note) drawRect(Color(0xFFFFF4B3), Offset(r.left * W, r.top * H), Size((r.right - r.left) * W, (r.bottom - r.top) * H))
                            val fontPx = s.sizePt / 595f * W
                            val layout = measurer.measure(
                                s.text,
                                TextStyle(
                                    color = Color(s.argb), fontSize = (fontPx / density).sp, fontFamily = s.font.composeFamily(),
                                    fontWeight = if (s.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
                                    fontStyle = if (s.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
                                    textAlign = when (s.align) { com.vigo.docs.domain.ocr.Align.CENTER -> androidx.compose.ui.text.style.TextAlign.Center; com.vigo.docs.domain.ocr.Align.RIGHT -> androidx.compose.ui.text.style.TextAlign.End; else -> androidx.compose.ui.text.style.TextAlign.Start },
                                ),
                                constraints = Constraints.fixedWidth(((r.right - r.left) * W - if (s.note) 8f else 0f).toInt().coerceAtLeast(1)),
                            )
                            drawText(layout, topLeft = Offset(r.left * W + if (s.note) 4f else 0f, r.top * H + if (s.note) 4f else 0f))
                        }
                        is Stamp.Picture -> {
                            val img = images.getOrPut(s.imagePath) { BitmapFactory.decodeFile(s.imagePath)?.asImageBitmap() ?: return@forEachIndexed }
                            val r = s.rect
                            drawImage(
                                img,
                                dstOffset = androidx.compose.ui.unit.IntOffset((r.left * W).toInt(), (r.top * H).toInt()),
                                dstSize = androidx.compose.ui.unit.IntSize(((r.right - r.left) * W).toInt().coerceAtLeast(1), ((r.bottom - r.top) * H).toInt().coerceAtLeast(1)),
                            )
                        }
                    }
                    if (i == selected) {
                        s.rect()?.let { r ->
                            drawRect(Color(0xFF3346D3), Offset(r.left * W, r.top * H), Size((r.right - r.left) * W, (r.bottom - r.top) * H), style = Stroke(2.dp.toPx()))
                        }
                    }
                }
                if (current.size > 1) {
                    val path = Path()
                    current.forEachIndexed { j, p -> if (j == 0) path.moveTo(p.x * W, p.y * H) else path.lineTo(p.x * W, p.y * H) }
                    drawPath(path, Color(color), style = Stroke(width = 2.5f / 595f * W, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                dragRect?.norm()?.let { r ->
                    drawRect(Color(color).copy(alpha = 0.3f), Offset(r.left * W, r.top * H), Size((r.right - r.left) * W, (r.bottom - r.top) * H))
                }
            }
        }
    }
}

/** Kiểu chữ người dùng chọn cho chữ/ghi chú trên PDF. */
internal data class TextFmt(
    val size: Float = 12f,
    val font: com.vigo.docs.domain.model.TextFont = com.vigo.docs.domain.model.TextFont.SANS,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: AlignChoice = AlignChoice.LEFT,
)

@Composable
private fun TextStampDialog(note: Boolean, onDismiss: () -> Unit, onOk: (String, TextFmt) -> Unit) {
    var text by remember { mutableStateOf("") }
    var fmt by remember { mutableStateOf(TextFmt()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (note) R.string.ann_note else R.string.ann_text)) },
        text = {
            Column {
                TextFormatBar(
                    font = fmt.font, onFont = { fmt = fmt.copy(font = it) },
                    sizeLabel = "${fmt.size.toInt()} pt",
                    onSmaller = { fmt = fmt.copy(size = (fmt.size - 2f).coerceAtLeast(6f)) },
                    onLarger = { fmt = fmt.copy(size = (fmt.size + 2f).coerceAtMost(72f)) },
                    align = fmt.align, onAlign = { fmt = fmt.copy(align = it) },
                    bold = fmt.bold, onBold = { fmt = fmt.copy(bold = !fmt.bold) },
                    italic = fmt.italic, onItalic = { fmt = fmt.copy(italic = !fmt.italic) },
                    showJustify = false,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                // ô nhập hiển thị đúng kiểu chữ sẽ đặt lên trang
                OutlinedTextField(
                    text, { text = it }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fmt.font.composeFamily(),
                        fontWeight = if (fmt.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        fontStyle = if (fmt.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
                        textAlign = fmt.align.toTextAlign(),
                        fontSize = (fmt.size * 1.15f).coerceIn(10f, 34f).sp,
                    ),
                )
            }
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onOk(text.trim(), fmt) }) { Text(stringResource(R.string.action_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Bảng ký: vẽ bằng ngón tay, xuất PNG nền trong suốt đã cắt sát nét ký. */
@Composable
private fun SignatureDialog(onDismiss: () -> Unit, onOk: (Bitmap) -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var inkColor by remember { mutableStateOf(0xFF0B1A7A.toInt()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ann_sign)) },
        text = {
            Column {
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth().height(200.dp).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))) {
                    Canvas(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current.clear(); current.add(it) },
                                onDrag = { c, _ -> c.consume(); current.add(c.position) },
                                onDragEnd = { strokes.add(current.toList()); current.clear() },
                            )
                        },
                    ) {
                        canvasSize = size
                        (strokes + listOf(current.toList())).forEach { st ->
                            if (st.size < 2) return@forEach
                            val p = Path().apply { moveTo(st[0].x, st[0].y); st.drop(1).forEach { lineTo(it.x, it.y) } }
                            drawPath(p, Color(inkColor), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    listOf(0xFF0B1A7A.toInt(), 0xFF151821.toInt(), 0xFFE5484D.toInt()).forEach { c ->
                        Box(Modifier.padding(end = 8.dp).size(24.dp).clip(CircleShape).background(Color(c)).border(if (c == inkColor) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape).clickable { inkColor = c })
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear() }) { Text(stringResource(R.string.action_clear)) }
                }
                Text(stringResource(R.string.sign_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = strokes.isNotEmpty(), onClick = { onOk(renderSignature(strokes, inkColor, 4f)) }) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun renderSignature(strokes: List<List<Offset>>, argb: Int, width: Float): Bitmap {
    val pts = strokes.flatten()
    val minX = pts.minOf { it.x } - width * 2
    val minY = pts.minOf { it.y } - width * 2
    val maxX = pts.maxOf { it.x } + width * 2
    val maxY = pts.maxOf { it.y } + width * 2
    val scale = 2f
    val bw = ((maxX - minX) * scale).toInt().coerceAtLeast(8)
    val bh = ((maxY - minY) * scale).toInt().coerceAtLeast(8)
    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true; color = argb; style = android.graphics.Paint.Style.STROKE
        strokeWidth = width * scale; strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
    }
    for (st in strokes) {
        if (st.size < 2) continue
        val p = android.graphics.Path()
        p.moveTo((st[0].x - minX) * scale, (st[0].y - minY) * scale)
        st.drop(1).forEach { p.lineTo((it.x - minX) * scale, (it.y - minY) * scale) }
        c.drawPath(p, paint)
    }
    return bmp
}

