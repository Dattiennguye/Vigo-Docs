package com.vigo.docs.feature.office

import kotlin.math.roundToInt
import com.vigo.docs.core.designsystem.composeFamily
import com.vigo.docs.core.designsystem.AlignChoice
import com.vigo.docs.core.designsystem.TextFormatBar
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.domain.office.ImageNode
import com.vigo.docs.domain.office.PageBreakNode
import com.vigo.docs.domain.office.ParaAlign
import com.vigo.docs.domain.office.Paragraph
import com.vigo.docs.domain.office.RichDocument
import com.vigo.docs.domain.office.TableNode
import java.io.File

internal fun annotated(p: Paragraph): AnnotatedString = buildAnnotatedString {
    if (p.bullet) append("•  ")
    for (r in p.runs) {
        withStyle(
            SpanStyle(
                fontWeight = if (r.bold) FontWeight.Bold else null,
                fontStyle = if (r.italic) FontStyle.Italic else null,
                textDecoration = if (r.underline) TextDecoration.Underline else null,
                color = r.colorArgb?.let { Color(it) } ?: Color.Unspecified,
                fontSize = r.sizePt?.let { (it * 1.15f).coerceIn(7f, 80f).sp } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                fontFamily = r.font?.composeFamily(),
            ),
        ) { append(r.text) }
    }
}

internal fun ParaAlign.toCompose() = when (this) { ParaAlign.CENTER -> TextAlign.Center; ParaAlign.RIGHT -> TextAlign.End; ParaAlign.JUSTIFY -> TextAlign.Justify; ParaAlign.LEFT -> TextAlign.Start }

@Composable
internal fun WordView(doc: RichDocument, editing: Boolean, vm: OfficeViewModel) {
    var selected by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var showReplace by remember { mutableStateOf(false) }
    var editCell by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.insertImageAfter(selected ?: (doc.nodes.size - 1), uri) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (editing) {
            val i = selected
            val p = i?.let { doc.nodes.getOrNull(it) as? Paragraph }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
              Column {
                // Định dạng đoạn đang chọn: kiểu chữ, cỡ chữ, căn lề, đậm, nghiêng
                if (p != null && i != null) {
                    val first = p.runs.firstOrNull()
                    TextFormatBar(
                        font = first?.font ?: com.vigo.docs.domain.model.TextFont.SANS, onFont = { vm.setFont(i, it) },
                        sizeLabel = "${(first?.sizePt ?: vm.defaultSize(p)).roundToInt()} pt",
                        onSmaller = { vm.scaleSize(i, 1f / 1.12f) }, onLarger = { vm.scaleSize(i, 1.12f) },
                        align = when (p.align) { ParaAlign.LEFT -> AlignChoice.LEFT; ParaAlign.CENTER -> AlignChoice.CENTER; ParaAlign.RIGHT -> AlignChoice.RIGHT; ParaAlign.JUSTIFY -> AlignChoice.JUSTIFY },
                        onAlign = { a -> vm.setAlign(i, when (a) { AlignChoice.LEFT -> ParaAlign.LEFT; AlignChoice.CENTER -> ParaAlign.CENTER; AlignChoice.RIGHT -> ParaAlign.RIGHT; AlignChoice.JUSTIFY -> ParaAlign.JUSTIFY }) },
                        bold = p.runs.isNotEmpty() && p.runs.all { it.bold }, onBold = { vm.toggleStyle(i, bold = true) },
                        italic = p.runs.isNotEmpty() && p.runs.all { it.italic }, onItalic = { vm.toggleStyle(i, italic = true) },
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    )
                } else {
                    Text(stringResource(R.string.fmt_pick_paragraph), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
                    var headingMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { headingMenu = true }, enabled = p != null) { Icon(Icons.Outlined.Title, stringResource(R.string.block_heading)) }
                        DropdownMenu(headingMenu, { headingMenu = false }) {
                            listOf(0 to R.string.block_paragraph, 1 to R.string.office_h1, 2 to R.string.office_h2, 3 to R.string.office_h3).forEach { (lvl, label) ->
                                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { headingMenu = false; i?.let { vm.setHeading(it, lvl) } })
                            }
                        }
                    }
                    IconButton(onClick = { i?.let { vm.toggleStyle(it, underline = true) } }, enabled = p != null) { Icon(Icons.Outlined.FormatUnderlined, null) }
                    IconButton(onClick = { i?.let { vm.toggleBullet(it) } }, enabled = p != null) { Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, null) }
                    IconButton(onClick = { vm.insertParagraphAfter(i ?: (doc.nodes.size - 1)) }) { Icon(Icons.Outlined.Add, stringResource(R.string.ocr_add_paragraph)) }
                    IconButton(onClick = { vm.insertTableAfter(i ?: (doc.nodes.size - 1), 3, 3) }) { Icon(Icons.Outlined.TableChart, stringResource(R.string.office_insert_table)) }
                    IconButton(onClick = { pickImage.launch("image/*") }) { Icon(Icons.Outlined.AddPhotoAlternate, stringResource(R.string.ann_image)) }
                    IconButton(onClick = { i?.let { vm.moveNode(it, -1); selected = it - 1 } }, enabled = i != null && i > 0) { Icon(Icons.Outlined.KeyboardArrowUp, null) }
                    IconButton(onClick = { i?.let { vm.moveNode(it, 1); selected = it + 1 } }, enabled = i != null && i < doc.nodes.lastIndex) { Icon(Icons.Outlined.KeyboardArrowDown, null) }
                    IconButton(onClick = { i?.let { vm.deleteNode(it); selected = null } }, enabled = i != null) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
                    IconButton(onClick = { showReplace = true }) { Icon(Icons.Outlined.FindReplace, stringResource(R.string.ocr_find_replace)) }
                }
              }
            }
        }
        // "Trang giấy" trắng ở giữa, đọc thoải mái trên điện thoại
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            itemsIndexed(doc.nodes) { idx, n ->
                val isSel = editing && selected == idx
                val base = Modifier.fillMaxWidth().background(Color.White)
                    .then(if (isSel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary) else Modifier)
                    .then(if (editing) Modifier.clickable { if (selected == idx && n is Paragraph) editText = idx to n.text else selected = idx } else Modifier)
                    .padding(horizontal = 20.dp, vertical = 2.dp)
                when (n) {
                    is Paragraph -> {
                        val style = when (n.headingLevel) {
                            1 -> MaterialTheme.typography.headlineSmall
                            2 -> MaterialTheme.typography.titleLarge
                            3 -> MaterialTheme.typography.titleMedium
                            in 4..6 -> MaterialTheme.typography.titleSmall
                            else -> MaterialTheme.typography.bodyLarge
                        }
                        Text(
                            if (n.text.isEmpty() && editing) AnnotatedString(" ") else annotated(n),
                            style = style.copy(color = Color(0xFF1B1B1F)),
                            textAlign = n.align.toCompose(),
                            modifier = base.padding(vertical = if (n.headingLevel > 0) 8.dp else 3.dp),
                        )
                    }
                    is TableNode -> Box(base.padding(vertical = 6.dp).horizontalScroll(rememberScrollState())) {
                        Column(Modifier.border(1.dp, Color(0xFF999999))) {
                            n.rows.forEachIndexed { ri, row ->
                                Row {
                                    for (ci in 0 until n.columnCount) {
                                        val cell = row.getOrNull(ci).orEmpty()
                                        Text(
                                            cell.joinToString("\n") { it.text },
                                            style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF1B1B1F)),
                                            modifier = Modifier.widthIn(min = 80.dp, max = 220.dp).border(0.5.dp, Color(0xFFBBBBBB))
                                                .then(if (editing) Modifier.clickable { selected = idx; editCell = Triple(idx, ri, ci) } else Modifier)
                                                .padding(6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is ImageNode -> AsyncImage(File(n.path), null, contentScale = ContentScale.FillWidth, modifier = base.padding(vertical = 6.dp))
                    PageBreakNode -> Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(10.dp).fillMaxWidth().background(Color.White))
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
            if (editing && (doc.nodes.size > 1 || selected != null)) {
                val t = doc.nodes.getOrNull(selected ?: -1) as? TableNode
                if (t != null) item {
                    Row {
                        TextButton(onClick = { vm.tableAddRow(selected!!) }) { Text(stringResource(R.string.table_row_below)) }
                        TextButton(onClick = { vm.tableAddColumn(selected!!) }) { Text(stringResource(R.string.table_col_right)) }
                    }
                }
            }
        }
    }

    editText?.let { (idx, initial) ->
        var v by remember(idx) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { editText = null },
            title = { Text(stringResource(R.string.office_edit_paragraph)) },
            text = {
                Column {
                    BasicTextField(
                        v, { v = it }, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(10.dp),
                    )
                    Text(stringResource(R.string.office_edit_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            },
            confirmButton = { TextButton(onClick = { vm.editParagraph(idx, v); editText = null }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editText = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    editCell?.let { (idx, r, c) ->
        val t = doc.nodes.getOrNull(idx) as? TableNode
        var v by remember(editCell) { mutableStateOf(t?.rows?.getOrNull(r)?.getOrNull(c)?.joinToString("\n") { it.text }.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editCell = null },
            title = { Text(stringResource(R.string.table_edit_cell)) },
            text = { OutlinedTextField(v, { v = it }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { vm.editTableCell(idx, r, c, v); editCell = null }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editCell = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showReplace) {
        var find by remember { mutableStateOf("") }
        var rep by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReplace = false },
            title = { Text(stringResource(R.string.ocr_find_replace)) },
            text = {
                Column {
                    OutlinedTextField(find, { find = it }, label = { Text(stringResource(R.string.find_label)) }, singleLine = true)
                    OutlinedTextField(rep, { rep = it }, label = { Text(stringResource(R.string.replace_label)) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = find.isNotEmpty(), onClick = {
                    val n = vm.replaceAll(find, rep)
                    Toast.makeText(context, context.getString(R.string.replaced_n, n), Toast.LENGTH_SHORT).show()
                    showReplace = false
                }) { Text(stringResource(R.string.replace_all)) }
            },
            dismissButton = { TextButton(onClick = { showReplace = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

