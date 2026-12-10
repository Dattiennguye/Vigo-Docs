package com.vigo.docs.services.pdf

import android.content.Context
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.vigo.docs.domain.model.TextFont

/** Nạp phông (có dấu tiếng Việt) cho một tài liệu PDF, mỗi phông chỉ nạp một lần. */
class PdfFonts(private val context: Context, private val doc: PDDocument) {
    private val cache = HashMap<String, PDType0Font>()

    fun get(font: TextFont, bold: Boolean): PDType0Font {
        val file = when (font) {
            TextFont.SANS -> if (bold) "DejaVuSans-Bold" else "DejaVuSans"
            TextFont.SERIF -> if (bold) "DejaVuSerif-Bold" else "DejaVuSerif"
            TextFont.MONO -> if (bold) "DejaVuSansMono-Bold" else "DejaVuSansMono"
        }
        return cache.getOrPut(file) { context.assets.open("fonts/$file.ttf").use { PDType0Font.load(doc, it) } }
    }
}
