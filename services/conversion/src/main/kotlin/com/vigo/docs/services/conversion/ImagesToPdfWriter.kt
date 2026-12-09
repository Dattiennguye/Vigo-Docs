package com.vigo.docs.services.conversion

import android.content.Context
import android.graphics.Bitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

enum class PdfPageSize { FIT_IMAGE, A4, LETTER }

/** Ghép ảnh thành PDF (mỗi ảnh một trang). Ảnh được nạp lần lượt để tiết kiệm RAM. */
@Singleton
class ImagesToPdfWriter @Inject constructor(@ApplicationContext context: Context) {
    init {
        PDFBoxResourceLoader.init(context)
    }

    fun write(count: Int, out: OutputStream, pageSize: PdfPageSize = PdfPageSize.FIT_IMAGE, quality: Float = 0.82f, marginPt: Float = 0f, image: (Int) -> Bitmap) {
        PDDocument().use { pdf ->
            pdf.documentInformation.creator = "VIGO Docs"
            for (i in 0 until count) {
                val bmp = image(i)
                try {
                    val rect = when (pageSize) {
                        PdfPageSize.FIT_IMAGE -> PDRectangle(PDRectangle.A4.width, PDRectangle.A4.width * bmp.height / bmp.width)
                        PdfPageSize.A4 -> if (bmp.width > bmp.height) PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) else PDRectangle.A4
                        PdfPageSize.LETTER -> if (bmp.width > bmp.height) PDRectangle(PDRectangle.LETTER.height, PDRectangle.LETTER.width) else PDRectangle.LETTER
                    }
                    val page = PDPage(rect)
                    pdf.addPage(page)
                    val img = JPEGFactory.createFromImage(pdf, bmp, quality)
                    val availW = rect.width - 2 * marginPt
                    val availH = rect.height - 2 * marginPt
                    val k = min(availW / bmp.width, availH / bmp.height)
                    val w = bmp.width * k
                    val h = bmp.height * k
                    PDPageContentStream(pdf, page).use { cs ->
                        cs.drawImage(img, (rect.width - w) / 2, (rect.height - h) / 2, w, h)
                    }
                } finally {
                    bmp.recycle()
                }
            }
            pdf.save(out)
        }
    }
}
