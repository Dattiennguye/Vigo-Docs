package com.vigo.docs.domain.model

data class Document(
    val id: Long,
    val name: String,
    val originalName: String,
    val uri: String,
    val mimeType: String?,
    val format: DocFormat,
    val fileSize: Long,
    val pageCount: Int,
    val pdfKind: PdfKind,
    val source: DocSource,
    val createdAt: Long,
    val updatedAt: Long,
    val lastOpenedAt: Long,
    val lastPage: Int,
    val isFavorite: Boolean,
    val deletedAt: Long?,
    val thumbnailPath: String?,
) {
    val isInTrash: Boolean get() = deletedAt != null
}

enum class LibraryFilter { RECENT, ALL, PDF, DOCUMENT, SHEET, SLIDE, IMAGE, SCANNED, EDITED, EXPORTED, FAVORITE, TRASH }

enum class SortOrder { RECENT_OPENED, NAME, DATE_ADDED, SIZE }

data class LibraryQuery(
    val filter: LibraryFilter = LibraryFilter.ALL,
    val search: String = "",
    val sort: SortOrder = SortOrder.RECENT_OPENED,
)

enum class HistoryAction { IMPORT, OPEN, RENAME, FAVORITE, UNFAVORITE, TRASH, RESTORE, REMOVE, SCAN, OCR, EXPORT, CONVERT, PDF_EDIT, TRANSLATE }

data class HistoryEntry(
    val id: Long,
    val documentId: Long?,
    val documentName: String,
    val action: HistoryAction,
    val createdAt: Long,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** AUTO: tự giảm hiệu ứng trên máy yếu hoặc khi người dùng tắt hoạt ảnh trong cài đặt Android. */
enum class MotionPreference { AUTO, FULL, REDUCED }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val onboardingDone: Boolean = false,
    val pdfNightMode: Boolean = false,
    val motion: MotionPreference = MotionPreference.AUTO,
)

data class ImportResult(
    val documentIds: List<Long>,
    val failures: Int,
)
