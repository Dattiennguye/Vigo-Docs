package com.vigo.docs.data.repo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.vigo.docs.core.common.IoDispatcher
import com.vigo.docs.core.common.SafeLog
import com.vigo.docs.data.db.DocumentDao
import com.vigo.docs.data.db.DocumentEntity
import com.vigo.docs.domain.model.DocCategory
import com.vigo.docs.domain.model.DocFormat
import com.vigo.docs.domain.model.DocSource
import com.vigo.docs.domain.model.Document
import com.vigo.docs.domain.model.HistoryAction
import com.vigo.docs.domain.model.ImportResult
import com.vigo.docs.domain.model.LibraryFilter
import com.vigo.docs.domain.model.LibraryQuery
import com.vigo.docs.domain.model.PdfKind
import com.vigo.docs.domain.model.SortOrder
import com.vigo.docs.domain.model.ViewerKind
import com.vigo.docs.domain.repository.DocumentRepository
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.util.TextFold
import com.vigo.docs.services.pdf.PdfContentKind
import com.vigo.docs.services.pdf.PdfService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DocumentDao,
    private val history: HistoryRepository,
    private val pdf: PdfService,
    @IoDispatcher private val io: CoroutineDispatcher,
) : DocumentRepository {

    private val resolver = context.contentResolver
    private val probe = FileProbe(resolver)
    private val thumbDir get() = File(context.filesDir, "thumbs").apply { mkdirs() }
    private val libraryDir get() = File(context.filesDir, "library").apply { mkdirs() }
    private val collator: Collator = Collator.getInstance(Locale("vi", "VN"))

    override fun observeLibrary(query: LibraryQuery): Flow<List<Document>> =
        dao.observeAll().map { all -> applyQuery(all.map { it.toDomain() }, query) }

    override fun observeRecent(limit: Int): Flow<List<Document>> =
        dao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeDocument(id: Long): Flow<Document?> = dao.observe(id).map { it?.toDomain() }

    override suspend fun getDocument(id: Long): Document? = dao.get(id)?.toDomain()

    private fun applyQuery(all: List<Document>, q: LibraryQuery): List<Document> {
        val filtered = all.filter { d ->
            val inTrash = d.isInTrash
            val matchesFilter = when (q.filter) {
                LibraryFilter.TRASH -> inTrash
                LibraryFilter.ALL, LibraryFilter.RECENT -> !inTrash
                LibraryFilter.PDF -> !inTrash && d.format.category == DocCategory.PDF
                LibraryFilter.DOCUMENT -> !inTrash && d.format.category == DocCategory.DOCUMENT
                LibraryFilter.SHEET -> !inTrash && d.format.category == DocCategory.SHEET
                LibraryFilter.SLIDE -> !inTrash && d.format.category == DocCategory.SLIDE
                LibraryFilter.IMAGE -> !inTrash && d.format.category == DocCategory.IMAGE
                LibraryFilter.SCANNED -> !inTrash && d.source == DocSource.SCANNED
                LibraryFilter.EXPORTED -> !inTrash && d.source == DocSource.EXPORTED
                LibraryFilter.EDITED -> !inTrash && d.source == DocSource.EDITED
                LibraryFilter.FAVORITE -> !inTrash && d.isFavorite
            }
            matchesFilter && TextFold.matches(d.name, q.search)
        }
        val sort = if (q.filter == LibraryFilter.RECENT) SortOrder.RECENT_OPENED else q.sort
        val sorted = when (sort) {
            SortOrder.RECENT_OPENED -> filtered.sortedByDescending { it.lastOpenedAt }
            SortOrder.NAME -> filtered.sortedWith { a, b -> collator.compare(a.name, b.name) }
            SortOrder.DATE_ADDED -> filtered.sortedByDescending { it.createdAt }
            SortOrder.SIZE -> filtered.sortedByDescending { it.fileSize }
        }
        return if (q.filter == LibraryFilter.RECENT) sorted.take(50) else sorted
    }

    override suspend fun importUris(uris: List<String>): ImportResult = withContext(io) {
        val ids = mutableListOf<Long>()
        var failures = 0
        for (u in uris) {
            try {
                ids += importOne(Uri.parse(u))
            } catch (e: Exception) {
                failures++
                SafeLog.w("import failed", e)
            }
        }
        ImportResult(ids, failures)
    }

    private suspend fun importOne(input: Uri): Long {
        val now = System.currentTimeMillis()
        val meta = probe.meta(input)
        var stored = input
        var source = DocSource.IMPORTED

        if (input.scheme == "content") {
            val persisted = try {
                resolver.takePersistableUriPermission(input, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            } catch (e: SecurityException) {
                false
            }
            if (!persisted) {
                // Tệp chia sẻ từ app khác thường chỉ có quyền tạm thời → lưu bản sao riêng để mở lại được.
                dao.findSharedCopy(meta.name, meta.size)?.let { existing ->
                    dao.markOpened(existing.id, now)
                    return existing.id
                }
                stored = copyToLibrary(input, meta.name)
                source = DocSource.SHARED_COPY
            }
        }

        dao.findByUri(stored.toString())?.let { existing ->
            dao.markOpened(existing.id, now)
            return existing.id
        }

        return insertNew(stored, meta, source, now)
    }

    override suspend fun registerOwnFile(uri: String, source: DocSource, displayName: String?): Long = withContext(io) {
        val u = Uri.parse(uri)
        val now = System.currentTimeMillis()
        if (u.scheme == "content") {
            runCatching { resolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        dao.findByUri(uri)?.let { dao.markOpened(it.id, now); return@withContext it.id }
        val meta = probe.meta(u).let { if (displayName != null) it.copy(name = displayName) else it }
        val id = insertNew(u, meta, source, now)
        id
    }

    private suspend fun insertNew(stored: Uri, meta: FileMeta, source: DocSource, now: Long): Long {
        val format = probe.detect(stored, meta)
        val size = if (meta.size >= 0) meta.size else (if (stored.scheme == "file") File(stored.path!!).length() else 0L)
        val id = dao.insert(
            DocumentEntity(
                name = meta.name,
                originalName = meta.name,
                uri = stored.toString(),
                mimeType = meta.mime ?: format.defaultMime,
                format = format.name,
                fileSize = size,
                pageCount = if (format == DocFormat.PDF) 0 else 1,
                pdfKind = PdfKind.UNKNOWN.name,
                source = source.name,
                createdAt = now,
                updatedAt = now,
                lastOpenedAt = now,
            )
        )
        history.log(id, meta.name, HistoryAction.IMPORT)

        if (format == DocFormat.PDF) {
            runCatching {
                val info = pdf.inspect(stored.toString(), size)
                val kind = when {
                    info.encrypted -> PdfKind.ENCRYPTED
                    info.kind == PdfContentKind.TEXT -> PdfKind.TEXT
                    info.kind == PdfContentKind.SCANNED -> PdfKind.SCANNED
                    info.kind == PdfContentKind.MIXED -> PdfKind.MIXED
                    else -> PdfKind.UNKNOWN
                }
                dao.updatePdfInfo(id, info.pageCount, kind.name, System.currentTimeMillis())
            }.onFailure { SafeLog.w("pdf inspect failed", it) }
        }
        generateThumbnail(id, stored, format)
        return id
    }

    private fun copyToLibrary(uri: Uri, name: String): Uri {
        val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120)
        val target = File(libraryDir, "${UUID.randomUUID().toString().take(8)}_$safe")
        resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { input.copyTo(it) }
        } ?: error("cannot read")
        return Uri.fromFile(target)
    }

    private suspend fun generateThumbnail(id: Long, uri: Uri, format: DocFormat) {
        val rendered: Bitmap? = try {
            when {
                format == DocFormat.PDF -> pdf.renderThumbnail(uri.toString(), THUMB_WIDTH)
                format.viewer == ViewerKind.IMAGE -> decodeImageThumb(uri)
                else -> null
            }
        } catch (e: Throwable) {
            SafeLog.w("thumbnail failed", e); null
        }
        val bmp = rendered ?: return
        val out = File(thumbDir, "$id.jpg")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        bmp.recycle()
        dao.updateThumbnail(id, out.absolutePath)
    }

    private fun decodeImageThumb(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val scale = THUMB_WIDTH.toFloat() / w
                if (scale < 1f) decoder.setTargetSize(THUMB_WIDTH, (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= THUMB_WIDTH) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    override suspend fun markOpened(id: Long) = withContext(io) {
        dao.markOpened(id, System.currentTimeMillis())
        dao.get(id)?.let { history.log(id, it.name, HistoryAction.OPEN) }
        Unit
    }

    override suspend fun updateLastPage(id: Long, page: Int) = withContext(io) { dao.updateLastPage(id, page) }

    override suspend fun updatePdfInfo(id: Long, pageCount: Int, kind: PdfKind) = withContext(io) {
        dao.updatePdfInfo(id, pageCount, kind.name, System.currentTimeMillis())
    }

    override suspend fun rename(id: Long, newName: String) = withContext(io) {
        val clean = newName.trim()
        if (clean.isEmpty()) return@withContext
        dao.rename(id, clean, System.currentTimeMillis())
        history.log(id, clean, HistoryAction.RENAME)
    }

    override suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean) = withContext(io) {
        dao.setFavorite(ids, favorite)
        dao.getAll(ids).forEach {
            history.log(it.id, it.name, if (favorite) HistoryAction.FAVORITE else HistoryAction.UNFAVORITE)
        }
    }

    override suspend fun moveToTrash(ids: Collection<Long>) = withContext(io) {
        dao.setDeleted(ids, System.currentTimeMillis())
        dao.getAll(ids).forEach { history.log(it.id, it.name, HistoryAction.TRASH) }
    }

    override suspend fun restore(ids: Collection<Long>) = withContext(io) {
        dao.setDeleted(ids, null)
        dao.getAll(ids).forEach { history.log(it.id, it.name, HistoryAction.RESTORE) }
    }

    override suspend fun removePermanently(ids: Collection<Long>) = withContext(io) {
        val items = dao.getAll(ids)
        items.forEach { e ->
            e.thumbnailPath?.let { File(it).delete() }
            val uri = Uri.parse(e.uri)
            if (uri.scheme == "file") {
                // Chỉ xóa tệp nằm trong bộ nhớ riêng của VIGO Docs (bản sao, bản quét, tệp xuất),
                // không bao giờ xóa tệp gốc của người dùng.
                val f = File(uri.path!!)
                if (f.canonicalPath.startsWith(context.filesDir.canonicalPath)) f.delete()
            } else if (uri.scheme == "content") {
                runCatching { resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            history.log(null, e.name, HistoryAction.REMOVE)
        }
        dao.delete(ids)
    }

    override suspend fun purgeTrash(olderThanMillis: Long) = withContext(io) {
        val old = dao.trashedBefore(System.currentTimeMillis() - olderThanMillis)
        if (old.isNotEmpty()) removePermanently(old.map { it.id })
    }

    companion object {
        private const val THUMB_WIDTH = 320
    }
}
