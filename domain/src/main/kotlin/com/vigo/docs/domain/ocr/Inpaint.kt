package com.vigo.docs.domain.ocr

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Xoá chữ khỏi ảnh mà không để lại "ô màu phẳng":
 *  1. Tìm đúng các nét chữ (điểm ảnh gần màu mực hơn màu nền), nới rộng vài px để ăn hết viền khử răng cưa.
 *  2. Lấp vùng nét chữ bằng nội suy kim tự tháp (push–pull) từ nền xung quanh → chuyển màu/độ sáng liền mạch.
 *  3. Cấy lại vân giấy/hoa văn: lấy phần chi tiết (ảnh − ảnh mờ) ở vị trí đối xứng gương ngay ngoài nét chữ.
 * Điểm ảnh không thuộc nét chữ được giữ nguyên → hoa văn nền quanh chữ còn nguyên vẹn.
 * Chạy thuần Kotlin trên mảng ARGB, không cần thư viện ngoài.
 */
object Inpaint {

    /**
     * @param pixels ảnh ARGB [width]×[height], sửa tại chỗ.
     * @param box vùng chứa chữ cần xoá (toạ độ của chính ảnh này).
     */
    fun eraseText(pixels: IntArray, width: Int, height: Int, box: Box, background: Int, ink: Int) {
        val bw = box.width; val bh = box.height
        if (bw <= 1 || bh <= 1 || width <= 0 || height <= 0) return
        // vùng làm việc rộng hơn để có nền tham chiếu
        val m = max(6, bh / 2)
        val x0 = max(0, box.left - m); val y0 = max(0, box.top - m)
        val x1 = min(width, box.right + m); val y1 = min(height, box.bottom + m)
        val w = x1 - x0; val h = y1 - y0
        if (w <= 2 || h <= 2) return
        val src = IntArray(w * h)
        for (y in 0 until h) System.arraycopy(pixels, (y0 + y) * width + x0, src, y * w, w)

        // ---- 1) mặt nạ nét chữ ----
        val mask = BooleanArray(w * h)
        val inkL = luma(ink); val bgL = luma(background)
        val contrast = abs(inkL - bgL)
        val bl = box.left - x0; val bt = box.top - y0; val br = box.right - x0; val bb = box.bottom - y0
        var count = 0
        for (y in max(0, bt) until min(h, bb)) for (x in max(0, bl) until min(w, br)) {
            val p = src[y * w + x]
            val dInk = dist(p, ink); val dBg = dist(p, background)
            val l = luma(p)
            val towardInk = contrast >= 24 && (if (inkL < bgL) l < bgL - contrast * 0.45f else l > bgL + contrast * 0.45f)
            if (dInk < dBg * 0.9f || towardInk) { mask[y * w + x] = true; count++ }
        }
        val boxArea = bw * bh
        if (count == 0) return
        // mực gần như trùng màu nền (không tách được) → xoá cả khung
        if (dist(ink, background) < 40 || count > boxArea * 0.85f) {
            for (y in max(0, bt) until min(h, bb)) for (x in max(0, bl) until min(w, br)) mask[y * w + x] = true
        }
        dilate(mask, w, h, max(1, (bh * 0.045f).roundToInt()) + 1)

        // ---- 2) lấp trơn bằng push–pull ----
        val n = w * h
        val r = FloatArray(n); val g = FloatArray(n); val b = FloatArray(n); val wt = FloatArray(n)
        for (i in 0 until n) if (!mask[i]) { val p = src[i]; r[i] = ((p shr 16) and 0xFF).toFloat(); g[i] = ((p shr 8) and 0xFF).toFloat(); b[i] = (p and 0xFF).toFloat(); wt[i] = 1f }
        pushPull(r, g, b, wt, w, h)

        // ---- 3) vân nền: chi tiết tần số cao ở vị trí đối xứng gương ----
        val blur = boxBlur(src, mask, w, h, 3)
        for (x in 0 until w) {
            var y = 0
            while (y < h) {
                if (!mask[y * w + x]) { y++; continue }
                val top = y
                while (y < h && mask[y * w + x]) y++
                val bottom = y // loại trừ
                for (yy in top until bottom) {
                    val up = top - 1 - (yy - top)
                    val down = bottom + (bottom - 1 - yy)
                    val sy = when {
                        (yy - top) <= (bottom - 1 - yy) && up >= 0 && !mask[up * w + x] -> up
                        down < h && !mask[down * w + x] -> down
                        up >= 0 && !mask[up * w + x] -> up
                        else -> -1
                    }
                    val i = yy * w + x
                    var dr = 0f; var dg = 0f; var db = 0f
                    if (sy >= 0) {
                        val s = src[sy * w + x]; val bs = blur[sy * w + x]
                        dr = ((s shr 16) and 0xFF) - ((bs shr 16) and 0xFF).toFloat()
                        dg = ((s shr 8) and 0xFF) - ((bs shr 8) and 0xFF).toFloat()
                        db = (s and 0xFF) - (bs and 0xFF).toFloat()
                    }
                    src[i] = (0xFF shl 24) or (clamp(r[i] + dr) shl 16) or (clamp(g[i] + dg) shl 8) or clamp(b[i] + db)
                }
            }
        }
        for (y in 0 until h) System.arraycopy(src, y * w, pixels, (y0 + y) * width + x0, w)
    }

    /** Vùng ảnh cần cắt ra (gồm lề nền tham chiếu) để xử lý [box] — tránh phải đọc cả ảnh lớn. */
    fun region(box: Box, width: Int, height: Int): Box {
        val m = max(6, box.height / 2) + 2
        return Box(max(0, box.left - m), max(0, box.top - m), min(width, box.right + m), min(height, box.bottom + m))
    }

    /** Nội suy kim tự tháp: điểm có trọng số 0 nhận màu từ các tầng thô hơn. */
    private fun pushPull(r: FloatArray, g: FloatArray, b: FloatArray, wt: FloatArray, w: Int, h: Int) {
        if (wt.all { it >= 1f }) return
        val cw = (w + 1) / 2; val ch = (h + 1) / 2
        val cr = FloatArray(cw * ch); val cg = FloatArray(cw * ch); val cb = FloatArray(cw * ch); val cwt = FloatArray(cw * ch)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x; val wi = wt[i]
            if (wi <= 0f) continue
            val j = (y / 2) * cw + x / 2
            cr[j] += r[i] * wi; cg[j] += g[i] * wi; cb[j] += b[i] * wi; cwt[j] += wi
        }
        for (j in cr.indices) if (cwt[j] > 0f) { cr[j] /= cwt[j]; cg[j] /= cwt[j]; cb[j] /= cwt[j]; cwt[j] = min(1f, cwt[j]) }
        if (cw == w && ch == h) { // không thu nhỏ được nữa
            val known = cwt.indices.filter { cwt[it] > 0f }
            if (known.isEmpty()) return
            val ar = known.map { cr[it] }.average().toFloat(); val ag = known.map { cg[it] }.average().toFloat(); val ab = known.map { cb[it] }.average().toFloat()
            for (j in cr.indices) if (cwt[j] <= 0f) { cr[j] = ar; cg[j] = ag; cb[j] = ab; cwt[j] = 1f }
        } else pushPull(cr, cg, cb, cwt, cw, ch)
        // kéo lên (song tuyến)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (wt[i] >= 1f) continue
            val fx = ((x - 0.5f) / 2f).coerceIn(0f, (cw - 1).toFloat()); val fy = ((y - 0.5f) / 2f).coerceIn(0f, (ch - 1).toFloat())
            val ix = fx.toInt(); val iy = fy.toInt(); val ax = fx - ix; val ay = fy - iy
            val ix1 = min(ix + 1, cw - 1); val iy1 = min(iy + 1, ch - 1)
            fun s(a: FloatArray) = (a[iy * cw + ix] * (1 - ax) + a[iy * cw + ix1] * ax) * (1 - ay) + (a[iy1 * cw + ix] * (1 - ax) + a[iy1 * cw + ix1] * ax) * ay
            val k = 1f - wt[i]
            r[i] = r[i] * wt[i] + s(cr) * k; g[i] = g[i] * wt[i] + s(cg) * k; b[i] = b[i] * wt[i] + s(cb) * k
            wt[i] = 1f
        }
    }

    /** Làm mờ hộp chỉ trên điểm không thuộc mặt nạ (để tính vân nền). */
    private fun boxBlur(src: IntArray, mask: BooleanArray, w: Int, h: Int, rad: Int): IntArray {
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var sr = 0; var sg = 0; var sb = 0; var c = 0
            for (yy in max(0, y - rad)..min(h - 1, y + rad)) for (xx in max(0, x - rad)..min(w - 1, x + rad)) {
                val i = yy * w + xx
                if (mask[i]) continue
                val p = src[i]; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF; c++
            }
            out[y * w + x] = if (c == 0) src[y * w + x] else (0xFF shl 24) or ((sr / c) shl 16) or ((sg / c) shl 8) or (sb / c)
        }
        return out
    }

    private fun dilate(mask: BooleanArray, w: Int, h: Int, rad: Int) {
        val tmp = mask.copyOf()
        // ngang
        for (y in 0 until h) { var last = -100000; for (x in 0 until w) { if (mask[y * w + x]) last = x; if (x - last <= rad) tmp[y * w + x] = true }
            last = 100000; for (x in w - 1 downTo 0) { if (mask[y * w + x]) last = x; if (last - x <= rad) tmp[y * w + x] = true } }
        // dọc
        for (x in 0 until w) { var last = -100000; for (y in 0 until h) { if (tmp[y * w + x]) last = y; if (y - last <= rad) mask[y * w + x] = true }
            last = 100000; for (y in h - 1 downTo 0) { if (tmp[y * w + x]) last = y; if (last - y <= rad) mask[y * w + x] = true } }
    }

    private fun clamp(v: Float) = v.roundToInt().coerceIn(0, 255)
    private fun luma(c: Int) = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000f
    private fun dist(a: Int, b: Int) =
        (abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) + abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) + abs((a and 0xFF) - (b and 0xFF))).toFloat()
}
