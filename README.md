# VIGO Docs

**All-in-One Document & AI Workspace** — ứng dụng Android đọc, quét, nhận dạng chữ (OCR), chỉnh sửa và chuyển đổi tài liệu. Phát triển bởi Vigo Software.

## Trạng thái

🟡 **Giai đoạn thiết kế — chờ phê duyệt.** Chưa có mã nguồn ứng dụng.

| Tài liệu | Nội dung |
|---|---|
| [`docs/00-prd.md`](docs/00-prd.md) | PRD + đặc tả kỹ thuật gốc |
| [`docs/01-kha-thi-va-cong-nghe.md`](docs/01-kha-thi-va-cong-nghe.md) | Phân tích khả thi, đánh giá thư viện & giấy phép, rủi ro |
| [`docs/02-kien-truc.md`](docs/02-kien-truc.md) | Kiến trúc, module, pipeline OCR, mô hình dữ liệu, bảo mật |
| [`docs/03-ke-hoach-p0.md`](docs/03-ke-hoach-p0.md) | Kế hoạch P0 chi tiết, kiểm thử, lộ trình P1–P4 |

## Lộ trình

- [ ] **P0** — Nền tảng: File Manager, mở tệp, nhận diện định dạng, PDF Viewer, lịch sử
- [ ] **P1** — OCR Studio: quét, OCR tiếng Việt/Anh, sửa trực tiếp, xuất TXT/DOCX/PDF
- [ ] **P2** — PDF Studio & Convert Studio
- [ ] **P3** — AI Assistant
- [ ] **P4** — Office Editor & tính năng nâng cao

## Công nghệ

Kotlin · Jetpack Compose · Material 3 · Clean Architecture (multi-module) · Hilt · Room · DataStore · WorkManager · PdfRenderer · PdfBox-Android · ML Kit · Tesseract4Android

Build APK tự động bằng GitHub Actions.
