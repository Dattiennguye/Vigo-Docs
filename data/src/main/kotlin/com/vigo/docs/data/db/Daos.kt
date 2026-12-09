package com.vigo.docs.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE deleted_at IS NULL ORDER BY last_opened_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    fun observe(id: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id IN (:ids)")
    suspend fun getAll(ids: Collection<Long>): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE uri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE source = 'SHARED_COPY' AND original_name = :name AND file_size = :size LIMIT 1")
    suspend fun findSharedCopy(name: String, size: Long): DocumentEntity?

    @Insert
    suspend fun insert(entity: DocumentEntity): Long

    @Update
    suspend fun update(entity: DocumentEntity)

    @Query("UPDATE documents SET last_opened_at = :time, deleted_at = NULL WHERE id = :id")
    suspend fun markOpened(id: Long, time: Long)

    @Query("UPDATE documents SET last_page = :page WHERE id = :id")
    suspend fun updateLastPage(id: Long, page: Int)

    @Query("UPDATE documents SET page_count = :pageCount, pdf_kind = :kind, updated_at = :time WHERE id = :id")
    suspend fun updatePdfInfo(id: Long, pageCount: Int, kind: String, time: Long)

    @Query("UPDATE documents SET thumbnail_path = :path WHERE id = :id")
    suspend fun updateThumbnail(id: Long, path: String?)

    @Query("UPDATE documents SET name = :name, updated_at = :time WHERE id = :id")
    suspend fun rename(id: Long, name: String, time: Long)

    @Query("UPDATE documents SET is_favorite = :fav WHERE id IN (:ids)")
    suspend fun setFavorite(ids: Collection<Long>, fav: Boolean)

    @Query("UPDATE documents SET deleted_at = :time WHERE id IN (:ids)")
    suspend fun setDeleted(ids: Collection<Long>, time: Long?)

    @Query("SELECT * FROM documents WHERE deleted_at IS NOT NULL AND deleted_at < :before")
    suspend fun trashedBefore(before: Long): List<DocumentEntity>

    @Query("DELETE FROM documents WHERE id IN (:ids)")
    suspend fun delete(ids: Collection<Long>)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY created_at DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(entity: HistoryEntity)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY created_at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

@Dao
interface OcrResultDao {
    @Query("SELECT * FROM ocr_results ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<OcrResultEntity>>

    @Query("SELECT * FROM ocr_results WHERE id = :id")
    suspend fun get(id: Long): OcrResultEntity?

    @Insert
    suspend fun insert(e: OcrResultEntity): Long

    @Update
    suspend fun update(e: OcrResultEntity)

    @Query("DELETE FROM ocr_results WHERE id = :id")
    suspend fun delete(id: Long)
}
