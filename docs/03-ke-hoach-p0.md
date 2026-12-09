# 03 — Kế hoạch P0 (Nền tảng ứng dụng) & lộ trình

> Trạng thái: **CHỜ PHÊ DUYỆT** · Phiên bản 0.1 · 09/12/2026

## 1. Mục tiêu P0

Một ứng dụng cài được, mở được tài liệu thật từ điện thoại, đọc PDF mượt, quản lý tài liệu, có nền móng kiến trúc để P1 (OCR Studio) cắm vào ngay.

**Ngoài phạm vi P0:** OCR, quét, AI, chỉnh sửa, chuyển đổi. Các lối tắt này trên Trang chủ hiển thị nhãn **"Sắp có"**, bấm vào ra màn hình giải thích — không giả lập kết quả.

## 2. Danh sách công việc

| # | Hạng mục | Chi tiết | Tiêu chí hoàn thành |
|---|---|---|---|
| 1 | Khởi tạo dự án | Gradle multi-module, version catalog, convention plugins, Hilt, Compose, Material 3, ktlint/detekt | `./gradlew build` xanh |
| 2 | CI/CD | GitHub Actions: lint, unit test, build APK debug + release (ký nếu có secret), upload artifact | Tải APK được từ tab Actions |
| 3 | Design system | Theme VIGO (sáng/tối), màu, typography, shape, icon set đồng nhất, component: DocCard, ToolTile, FormatBadge, EmptyState, ProgressSheet | Màn hình mẫu đúng hướng "premium, tối giản" |
| 4 | Splash + Onboarding | Android SplashScreen API; 3 trang giới thiệu (Mở · Quét & OCR · Quyền riêng tư), chỉ hiện lần đầu | Không hiện lại sau lần đầu |
| 5 | Trang chủ | Ô tìm kiếm; lưới lối tắt: Mở tài liệu ✅, Quét · OCR ảnh · Sửa PDF · Chuyển đổi · Hỏi AI (Sắp có); "Gần đây" | Nút "Mở tài liệu" mở SAF thật |
| 6 | Mở tệp | SAF nhiều MIME, persistable permission, intent-filter "Mở bằng VIGO Docs" + "Chia sẻ tới VIGO Docs" | Mở được từ app Files, Zalo, Gmail |
| 7 | Nhận diện định dạng | Magic bytes + phân biệt OOXML/ODF/EPUB; bảng năng lực | Unit test đúng 100% bộ tệp mẫu (≥ 25 tệp) |
| 8 | PDF Viewer | Cuộn dọc liên tục, zoom pinch + double-tap, render theo nhu cầu, thanh trang/kéo nhanh, chuyển trang, chế độ tối cho trang, nhớ vị trí đọc, tìm kiếm chữ (PDF có lớp chữ), PDF mật khẩu, banner "PDF scan — OCR sẽ có ở bản sau" | Mở PDF 300 trang không tràn RAM; cuộn không giật trên máy tầm trung |
| 9 | Viewer cơ bản khác | Ảnh (JPG/PNG/WEBP/BMP/HEIC nếu máy hỗ trợ) có zoom; TXT/CSV xem dạng văn bản/bảng đơn giản | Mở đúng, tiếng Việt không lỗi mã hóa |
| 10 | Định dạng chưa hỗ trợ | DOCX/XLSX/PPTX/ODF/EPUB/RTF: màn hình thông tin tệp + "Mở bằng ứng dụng khác" + "Chia sẻ" | Không có nút "Sửa" |
| 11 | File Manager | Mục: Gần đây · Tất cả · PDF · Word · Excel · PowerPoint · Hình ảnh · Yêu thích · Thùng rác (các mục Đã quét/Đã sửa/Đã xuất hiện khi có dữ liệu ở P1+). Tìm kiếm, lọc, sắp xếp tên/ngày/dung lượng, đổi tên hiển thị, yêu thích, chọn nhiều, chia sẻ, xóa khỏi thư viện / thùng rác 30 ngày | Mọi nút đều chạy thật |
| 12 | Thumbnail | Render trang 1 PDF / thu nhỏ ảnh, cache đĩa | Danh sách cuộn mượt |
| 13 | Lịch sử xử lý | Ghi mở/đổi tên/xóa; màn hình xem lịch sử | Có dữ liệu thật |
| 14 | Cài đặt | Giao diện sáng/tối/hệ thống, ngôn ngữ, xóa bộ nhớ đệm, xóa lịch sử, giới thiệu & giấy phép mã nguồn mở, chính sách quyền riêng tư | |
| 15 | Kiểm thử & sửa lỗi | Unit + instrumented test; thử trên ≥ 3 máy (yếu/tầm trung/mạnh) | Báo cáo P0 |

**Lưu ý về đổi tên/xóa:** với tệp mở qua SAF, P0 đổi **tên hiển thị trong thư viện** và **xóa khỏi thư viện**. Đổi tên/xóa tệp thật chỉ làm khi nhà cung cấp tài liệu cho phép (`DocumentsContract`), có hộp xác nhận — tránh làm mất dữ liệu người dùng.

## 3. Màn hình P0 (hướng thiết kế)

- Nền trắng / xám rất nhạt, 1 màu nhấn VIGO, thẻ bo góc 16dp, bóng rất nhẹ, icon nét (outline) cùng một bộ.
- Màu định dạng chỉ dùng ở **badge nhỏ** (PDF đỏ, Word xanh dương, Excel xanh lá, PPT cam) — tránh cảm giác "app quản lý tệp" sặc sỡ.
- Thanh điều hướng dưới: Trang chủ · Tài liệu · (nút + giữa: Mở/Quét) · Công cụ · Cài đặt.
- Viewer: toàn màn hình, thanh trên/dưới tự ẩn khi cuộn, chạm để hiện.

Mockup chi tiết sẽ gửi kèm khi bắt đầu làm P0 để anh duyệt trước khi lập trình giao diện.

## 4. Kiểm thử P0

| Nhóm | Ca kiểm thử |
|---|---|
| PDF | Có lớp chữ · scan · hỗn hợp · 1 trang · 300+ trang · > 50 MB · có mật khẩu (đúng/sai) · hỏng/cắt cụt · trang khổ ngang · tiếng Việt Unicode & TCVN3 |
| Định dạng | Mỗi định dạng trong mục 3 PRD ít nhất 1 tệp thật; tệp đổi đuôi sai |
| Nguồn mở | Files, Google Drive (qua SAF), Zalo/Gmail chia sẻ, thẻ nhớ |
| Hệ thống | Xoay màn hình, app xuống nền rồi quay lại, thu hồi quyền URI, hết dung lượng, chế độ tối |
| Hiệu năng | Thời gian khởi động lạnh, thời gian mở PDF, RAM khi cuộn 300 trang (Android Studio Profiler) — ghi số đo thật, không cam kết FPS khi chưa đo |

## 5. Bàn giao P0

- Mã nguồn trên `main` của repo này
- APK debug + release trong GitHub Actions artifacts / Releases
- `docs/bao-cao-p0.md`: đã xong · chưa xong · lỗi phát hiện · lỗi đã sửa · hướng dẫn chạy · hướng dẫn kiểm thử · số đo hiệu năng

## 6. Lộ trình tổng (sau P0)

| Giai đoạn | Trọng tâm | Phụ thuộc quyết định |
|---|---|---|
| **P1 — OCR Studio** | Quét (ML Kit Document Scanner), OCR Việt/Anh (ML Kit + Tesseract), OCR PDF scan, giao diện chia đôi + highlight vùng, sửa trực tiếp, undo/redo, từ nghi ngờ tô vàng, 3 chế độ xuất, xuất TXT/DOCX/PDF có lớp chữ, bảng có viền → XLSX/DOCX, benchmark CER tiếng Việt | — |
| **P2 — PDF & Convert Studio** | Annotation, chữ ký, thêm chữ/ảnh, quản lý trang, tách/gộp/nén, mật khẩu, watermark, ảnh↔PDF, PDF→DOCX/XLSX, chuyển đổi hàng loạt | Đánh giá `androidx.pdf` stable |
| **P3 — AI Assistant** | Máy chủ gateway, màn hình đồng ý, tóm tắt (có dẫn trang), hỏi đáp, dịch, viết lại, trích xuất, so sánh 2 tài liệu; mọi thay đổi có xem trước & xác nhận | Chọn nhà cung cấp AI, hạ tầng máy chủ, ngân sách |
| **P4 — Office & nâng cao** | Editor Office theo phương án đã chọn, OCR bảng nâng cao, đồng bộ đám mây, tài khoản & gói | **Quyết định R1 (Office engine)** |
