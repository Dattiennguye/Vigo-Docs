package com.vigo.docs.domain.model

/** Kiểu chữ dùng chung cho mọi nơi chỉnh chữ (OCR, Word, chú thích PDF). Cả ba đều có đủ dấu tiếng Việt. */
enum class TextFont(val docxName: String) {
    SANS("Arial"),
    SERIF("Times New Roman"),
    MONO("Courier New");

    companion object {
        /** Đoán kiểu chữ từ tên phông trong tệp Word. */
        fun fromName(name: String?): TextFont? {
            val n = name?.lowercase() ?: return null
            return when {
                "courier" in n || "mono" in n || "consolas" in n -> MONO
                "times" in n || "serif" in n && "sans" !in n || "georgia" in n || "cambria" in n || "garamond" in n -> SERIF
                else -> SANS
            }
        }
    }
}
