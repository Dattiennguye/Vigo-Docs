package com.vigo.docs.feature.office

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vigo.docs.core.designsystem.R
import com.vigo.docs.domain.office.Formula
import com.vigo.docs.domain.office.Workbook
import com.vigo.docs.domain.util.TextFold

private val CELL_W = 110.dp
private val ROW_H = 36.dp
private val HEAD_W = 44.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SheetView(wb: Workbook, ui: OfficeUi, vm: OfficeViewModel) {
    val sheetIndex = ui.sheet.coerceIn(0, (wb.sheets.size - 1).coerceAtLeast(0))
    val sheet = wb.sheets.getOrNull(sheetIndex) ?: return
    val rows = sheet.rows
    val cols = maxOf(sheet.columnCount, if (ui.editing) 1 else 0)
    var sel by remember(sheetIndex) { mutableStateOf<Pair<Int, Int>?>(null) }
    var edit by remember(sheetIndex) { mutableStateOf("") }
    var filter by remember(sheetIndex) { mutableStateOf<Pair<Int, String>?>(null) }
    var showSort by remember { mutableStateOf(false) }
    var showFilter by remember { mutableStateOf(false) }
    var showChart by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val raw = { r: Int, c: Int -> rows.getOrNull(r)?.getOrNull(c).orEmpty() }
    LaunchedEffect(sel, rows) { sel?.let { (r, c) -> edit = raw(r, c) } }

    val visibleRows = remember(rows, filter) {
        val f = filter
        rows.indices.filter { r -> f == null || r == 0 || TextFold.matches(Formula.display(raw(r, f.first), raw), f.second) }
    }
    val hScroll = rememberScrollState()

    Column(Modifier.fillMaxSize()) {
        // ---- thanh công cụ ----
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ref = sel?.let { (r, c) -> "${Formula.colName(c)}${r + 1}" } ?: "—"
                    Text(ref, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(52.dp).padding(start = 8.dp))
                    if (ui.editing) {
                        OutlinedTextField(
                            value = edit, onValueChange = { edit = it }, singleLine = true, enabled = sel != null,
                            placeholder = { Text(stringResource(R.string.sheet_cell_hint), fontSize = 12.sp) },
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        )
                        IconButton(onClick = { sel?.let { (r, c) -> vm.setCell(r, c, edit) } }, enabled = sel != null) { Icon(Icons.Outlined.Check, stringResource(R.string.action_save)) }
                    } else {
                        Text(
                            sel?.let { (r, c) -> raw(r, c) }.orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                        )
                    }
                    IconButton(onClick = { showSort = true }, enabled = sel != null && ui.editing) { Icon(Icons.Outlined.Sort, stringResource(R.string.sort_title)) }
                    IconButton(onClick = { if (filter != null) filter = null else showFilter = true }, enabled = sel != null || filter != null) {
                        Icon(Icons.Outlined.FilterAlt, stringResource(R.string.sheet_filter), tint = if (filter != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showChart = true }, enabled = sel != null) { Icon(Icons.Outlined.BarChart, stringResource(R.string.sheet_chart)) }
                    if (ui.editing) Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, null) }
                        DropdownMenu(menu, { menu = false }) {
                            val (r, c) = sel ?: (rows.size to cols)
                            DropdownMenuItem(text = { Text(stringResource(R.string.sheet_row_above)) }, onClick = { menu = false; vm.insertRow(r) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.table_row_below)) }, onClick = { menu = false; vm.insertRow(r + 1) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.sheet_col_left)) }, onClick = { menu = false; vm.insertColumn(c) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.table_col_right)) }, onClick = { menu = false; vm.insertColumn(c + 1) })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text(stringResource(R.string.table_delete_row)) }, enabled = sel != null, onClick = { menu = false; vm.deleteRow(r); sel = null })
                            DropdownMenuItem(text = { Text(stringResource(R.string.table_delete_col)) }, enabled = sel != null, onClick = { menu = false; vm.deleteColumn(c); sel = null })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text(stringResource(R.string.sheet_add_sheet)) }, onClick = { menu = false; vm.addSheet() })
                        }
                    }
                }
                if (wb.sheets.size > 1 || ui.editing) {
                    LazyRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
                        items(wb.sheets.size) { i ->
                            FilterChip(i == sheetIndex, { vm.setSheet(i); sel = null }, label = { Text(wb.sheets[i].name, maxLines = 1) }, modifier = Modifier.padding(end = 6.dp))
                        }
                    }
                }
                if (wb.truncated) Text(stringResource(R.string.sheet_truncated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
        // ---- lưới ----
        Box(Modifier.fillMaxSize().horizontalScroll(hScroll)) {
            LazyColumn(Modifier.width(HEAD_W + CELL_W * (cols + if (ui.editing) 1 else 0)).fillMaxHeight()) {
                stickyHeader {
                    Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
                        HeaderCell("", HEAD_W)
                        for (c in 0 until cols + if (ui.editing) 1 else 0) HeaderCell(Formula.colName(c), CELL_W, highlighted = sel?.second == c)
                    }
                }
                items(visibleRows, key = { it }) { r ->
                    Row(Modifier.height(ROW_H)) {
                        HeaderCell("${r + 1}", HEAD_W, highlighted = sel?.first == r)
                        for (c in 0 until cols + if (ui.editing) 1 else 0) {
                            val v = Formula.display(raw(r, c), raw)
                            val isSel = sel == (r to c)
                            val numeric = v.replace(',', '.').toDoubleOrNull() != null
                            Text(
                                v,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (v.startsWith("#")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                ),
                                textAlign = if (numeric) TextAlign.End else TextAlign.Start,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(CELL_W).fillMaxHeight()
                                    .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .border(if (isSel) 2.dp else 0.5.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                    .clickable { sel = r to c }
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
                if (ui.editing) item {
                    TextButton(onClick = { vm.insertRow(rows.size) }) { Icon(Icons.Outlined.Add, null); Text(stringResource(R.string.sheet_add_row)) }
                }
            }
        }
    }

    if (showSort) sel?.let { (_, c) ->
        var header by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showSort = false },
            title = { Text(stringResource(R.string.sheet_sort_by, Formula.colName(c))) },
            text = { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { header = !header }) { Checkbox(header, { header = it }); Text(stringResource(R.string.sheet_has_header)) } },
            confirmButton = { TextButton(onClick = { vm.sortBy(c, true, header); showSort = false }) { Text("A → Z") } },
            dismissButton = { TextButton(onClick = { vm.sortBy(c, false, header); showSort = false }) { Text("Z → A") } },
        )
    }
    if (showFilter) sel?.let { (_, c) ->
        var q by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFilter = false },
            title = { Text(stringResource(R.string.sheet_filter_col, Formula.colName(c))) },
            text = { OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text(stringResource(R.string.sheet_filter_hint)) }) },
            confirmButton = { TextButton(onClick = { filter = c to q; showFilter = false }) { Text(stringResource(R.string.sheet_filter)) } },
            dismissButton = { TextButton(onClick = { showFilter = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showChart) sel?.let { (_, c) ->
        val data = rows.drop(1).mapNotNull { row ->
            val v = Formula.display(row.getOrNull(c).orEmpty(), raw).replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
            (row.getOrNull(if (c == 0) 1 else 0).orEmpty().take(12)) to v
        }.take(30)
        AlertDialog(
            onDismissRequest = { showChart = false },
            title = { Text(stringResource(R.string.sheet_chart_title, rows.firstOrNull()?.getOrNull(c)?.ifBlank { null } ?: Formula.colName(c))) },
            text = { if (data.isEmpty()) Text(stringResource(R.string.sheet_chart_empty)) else BarChart(data) },
            confirmButton = { TextButton(onClick = { showChart = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun HeaderCell(text: String, w: androidx.compose.ui.unit.Dp, highlighted: Boolean = false) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(w).height(ROW_H).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant).padding(top = 10.dp),
    )
}

/** Biểu đồ cột đơn giản, vẽ trực tiếp bằng Canvas (không cần thư viện). */
@Composable
private fun BarChart(data: List<Pair<String, Double>>) {
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        Canvas(Modifier.width((data.size * 44 + 20).dp.coerceAtLeast(260.dp)).height(240.dp)) {
            val max = data.maxOf { kotlin.math.abs(it.second) }.takeIf { it > 0 } ?: 1.0
            val chartH = size.height - 40.dp.toPx()
            val barW = 28.dp.toPx()
            data.forEachIndexed { i, (name, v) ->
                val h = (kotlin.math.abs(v) / max * chartH).toFloat()
                val x = 10.dp.toPx() + i * 44.dp.toPx()
                drawRect(if (v >= 0) primary else Color(0xFFE5484D), Offset(x, chartH - h), Size(barW, h))
                drawText(measurer, name, Offset(x - 4.dp.toPx(), chartH + 4.dp.toPx()), style = TextStyle(fontSize = 9.sp, color = label))
                val vs = if (v == Math.floor(v)) v.toLong().toString() else String.format("%.1f", v)
                drawText(measurer, vs, Offset(x, (chartH - h - 14.dp.toPx()).coerceAtLeast(0f)), style = TextStyle(fontSize = 9.sp, color = label))
            }
        }
    }
}
