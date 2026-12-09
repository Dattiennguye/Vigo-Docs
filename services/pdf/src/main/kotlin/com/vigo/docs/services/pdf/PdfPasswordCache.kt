package com.vigo.docs.services.pdf

import java.util.concurrent.ConcurrentHashMap

/**
 * Mật khẩu PDF đã nhập đúng trong phiên làm việc hiện tại — CHỈ giữ trong RAM,
 * không ghi xuống bộ nhớ, mất khi đóng ứng dụng. Dùng để OCR / chuyển đổi PDF có mật khẩu
 * mà không hỏi lại người dùng.
 */
object PdfPasswordCache {
    private val map = ConcurrentHashMap<String, String>()
    fun put(uri: String, password: String) { map[uri] = password }
    fun get(uri: String): String? = map[uri]
}
