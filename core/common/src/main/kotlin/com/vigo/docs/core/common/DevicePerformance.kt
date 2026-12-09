package com.vigo.docs.core.common

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings

/** Ước lượng sức mạnh máy để điều chỉnh hiệu ứng và độ phân giải render. */
object DevicePerformance {

    /** Máy RAM thấp (Android Go) hoặc heap ứng dụng nhỏ → coi là máy yếu. */
    fun isLowEnd(context: Context): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        return am.isLowRamDevice || am.memoryClass <= 128
    }

    /** Người dùng tắt / giảm hoạt ảnh trong Cài đặt nhà phát triển hoặc Hỗ trợ tiếp cận. */
    fun systemAnimationsOff(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}
