package com.vigo.docs.core.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Mở / chia sẻ tài liệu sang ứng dụng khác, luôn chỉ cấp quyền đọc. */
object ExternalActions {

    fun fileProviderAuthority(context: Context) = "${context.packageName}.fileprovider"

    /** URI có thể cấp cho ứng dụng khác (tệp nội bộ đi qua FileProvider). */
    fun shareableUri(context: Context, uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == "file") {
            FileProvider.getUriForFile(context, fileProviderAuthority(context), File(requireNotNull(uri.path)))
        } else uri
    }

    /** @return false nếu không có ứng dụng nào mở được. */
    fun openWith(context: Context, uriString: String, mime: String?): Boolean {
        val uri = shareableUri(context, uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    fun share(context: Context, items: List<Pair<String, String?>>) {
        if (items.isEmpty()) return
        val uris = items.map { shareableUri(context, it.first) }
        val mimes = items.mapNotNull { it.second }.distinct()
        val mime = if (mimes.size == 1) mimes.first() else "*/*"
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }.apply {
            type = mime
            clipData = ClipData.newRawUri(null, uris.first()).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }
}
