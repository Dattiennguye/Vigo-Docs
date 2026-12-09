package com.vigo.docs.domain.model

/** Nhóm hiển thị trong thư viện. */
enum class DocCategory { PDF, DOCUMENT, SHEET, SLIDE, IMAGE, OTHER }

/** Cách ứng dụng có thể hiển thị một định dạng ở phiên bản hiện tại. */
enum class ViewerKind {
    PDF,
    IMAGE,
    TEXT,
    CSV,

    /** Word / Excel / PowerPoint (OOXML): trình xem & sửa nhẹ của VIGO Docs */
    OFFICE,

    /** Chưa hỗ trợ xem trong app: chỉ hiển thị thông tin + mở bằng ứng dụng khác. */
    EXTERNAL,
}

/**
 * Định dạng tệp được nhận diện bằng nội dung (magic bytes), không chỉ theo đuôi tệp.
 * [viewer] phản ánh đúng năng lực thật của bản hiện tại — không tuyên bố hỗ trợ khi chưa có.
 */
enum class DocFormat(
    val label: String,
    val category: DocCategory,
    val viewer: ViewerKind,
    val defaultMime: String,
) {
    PDF("PDF", DocCategory.PDF, ViewerKind.PDF, "application/pdf"),
    DOC("DOC", DocCategory.DOCUMENT, ViewerKind.EXTERNAL, "application/msword"),
    DOCX("DOCX", DocCategory.DOCUMENT, ViewerKind.OFFICE, "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    RTF("RTF", DocCategory.DOCUMENT, ViewerKind.EXTERNAL, "application/rtf"),
    ODT("ODT", DocCategory.DOCUMENT, ViewerKind.EXTERNAL, "application/vnd.oasis.opendocument.text"),
    TXT("TXT", DocCategory.DOCUMENT, ViewerKind.TEXT, "text/plain"),
    HTML("HTML", DocCategory.DOCUMENT, ViewerKind.EXTERNAL, "text/html"),
    EPUB("EPUB", DocCategory.DOCUMENT, ViewerKind.EXTERNAL, "application/epub+zip"),
    XLS("XLS", DocCategory.SHEET, ViewerKind.EXTERNAL, "application/vnd.ms-excel"),
    XLSX("XLSX", DocCategory.SHEET, ViewerKind.OFFICE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("CSV", DocCategory.SHEET, ViewerKind.OFFICE, "text/csv"),
    ODS("ODS", DocCategory.SHEET, ViewerKind.EXTERNAL, "application/vnd.oasis.opendocument.spreadsheet"),
    PPT("PPT", DocCategory.SLIDE, ViewerKind.EXTERNAL, "application/vnd.ms-powerpoint"),
    PPTX("PPTX", DocCategory.SLIDE, ViewerKind.OFFICE, "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
    ODP("ODP", DocCategory.SLIDE, ViewerKind.EXTERNAL, "application/vnd.oasis.opendocument.presentation"),
    JPEG("JPG", DocCategory.IMAGE, ViewerKind.IMAGE, "image/jpeg"),
    PNG("PNG", DocCategory.IMAGE, ViewerKind.IMAGE, "image/png"),
    WEBP("WEBP", DocCategory.IMAGE, ViewerKind.IMAGE, "image/webp"),
    GIF("GIF", DocCategory.IMAGE, ViewerKind.IMAGE, "image/gif"),
    BMP("BMP", DocCategory.IMAGE, ViewerKind.IMAGE, "image/bmp"),
    HEIC("HEIC", DocCategory.IMAGE, ViewerKind.IMAGE, "image/heic"),
    TIFF("TIFF", DocCategory.IMAGE, ViewerKind.EXTERNAL, "image/tiff"),
    UNKNOWN("?", DocCategory.OTHER, ViewerKind.EXTERNAL, "application/octet-stream"),
}

enum class PdfKind { UNKNOWN, TEXT, SCANNED, MIXED, ENCRYPTED }

enum class DocSource { IMPORTED, SHARED_COPY, SCANNED, EXPORTED, EDITED }
