# 02 — Kiến trúc tổng thể

> Trạng thái: **CHỜ PHÊ DUYỆT** · Phiên bản 0.1 · 09/12/2026

## 1. Nguyên tắc

1. **Không bao giờ ghi đè tệp gốc.** Mọi kết quả (OCR, chỉnh sửa, chuyển đổi) lưu riêng; xuất ra tệp mới.
2. **Offline trước.** Mọi thứ gửi lên mạng phải qua màn hình đồng ý rõ ràng.
3. **Xử lý tách khỏi giao diện.** Engine OCR/PDF/chuyển đổi nằm trong module `services_*`, không phụ thuộc Compose, chạy được trong WorkManager.
4. **Không có nút giả.** Tính năng chưa làm → ẩn hoặc gắn nhãn "Sắp có", không trả dữ liệu giả.
5. **Mỗi engine đứng sau một interface** để đổi được (ML Kit ↔ Tesseract ↔ Cloud; Claude ↔ Gemini…).

## 2. Sơ đồ lớp

```
┌───────────────────────────── app ─────────────────────────────┐
│ MainActivity (1 Activity) · NavHost · Hilt entry · intent-filter │
└──────────────┬────────────────────────────────────────────────┘
               │
┌──────────── feature_* (UI: Compose + ViewModel) ──────────────┐
│ home · file_manager · document_viewer · pdf · ocr · scanner   │
│ ai · office · converter · settings                            │
└──────────────┬────────────────────────────────────────────────┘
               │ gọi UseCase
┌──────────── domain (Kotlin thuần) ────────────────────────────┐
│ Model: Document, OcrDocument, OcrBlock, ConversionTask, AiTask │
│ UseCase: OpenDocument, DetectFormat, RunOcr, ExportDocument…  │
│ Interface: DocumentRepository, OcrEngine, PdfEngine, AiProvider│
└──────────────┬────────────────────────────────────────────────┘
               │ triển khai
┌──── data ─────────────┐   ┌──────── services_* ───────────────┐
│ Room · DataStore · SAF │   │ services_pdf   (PdfRenderer, PdfBox)│
│ Repository impl        │   │ services_ocr   (ML Kit, Tesseract) │
│ Worker (WorkManager)   │   │ services_conversion (DOCX/XLSX/…)  │
└────────────────────────┘   │ services_ai    (HTTP → VIGO gateway)│
                             └────────────────────────────────────┘
core: core_common (Result, dispatcher, logger không ghi nội dung tài liệu)
      core_designsystem (theme VIGO, component dùng chung, icon)
      core_ui (state mẫu: loading/empty/error)
```

Phụ thuộc chỉ đi một chiều: `feature → domain ← data/services`. `feature` không gọi trực tiếp `services`.

## 3. Module Gradle

| Module | Loại | Có ở P0 |
|---|---|---|
| `:app` | Android app | ✅ |
| `:core:common`, `:core:designsystem`, `:core:ui` | Android lib | ✅ |
| `:domain` | Kotlin/JVM | ✅ |
| `:data` | Android lib | ✅ |
| `:feature:home`, `:feature:file_manager`, `:feature:document_viewer`, `:feature:settings` | Android lib | ✅ |
| `:services:pdf` | Android lib | ✅ |
| `:feature:ocr`, `:feature:scanner`, `:services:ocr`, `:services:conversion` | | P1 |
| `:feature:pdf`, `:feature:converter` | | P2 |
| `:feature:ai`, `:services:ai` | | P3 |
| `:feature:office` | | P4 |

Dùng **convention plugins** (`build-logic/`) và **version catalog** (`gradle/libs.versions.toml`) để các module cấu hình giống nhau.

## 4. Mở tệp & nhận diện định dạng

1. Nguồn vào: SAF `OpenDocument` (nhiều MIME), intent `ACTION_VIEW`/`ACTION_SEND` từ app khác, tệp do VIGO tạo.
2. `takePersistableUriPermission` để mở lại từ "Gần đây" mà **không cần quyền đọc toàn bộ bộ nhớ**.
3. `DetectFormatUseCase`: đọc **magic bytes** (không tin mỗi đuôi tệp):
   - `%PDF-` → PDF · `PK\x03\x04` → mở `[Content_Types].xml` để phân biệt DOCX/XLSX/PPTX/ODT/ODS/ODP/EPUB · `D0 CF 11 E0` → DOC/XLS/PPT cũ · `FF D8 FF` JPEG · `89 50 4E 47` PNG · `RIFF…WEBP` · `II*`/`MM*` TIFF · `BM` BMP · `ftypheic` HEIC · còn lại thử UTF-8 → TXT/CSV/HTML/RTF.
4. Bảng năng lực (`FormatCapability`) quyết định nút nào hiện: `VIEW`, `EDIT`, `OCR`, `CONVERT`, `OPEN_EXTERNAL`. Ví dụ P0: PDF = VIEW; DOCX = OPEN_EXTERNAL ("Mở bằng ứng dụng khác") — **không hiện "Sửa"**.

## 5. PDF: phân loại & render

- `PdfInspector` (PdfBox) đọc từng trang: có text operator không, tỉ lệ diện tích ảnh → `TEXT`, `SCANNED`, `MIXED`. Chỉ lấy mẫu tối đa N trang đầu để nhanh.
- `PageRenderer` (PdfRenderer): render **từng trang khi hiển thị**, kích thước theo zoom, cache bitmap LRU giới hạn ~1/8 RAM ứng dụng, tái dùng bitmap. PdfRenderer chỉ cho mở 1 trang mỗi lúc → bọc trong 1 luồng tuần tự (Mutex) để không crash.
- Phóng to sắc nét: khi zoom > 2× render lại vùng nhìn thấy (tile).
- PDF có mật khẩu: hỏi mật khẩu, mở bằng PdfBox giải mã ra tệp tạm trong bộ nhớ riêng của app, xóa khi đóng.

## 6. Pipeline OCR (P1, thiết kế sẵn từ bây giờ)

```
Input → DetectFormat → (PDF: Inspect → Render trang SCANNED ở 300 DPI)
      → Tiền xử lý (xoay theo EXIF, khử nghiêng, cân bằng sáng, nhị phân hóa tùy chế độ)
      → OcrEngine.recognize(page) → blocks/lines/words + bbox + confidence
      → LayoutAnalyzer: thứ tự đọc, cột, tiêu đề (theo cỡ dòng), đoạn, header/footer, bảng (OpenCV)
      → OcrDocument (mô hình trung gian) → lưu Room + JSON
      → OCR Studio (sửa) → Exporter: TXT · DOCX · PDF có lớp chữ · XLSX (bảng)
```

Mỗi bước là một `suspend` function thuần; cả chuỗi chạy trong `OcrWorker` (WorkManager, foreground notification, % tiến trình, hủy được, tiếp tục sau khi app xuống nền).

### Mô hình tài liệu trung gian (VIGO Document Model)

```kotlin
OcrDocument(id, documentId, languages, pages: List<OcrPage>, createdAt, engine)
OcrPage(number, width, height, imageRef, blocks: List<OcrBlock>, readingOrder: List<String>)
OcrBlock(id, type: PARAGRAPH|HEADING|LIST|TABLE|IMAGE|HEADER|FOOTER|PAGE_NUMBER,
         bbox, lines: List<OcrLine>, table: OcrTable?, style: TextStyle, confidence)
OcrLine(bbox, words: List<OcrWord>)
OcrWord(text, bbox, confidence, style)          // từ confidence thấp → tô vàng
OcrTable(rows, cols, cells: List<OcrCell>)       // OcrCell(row, col, rowSpan, colSpan, blocks)
TextStyle(fontSizePt, bold, italic, colorArgb?, align)  // ước lượng
```

Lưu dưới dạng JSON có version (`schemaVersion`) trong thư mục riêng của app; Room chỉ giữ chỉ mục và metadata. Sửa trong OCR Studio = ghi bản sửa đổi (lịch sử undo/redo), không đụng ảnh gốc.

## 7. Dữ liệu (Room)

Theo mục 17 PRD, bổ sung vài trường cần thiết:

| Bảng | Trường chính (bổ sung so với PRD in đậm) |
|---|---|
| `documents` | id, name, originalUri, mimeType, **detectedFormat**, fileSize, pageCount, **pdfKind**, createdAt, updatedAt, **lastOpenedAt**, **isFavorite**, **source** (IMPORTED/SCANNED/EXPORTED), processingStatus, thumbnailUri, **deletedAt** (thùng rác) |
| `ocr_documents` | id, documentId, language, modelPath (JSON), confidence, engine, createdAt, **updatedAt** |
| `conversion_tasks` | như PRD + **workId** |
| `ai_tasks` | như PRD + **provider**, **costEstimate** |
| `history` | id, documentId, action, createdAt (Lịch sử xử lý) |

`UserSettings` → DataStore (Proto hoặc Preferences).

## 8. Bảo mật & quyền riêng tư (áp dụng từ P0)

- Không xin `MANAGE_EXTERNAL_STORAGE`, không `READ_EXTERNAL_STORAGE` rộng; chỉ SAF + quyền theo URI.
- P0 **không có quyền INTERNET** trong manifest. Thêm từ P3 cùng màn hình đồng ý.
- Logger chặn ghi nội dung tài liệu (chỉ ghi id, kích thước, mã lỗi).
- Tệp tạm trong `cacheDir`, xóa khi đóng tài liệu; nút "Xóa dữ liệu xử lý" trong Cài đặt.
- `android:allowBackup="false"` cho dữ liệu OCR; backup rules loại trừ thư mục tài liệu.
- Release build: R8 + ký bằng keystore lưu trong GitHub Secrets.

## 9. Kiểm thử

- Unit test: `domain`, `DetectFormat` (bộ tệp mẫu thật ở `testdata/`), `PdfInspector`.
- Instrumented test: mở PDF 1 trang / 300 trang / có mật khẩu / hỏng.
- Từ P1: bộ benchmark OCR tiếng Việt + script tính CER, chạy được trên CI.
- CI GitHub Actions: lint + unit test + build APK mỗi lần push; upload APK làm artifact.
