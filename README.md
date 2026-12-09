# VIGO Docs

**All-in-One Document & AI Workspace** — ứng dụng Android đọc, quét, nhận dạng chữ (OCR), chỉnh sửa và chuyển đổi tài liệu. Phát triển bởi Vigo Software.

## Trạng thái

🟢 **P0, P1, P2, P4 đã build xong — đang chờ kiểm thử trên máy thật.** P3 (AI) chờ quyết định nhà cung cấp. Xem [`docs/bao-cao-p1-p4.md`](docs/bao-cao-p1-p4.md).

📦 APK mới nhất: [Releases → latest-debug](https://github.com/Dattiennguye/Vigo-Docs/releases/tag/latest-debug) — dùng tệp **`-release-arm64.apk`** (bản tối ưu, mượt nhất)

| Tài liệu | Nội dung |
|---|---|
| [`docs/00-prd.md`](docs/00-prd.md) | PRD + đặc tả kỹ thuật gốc |
| [`docs/01-kha-thi-va-cong-nghe.md`](docs/01-kha-thi-va-cong-nghe.md) | Phân tích khả thi, đánh giá thư viện & giấy phép, rủi ro |
| [`docs/02-kien-truc.md`](docs/02-kien-truc.md) | Kiến trúc, module, pipeline OCR, mô hình dữ liệu, bảo mật |
| [`docs/03-ke-hoach-p0.md`](docs/03-ke-hoach-p0.md) | Kế hoạch P0 chi tiết, kiểm thử, lộ trình P1–P4 |
| [`docs/bao-cao-p0.md`](docs/bao-cao-p0.md) | Báo cáo P0: đã xong, giới hạn, lỗi đã sửa, hướng dẫn kiểm thử |
| [`docs/bao-cao-p1-p4.md`](docs/bao-cao-p1-p4.md) | Báo cáo OCR Studio, PDF Studio, Convert Studio, Office |

## Lộ trình

- [x] **P0** — Nền tảng: File Manager, mở tệp, nhận diện định dạng, PDF Viewer, lịch sử
- [x] **P1** — OCR Studio: quét, OCR tiếng Việt/Anh, sửa trực tiếp, xuất TXT/DOCX/PDF
- [x] **P2** — PDF Studio & Convert Studio
- [ ] **P3** — AI Assistant (chờ quyết định nhà cung cấp & máy chủ)
- [x] **P4** — Office (xem & sửa nhẹ) · ☐ đồng bộ đám mây, tài khoản

## Công nghệ

Kotlin · Jetpack Compose · Material 3 · Clean Architecture (multi-module) · Hilt · Room · DataStore · kotlinx.serialization · PdfRenderer · PdfBox-Android · ML Kit (Text Recognition v2, Document Scanner)

Build APK tự động bằng GitHub Actions.

## Cấu trúc mã nguồn

```
app/                 MainActivity, điều hướng, nhận tệp từ app khác
core/common          Dispatcher, logger an toàn, mở/chia sẻ tệp
core/designsystem    Theme VIGO, component, chuỗi Việt/Anh
domain/              Model, interface repository, nhận diện định dạng (Kotlin thuần, có unit test)
data/                Room, DataStore, nhập tệp qua SAF, ảnh thu nhỏ
services/pdf         PdfRenderer + PdfBox: render, mật khẩu, lớp chữ, tìm kiếm
feature/home         Trang chủ, onboarding
feature/files        Thư viện tài liệu
feature/viewer       Trình xem PDF / ảnh / văn bản / CSV
feature/settings     Cài đặt, lịch sử, giấy phép, quyền riêng tư
feature/ocr          Quét tài liệu, OCR Studio, xuất kết quả
feature/pdf          PDF Studio (trang, chú thích & ký, bảo mật)
feature/convert      Convert Studio (chuyển đổi hàng loạt)
feature/office       Word / bảng tính / trình chiếu
services/ocr         ML Kit + xử lý ảnh (làm sạch nền)
services/conversion  Đọc/ghi DOCX-XLSX-PPTX, PDF có lớp chữ, PDF từ Office
```
