package com.vigo.docs.core.designsystem

import android.text.format.DateUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.vigo.docs.domain.model.DocCategory
import java.util.Locale

fun DocCategory.color(): Color = when (this) {
    DocCategory.PDF -> VigoColors.Pdf
    DocCategory.DOCUMENT -> VigoColors.Document
    DocCategory.SHEET -> VigoColors.Sheet
    DocCategory.SLIDE -> VigoColors.Slide
    DocCategory.IMAGE -> VigoColors.Image
    DocCategory.OTHER -> VigoColors.Other
}

fun DocCategory.icon(): ImageVector = when (this) {
    DocCategory.PDF -> Icons.Outlined.PictureAsPdf
    DocCategory.DOCUMENT -> Icons.Outlined.Description
    DocCategory.SHEET -> Icons.Outlined.GridOn
    DocCategory.SLIDE -> Icons.Outlined.Slideshow
    DocCategory.IMAGE -> Icons.Outlined.Image
    DocCategory.OTHER -> Icons.Outlined.InsertDriveFile
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> String.format(Locale.getDefault(), "%.2f GB", gb)
        mb >= 1 -> String.format(Locale.getDefault(), "%.1f MB", mb)
        kb >= 1 -> String.format(Locale.getDefault(), "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun relativeTime(millis: Long): String =
    DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()

fun dateTime(millis: Long): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(millis))
