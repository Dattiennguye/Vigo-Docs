package com.vigo.docs.services.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Công cụ ảnh cho OCR: đọc ảnh đúng chiều, giới hạn kích thước, làm sạch nền. */
object ImageTools {

    /** Cạnh dài tối đa khi lưu / nhận dạng. Đủ nét cho chữ nhỏ mà không tốn RAM. */
    const val MAX_SIDE = 3000

    /** Đọc ảnh với kích thước giới hạn và xoay theo EXIF. */
    fun decode(context: Context, uri: Uri, maxSide: Int = MAX_SIDE): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)
        if (rotation != 0) bmp = rotate(bmp, rotation.toFloat())
        return scaleDown(bmp, maxSide)
    }

    fun rotate(src: Bitmap, degrees: Float): Bitmap {
        val m = Matrix().apply { postRotate(degrees) }
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (out !== src) src.recycle()
        return out
    }

    fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val longSide = max(src.width, src.height)
        if (longSide <= maxSide) return src
        val k = maxSide.toFloat() / longSide
        val out = Bitmap.createScaledBitmap(src, (src.width * k).roundToInt(), (src.height * k).roundToInt(), true)
        if (out !== src) src.recycle()
        return out
    }

    fun saveJpeg(bmp: Bitmap, file: File, quality: Int = 88) {
        file.parentFile?.mkdirs()
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
    }

    /**
     * Chế độ "Tài liệu sạch": chuẩn hóa nền về trắng (loại bóng, ố vàng, nếp gấp nhẹ),
     * tăng tương phản chữ. Chia ảnh cho nền ước lượng (ảnh thu nhỏ + làm mờ) — nhanh, không cần OpenCV.
     * Không cắt / biến dạng nội dung: kích thước giữ nguyên.
     */
    fun clean(src: Bitmap, grayscale: Boolean = true): Bitmap {
        val w = src.width
        val h = src.height
        // Ước lượng nền: thu nhỏ mạnh rồi phóng lại (làm mờ tự nhiên), dùng giá trị sáng nhất vùng lân cận
        val smallW = (w / 24).coerceAtLeast(8)
        val smallH = (h / 24).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(src, smallW, smallH, true)
        val sp = IntArray(smallW * smallH).also { small.getPixels(it, 0, smallW, 0, 0, smallW, smallH) }
        small.recycle()
        // giãn nở (max filter 3x3) để nền không bị chữ kéo tối
        val dil = IntArray(sp.size)
        for (y in 0 until smallH) for (x in 0 until smallW) {
            var best = 0
            var bestL = -1
            for (dy in -1..1) for (dx in -1..1) {
                val xx = (x + dx).coerceIn(0, smallW - 1)
                val yy = (y + dy).coerceIn(0, smallH - 1)
                val c = sp[yy * smallW + xx]
                val l = lum(c)
                if (l > bestL) { bestL = l; best = c }
            }
            dil[y * smallW + x] = best
        }
        val bgSmall = Bitmap.createBitmap(dil, smallW, smallH, Bitmap.Config.ARGB_8888)
        val bg = Bitmap.createScaledBitmap(bgSmall, w, h, true)
        bgSmall.recycle()

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = IntArray(w)
        val bgRow = IntArray(w)
        for (y in 0 until h) {
            src.getPixels(row, 0, w, 0, y, w, 1)
            bg.getPixels(bgRow, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val c = row[x]
                val b = bgRow[x]
                if (grayscale) {
                    val v = contrast(norm(lum(c), lum(b)))
                    row[x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                } else {
                    val r = contrast(norm((c shr 16) and 0xFF, (b shr 16) and 0xFF))
                    val g = contrast(norm((c shr 8) and 0xFF, (b shr 8) and 0xFF))
                    val bl = contrast(norm(c and 0xFF, b and 0xFF))
                    row[x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
                }
            }
            out.setPixels(row, 0, w, 0, y, w, 1)
        }
        bg.recycle()
        return out
    }

    private fun lum(c: Int): Int = (((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8

    /** giá trị / nền → 0..255 (nền thành trắng) */
    private fun norm(v: Int, bg: Int): Int = if (bg <= 8) v else (v * 255 / bg).coerceIn(0, 255)

    /** Đường cong tương phản: kéo phần gần trắng về trắng, làm đậm chữ. */
    private fun contrast(v: Int): Int = when {
        v >= 220 -> 255
        v <= 60 -> (v * 0.5f).toInt()
        else -> ((v - 60) * 255f / 160f).toInt().coerceIn(0, 255)
    }
}
