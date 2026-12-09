package com.vigo.docs.services.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vigo.docs.domain.ocr.Box
import com.vigo.docs.domain.ocr.OcrLanguage
import com.vigo.docs.domain.ocr.OcrLine
import com.vigo.docs.domain.ocr.OcrWord
import com.vigo.docs.domain.ocr.RawBlock
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nhận dạng chữ trên thiết bị bằng ML Kit Text Recognition v2.
 * Không gửi ảnh ra ngoài. Engine nằm sau lớp này để sau này thay / bổ sung (Tesseract, OCR đám mây).
 */
@Singleton
class OcrEngine @Inject constructor() {

    private val recognizers = HashMap<OcrLanguage, TextRecognizer>()

    private fun recognizer(lang: OcrLanguage): TextRecognizer = synchronized(recognizers) {
        recognizers.getOrPut(lang) {
            when (lang) {
                OcrLanguage.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                OcrLanguage.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                OcrLanguage.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                OcrLanguage.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            }
        }
    }

    suspend fun recognize(bitmap: Bitmap, lang: OcrLanguage): List<RawBlock> {
        val text = recognizer(lang).process(InputImage.fromBitmap(bitmap, 0)).await()
        return text.textBlocks.mapNotNull { block -> toRaw(block) }
    }

    private fun toRaw(block: Text.TextBlock): RawBlock? {
        val lines = block.lines.mapNotNull { line ->
            val lb = line.boundingBox ?: return@mapNotNull null
            val words = line.elements.mapNotNull { e ->
                val eb = e.boundingBox ?: return@mapNotNull null
                OcrWord(nfc(e.text), eb.toBox(), e.confidence)
            }
            OcrLine(nfc(line.text), lb.toBox(), line.confidence, words)
        }
        if (lines.isEmpty()) return null
        return RawBlock(block.boundingBox?.toBox() ?: Box.unionOf(lines.map { it.box }), lines)
    }

    /** Chuẩn hóa Unicode dựng sẵn (NFC) để tiếng Việt có dấu hiển thị / tìm kiếm / xuất nhất quán. */
    private fun nfc(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC)

    private fun Rect.toBox() = Box(left, top, right, bottom)
}
