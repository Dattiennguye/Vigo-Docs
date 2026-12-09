package com.vigo.docs.data.ocr

import android.content.Context
import com.vigo.docs.core.common.IoDispatcher
import com.vigo.docs.data.db.OcrResultDao
import com.vigo.docs.data.db.OcrResultEntity
import com.vigo.docs.domain.ocr.OcrDocument
import com.vigo.docs.domain.ocr.OcrRepository
import com.vigo.docs.domain.ocr.OcrSummary
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

internal val OcrJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** Thư mục chứa dữ liệu OCR, tách biệt hoàn toàn với tệp gốc của người dùng. */
internal fun ocrRoot(context: Context) = File(context.filesDir, "ocr").apply { mkdirs() }
internal fun ocrPagesDir(context: Context) = File(ocrRoot(context), "pages").apply { mkdirs() }

@Singleton
class OcrRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: OcrResultDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) : OcrRepository {

    override fun observeAll(): Flow<List<OcrSummary>> = dao.observeAll().map { list ->
        list.map { OcrSummary(it.id, it.title, it.pageCount, it.sourceDocumentId, it.confidence, it.thumbnailPath, it.updatedAt) }
    }

    override suspend fun load(id: Long): OcrDocument? = withContext(io) {
        val e = dao.get(id) ?: return@withContext null
        runCatching { OcrJson.decodeFromString(OcrDocument.serializer(), File(e.jsonPath).readText()) }
            .getOrNull()?.copy(id = id)
    }

    override suspend fun save(doc: OcrDocument): Long = withContext(io) {
        val now = System.currentTimeMillis()
        var id = doc.id
        if (id == 0L || dao.get(id) == null) {
            id = dao.insert(
                OcrResultEntity(
                    title = doc.title, sourceDocumentId = doc.sourceDocumentId, jsonPath = "",
                    pageCount = doc.pages.size, confidence = doc.averageConfidence,
                    thumbnailPath = doc.pages.firstOrNull()?.imagePath, createdAt = doc.createdAt, updatedAt = now,
                ),
            )
        }
        val file = File(ocrRoot(context), "$id.json")
        val saved = doc.copy(id = id, updatedAt = now)
        // ghi tệp tạm rồi đổi tên → không hỏng dữ liệu nếu app bị tắt giữa chừng
        val tmp = File(file.parentFile, "$id.json.tmp")
        tmp.writeText(OcrJson.encodeToString(OcrDocument.serializer(), saved))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        dao.update(
            OcrResultEntity(
                id = id, title = saved.title, sourceDocumentId = saved.sourceDocumentId, jsonPath = file.absolutePath,
                pageCount = saved.pages.size, confidence = saved.averageConfidence,
                thumbnailPath = saved.pages.firstOrNull()?.imagePath, createdAt = saved.createdAt, updatedAt = now,
            ),
        )
        // dọn ảnh trang không còn dùng (sau khi xóa trang)
        id
    }

    override suspend fun delete(id: Long) = withContext(io) {
        load(id)?.pages?.forEach { p ->
            File(p.imagePath).delete()
            p.cleanImagePath?.let { File(it).delete() }
        }
        File(ocrRoot(context), "$id.json").delete()
        dao.delete(id)
    }
}
