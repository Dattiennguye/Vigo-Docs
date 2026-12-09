package com.vigo.docs.core.common

import android.util.Log

/**
 * Logger của VIGO Docs. Quy tắc: KHÔNG BAO GIỜ ghi nội dung tài liệu, tên tệp hay đường dẫn
 * của người dùng — chỉ ghi id, kích thước, loại lỗi.
 */
object SafeLog {
    private const val TAG = "VigoDocs"
    fun d(msg: String) = Log.d(TAG, msg)
    fun w(msg: String, t: Throwable? = null) = Log.w(TAG, msg + (t?.let { " (${it.javaClass.simpleName})" } ?: ""))
    fun e(msg: String, t: Throwable? = null) = Log.e(TAG, msg + (t?.let { " (${it.javaClass.simpleName})" } ?: ""))
}
