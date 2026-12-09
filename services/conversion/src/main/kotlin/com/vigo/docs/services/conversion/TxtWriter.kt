package com.vigo.docs.services.conversion

import com.vigo.docs.domain.ocr.BlockType
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.plainText
import java.io.OutputStream

object TxtWriter {
    fun write(doc: OcrDocument, out: OutputStream) {
        val text = doc.pages.joinToString("\n\n") { p ->
            p.blocks.filter { it.type != BlockType.PAGE_NUMBER }.joinToString("\n\n") { it.plainText() }
        }.trim() + "\n"
        // BOM UTF-8 giúp Notepad trên Windows hiển thị đúng tiếng Việt
        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        out.write(text.toByteArray(Charsets.UTF_8))
    }
}
