package com.vigo.docs.domain.util

import java.text.Normalizer

/** Chuẩn hóa để tìm kiếm tiếng Việt: chữ thường, bỏ dấu, đ → d. */
object TextFold {
    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            val base = when (c) {
                'đ', 'Đ' -> 'd'
                else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD).firstOrNull() ?: c
            }
            sb.append(base.lowercaseChar())
        }
        return sb.toString()
    }

    fun matches(text: String, query: String): Boolean {
        val q = fold(query.trim())
        return q.isEmpty() || fold(text).contains(q)
    }
}
