package com.vigo.docs.domain.repository

import com.vigo.docs.domain.model.AppSettings
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.HistoryEntry
import com.vigo.docs.domain.model.ImportResult
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.model.MotionPreference
import com.vigo.docs.domain.model.PdfKind
import com.vigo.docs.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {
    fun observeLibrary(query: LibraryQuery): Flow<List<Document>>
    fun observeRecent(limit: Int): Flow<List<Document>>
    fun observeDocument(id: Long): Flow<Document?>
    suspend fun getDocument(id: Long): Document?

    /** Nhập tài liệu từ URI (SAF / chia sẻ). Không bao giờ sửa tệp gốc. */
    suspend fun importUris(uris: List<String>): ImportResult

    /** Đăng ký tệp do chính VIGO Docs tạo ra (bản quét, tệp xuất, tệp chuyển đổi). */
    suspend fun registerOwnFile(uri: String, source: DocSource, displayName: String? = null): Long

    suspend fun markOpened(id: Long)
    suspend fun updateLastPage(id: Long, page: Int)
    suspend fun updatePdfInfo(id: Long, pageCount: Int, kind: PdfKind)
    suspend fun rename(id: Long, newName: String)
    suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean)
    suspend fun moveToTrash(ids: Collection<Long>)
    suspend fun restore(ids: Collection<Long>)

    /** Xóa khỏi thư viện VIGO Docs (không xóa tệp gốc của người dùng). */
    suspend fun removePermanently(ids: Collection<Long>)
    suspend fun purgeTrash(olderThanMillis: Long)
}

interface HistoryRepository {
    fun observe(limit: Int = 500): Flow<List<HistoryEntry>>
    suspend fun log(documentId: Long?, documentName: String, action: HistoryAction)
    suspend fun clear()
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setTheme(mode: ThemeMode)
    suspend fun setOnboardingDone(done: Boolean)
    suspend fun setPdfNightMode(enabled: Boolean)
    suspend fun setMotion(pref: MotionPreference)
}
