package com.vigo.docs.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "documents", indices = [Index(value = ["uri"], unique = true)])
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "original_name") val originalName: String,
    val uri: String,
    @ColumnInfo(name = "mime_type") val mimeType: String?,
    val format: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    @ColumnInfo(name = "pdf_kind") val pdfKind: String,
    val source: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long,
    @ColumnInfo(name = "last_page") val lastPage: Int = 0,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "document_id") val documentId: Long?,
    @ColumnInfo(name = "document_name") val documentName: String,
    val action: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Chỉ mục kết quả OCR. Nội dung đầy đủ lưu ở tệp JSON riêng ([jsonPath]), tách biệt tệp gốc. */
@Entity(tableName = "ocr_results")
data class OcrResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "source_document_id") val sourceDocumentId: Long?,
    @ColumnInfo(name = "json_path") val jsonPath: String,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    val confidence: Float,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
