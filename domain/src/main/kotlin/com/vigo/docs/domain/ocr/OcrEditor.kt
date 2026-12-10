package com.vigo.docs.domain.ocr

/** Các thao tác sửa kết quả OCR — thuần, trả về bản mới (phục vụ hoàn tác / làm lại). */
object OcrEditor {

    fun updateBlockText(doc: OcrDocument, blockId: String, text: String): OcrDocument =
        mapBlocks(doc) { if (it.id == blockId) it.copy(text = text) else it }

    fun updateCell(doc: OcrDocument, blockId: String, row: Int, col: Int, text: String): OcrDocument =
        mapBlocks(doc) { b ->
            val t = b.table
            if (b.id != blockId || t == null) b else {
                val others = t.cells.filterNot { it.row == row && it.col == col }
                val table = t.copy(cells = others + (t.cell(row, col)?.copy(text = text) ?: OcrCell(row, col, text)))
                b.copy(table = table, text = tableText(table))
            }
        }

    fun addTableRow(doc: OcrDocument, blockId: String, after: Int): OcrDocument = mapTable(doc, blockId) { t ->
        val shifted = t.cells.map { if (it.row > after) it.copy(row = it.row + 1) else it }
        t.copy(rows = t.rows + 1, cells = shifted)
    }

    fun deleteTableRow(doc: OcrDocument, blockId: String, row: Int): OcrDocument = mapTable(doc, blockId) { t ->
        if (t.rows <= 1) t else t.copy(
            rows = t.rows - 1,
            cells = t.cells.filter { it.row != row }.map { if (it.row > row) it.copy(row = it.row - 1) else it },
        )
    }

    fun addTableColumn(doc: OcrDocument, blockId: String, after: Int): OcrDocument = mapTable(doc, blockId) { t ->
        t.copy(cols = t.cols + 1, cells = t.cells.map { if (it.col > after) it.copy(col = it.col + 1) else it })
    }

    fun deleteTableColumn(doc: OcrDocument, blockId: String, col: Int): OcrDocument = mapTable(doc, blockId) { t ->
        if (t.cols <= 1) t else t.copy(
            cols = t.cols - 1,
            cells = t.cells.filter { it.col != col }.map { if (it.col > col) it.copy(col = it.col - 1) else it },
        )
    }

    /** Gộp ô (r, c) với ô bên phải: nối nội dung, tăng colSpan. */
    fun mergeCellRight(doc: OcrDocument, blockId: String, row: Int, col: Int): OcrDocument = mapTable(doc, blockId) { t ->
        val a = t.cell(row, col) ?: OcrCell(row, col, "")
        val nextCol = col + a.colSpan
        if (nextCol >= t.cols) return@mapTable t
        val b = t.cell(row, nextCol)
        val merged = a.copy(text = listOf(a.text, b?.text.orEmpty()).filter { it.isNotBlank() }.joinToString(" "), colSpan = a.colSpan + (b?.colSpan ?: 1))
        t.copy(cells = t.cells.filterNot { (it.row == row && it.col == col) || (it.row == row && it.col == nextCol) } + merged)
    }

    /** Tách ô đã gộp về lại một cột. */
    fun splitCell(doc: OcrDocument, blockId: String, row: Int, col: Int): OcrDocument = mapTable(doc, blockId) { t ->
        val a = t.cell(row, col) ?: return@mapTable t
        if (a.colSpan <= 1) t else t.copy(cells = t.cells.filterNot { it.row == row && it.col == col } + a.copy(colSpan = 1))
    }

    /** Đổi định dạng chữ (cỡ, kiểu chữ, căn lề, đậm, nghiêng) của các khối. */
    fun setStyle(doc: OcrDocument, ids: Set<String>, f: (BlockStyle) -> BlockStyle): OcrDocument =
        mapBlocks(doc) { b -> if (b.id in ids) b.copy(style = f(b.style).copy(customized = true)) else b }

    fun deleteBlocks(doc: OcrDocument, ids: Set<String>): OcrDocument =
        doc.copy(pages = doc.pages.map { p ->
            // khối nhận dạng từ ảnh (có dòng gốc) → nhớ vùng để xoá chữ trên ảnh
            val gone = p.blocks.filter { it.id in ids && it.lines.isNotEmpty() }.map { it.box }
            p.copy(blocks = p.blocks.filterNot { it.id in ids }, erased = p.erased + gone)
        })

    fun setType(doc: OcrDocument, ids: Set<String>, type: BlockType): OcrDocument = mapBlocks(doc) { b ->
        if (b.id in ids && b.type != BlockType.TABLE) b.copy(type = type, style = b.style.copy(bold = type == BlockType.HEADING)) else b
    }

    /** Gộp nhiều khối (cùng trang) thành một đoạn, theo thứ tự hiện tại. */
    fun mergeBlocks(doc: OcrDocument, ids: Set<String>): OcrDocument = doc.copy(
        pages = doc.pages.map { p ->
            val sel = p.blocks.filter { it.id in ids && it.type != BlockType.TABLE }
            if (sel.size < 2) p else {
                val first = sel.first()
                val merged = first.copy(
                    text = sel.joinToString("\n") { it.text },
                    originalText = sel.joinToString("\n") { it.originalText },
                    box = Box.unionOf(sel.map { it.box }),
                    lines = sel.flatMap { it.lines },
                    confidence = sel.map { it.confidence }.average().toFloat(),
                )
                p.copy(blocks = p.blocks.mapNotNull { b -> when { b.id == first.id -> merged; b.id in ids && b.type != BlockType.TABLE -> null; else -> b } })
            }
        },
    )

    fun moveBlock(doc: OcrDocument, blockId: String, delta: Int): OcrDocument = doc.copy(
        pages = doc.pages.map { p ->
            val i = p.blocks.indexOfFirst { it.id == blockId }
            val j = i + delta
            if (i < 0 || j !in p.blocks.indices) p else p.copy(blocks = p.blocks.toMutableList().apply { add(j, removeAt(i)) })
        },
    )

    fun addBlockAfter(doc: OcrDocument, pageIndex: Int, afterBlockId: String?, newId: String): OcrDocument = doc.copy(
        pages = doc.pages.mapIndexed { pi, p ->
            if (pi != pageIndex) p else {
                val idx = afterBlockId?.let { id -> p.blocks.indexOfFirst { it.id == id } } ?: (p.blocks.size - 1)
                val anchor = p.blocks.getOrNull(idx)
                val box = anchor?.box?.let { Box(it.left, it.bottom + 4, it.right, it.bottom + 40) } ?: Box(0, 0, p.width, 40)
                val nb = OcrBlock(newId, BlockType.PARAGRAPH, box, "", "", style = anchor?.style?.copy(bold = false) ?: BlockStyle())
                p.copy(blocks = p.blocks.toMutableList().apply { add(idx + 1, nb) })
            }
        },
    )

    fun movePage(doc: OcrDocument, from: Int, to: Int): OcrDocument {
        if (from !in doc.pages.indices || to !in doc.pages.indices) return doc
        return doc.copy(pages = doc.pages.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun deletePage(doc: OcrDocument, index: Int): OcrDocument =
        if (doc.pages.size <= 1 || index !in doc.pages.indices) doc else doc.copy(pages = doc.pages.filterIndexed { i, _ -> i != index })

    fun appendPages(doc: OcrDocument, pages: List<OcrPage>): OcrDocument = doc.copy(pages = doc.pages + pages)

    /** Tìm & thay thế trong toàn tài liệu. @return tài liệu mới và số chỗ đã thay. */
    fun replaceAll(doc: OcrDocument, find: String, replace: String, ignoreCase: Boolean = true): Pair<OcrDocument, Int> {
        if (find.isEmpty()) return doc to 0
        var count = 0
        val regex = Regex(Regex.escape(find), if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet())
        val out = mapBlocks(doc) { b ->
            if (b.table != null) {
                val cells = b.table.cells.map { c ->
                    val n = regex.findAll(c.text).count()
                    count += n
                    if (n > 0) c.copy(text = regex.replace(c.text, Regex.escapeReplacement(replace))) else c
                }
                val t = b.table.copy(cells = cells)
                b.copy(table = t, text = tableText(t))
            } else {
                val n = regex.findAll(b.text).count()
                count += n
                if (n > 0) b.copy(text = regex.replace(b.text, Regex.escapeReplacement(replace))) else b
            }
        }
        return out to count
    }

    fun countMatches(doc: OcrDocument, find: String, ignoreCase: Boolean = true): Int {
        if (find.isEmpty()) return 0
        val regex = Regex(Regex.escape(find), if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet())
        return doc.pages.sumOf { p -> p.blocks.sumOf { b -> regex.findAll(b.plainText()).count() } }
    }

    fun tableText(t: OcrTable): String =
        (0 until t.rows).joinToString("\n") { r -> (0 until t.cols).joinToString("\t") { c -> t.text(r, c) } }

    private fun mapBlocks(doc: OcrDocument, f: (OcrBlock) -> OcrBlock) =
        doc.copy(pages = doc.pages.map { p -> p.copy(blocks = p.blocks.map(f)) })

    private fun mapTable(doc: OcrDocument, blockId: String, f: (OcrTable) -> OcrTable) = mapBlocks(doc) { b ->
        val t = b.table
        if (b.id != blockId || t == null) b else f(t).let { nt -> b.copy(table = nt, text = tableText(nt)) }
    }
}

/** Lịch sử hoàn tác / làm lại có giới hạn. */
class UndoStack<T>(private val limit: Int = 50) {
    private val undo = ArrayDeque<T>()
    private val redo = ArrayDeque<T>()
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun push(previous: T) {
        undo.addLast(previous)
        if (undo.size > limit) undo.removeFirst()
        redo.clear()
    }

    fun undo(current: T): T? = undo.removeLastOrNull()?.also { redo.addLast(current) }
    fun redo(current: T): T? = redo.removeLastOrNull()?.also { undo.addLast(current) }
}
