# Báo cáo P0 — Nền tảng ứng dụng

> Phiên bản `0.1.0-p0` · 09/12/2026 · Trạng thái: **Đã build thành công, chờ kiểm thử trên máy thật**

## 1. Tải & cài đặt

- APK debug mới nhất (tự build sau mỗi lần cập nhật `main`): trang **Releases → `latest-debug`** của repo.
- Mọi bản build CI dùng chung một keystore debug, nên **cài đè lên bản cũ được**, không cần gỡ.
- Yêu cầu: Android 8.0 (API 26) trở lên.

## 2. Chức năng đã hoàn thành

| Hạng mục | Chi tiết |
|---|---|
| Khung dự án | 10 module Gradle (app, core ×2, domain, data, services/pdf, feature ×4), Kotlin 2.1, Compose + Material 3, Hilt, Room, DataStore |
| CI/CD | GitHub Actions: unit test → build → artifact + Release `latest-debug` |
| Splash + Onboarding | SplashScreen API, 3 trang giới thiệu, chỉ hiện lần đầu |
| Trang chủ | Tìm kiếm, 6 lối tắt (Mở tài liệu hoạt động; 5 tính năng còn lại gắn nhãn **Sắp có**, bấm vào hiện thông báo, không giả lập kết quả), danh sách Gần đây |
| Mở tệp | Trình chọn tệp hệ thống (SAF, nhiều tệp), giữ quyền đọc lâu dài; "Mở bằng VIGO Docs" và "Chia sẻ tới VIGO Docs" từ Zalo, Gmail, Files… Tệp chỉ có quyền tạm thời được lưu bản sao riêng trong app |
| Nhận diện định dạng | Theo nội dung (magic bytes + cấu trúc ZIP): PDF, DOC/DOCX, XLS/XLSX, PPT/PPTX, ODT/ODS/ODP, EPUB, RTF, TXT, CSV, HTML, JPG, PNG, WEBP, GIF, BMP, HEIC, TIFF. Đổi đuôi sai vẫn nhận đúng. **32 unit test** |
| Trình đọc PDF | Cuộn dọc liên tục, render từng trang theo nhu cầu, cache theo RAM, phóng to 2 ngón (1×–5×) và chạm đúp, thanh trượt chuyển trang, "Đi tới trang", nhớ trang đang đọc, chế độ đọc ban đêm, tự ẩn thanh công cụ |
| PDF nâng cao | Mở PDF có mật khẩu (không lưu mật khẩu); phân loại PDF chữ / scan / hỗn hợp; banner báo PDF scan; tìm kiếm trong lớp chữ **không phân biệt dấu** ("hop dong" → "hợp đồng"); sao chép chữ của trang |
| Trình xem khác | Ảnh (phóng to); TXT (tự nhận UTF-8 / UTF-16 / Windows-1258, giới hạn 2 MB); CSV dạng bảng (tự nhận dấu `,` `;` tab, 5.000 dòng) |
| Định dạng chưa hỗ trợ | Word/Excel/PowerPoint/ODF/EPUB/RTF/HTML/TIFF: màn hình thông tin + "Mở bằng ứng dụng khác" + "Chia sẻ". **Không có nút Sửa** |
| Thư viện tài liệu | Bộ lọc: Gần đây, Tất cả, PDF, Word & văn bản, Excel, PowerPoint, Hình ảnh, Yêu thích, Thùng rác. Tìm không dấu, sắp xếp 4 kiểu, chọn nhiều (nhấn giữ), đổi tên hiển thị, yêu thích, chia sẻ, thông tin, thùng rác 30 ngày, khôi phục |
| Lịch sử xử lý | Ghi thêm/mở/đổi tên/yêu thích/thùng rác/khôi phục/xóa; bấm để mở lại |
| Cài đặt | Chủ đề sáng/tối/hệ thống, ngôn ngữ Việt/Anh (riêng cho app), xóa bộ nhớ đệm, xóa lịch sử, chính sách quyền riêng tư, giấy phép mã nguồn mở, phiên bản |
| Bảo mật | Không quyền INTERNET, không quyền đọc toàn bộ bộ nhớ, `allowBackup=false`, logger không ghi tên/nội dung tệp, tệp giải mã tạm bị xóa khi đóng |

## 3. Chưa hoàn thành / giới hạn đã biết

| Hạng mục | Ghi chú |
|---|---|
| Kiểm thử trên máy thật | Môi trường làm việc của Claude không chạy được Android. **Cần anh cài APK và thử theo mục 5** rồi báo lỗi |
| Số đo hiệu năng | Chưa có (cần máy thật + Android Studio Profiler). Không đưa ra cam kết FPS |
| Phóng to PDF | Độ nét tối đa ~2400 px chiều ngang mỗi trang; zoom > ~2,2× trên máy màn hình lớn sẽ hơi mờ. Kế hoạch: render theo ô (tile) ở P2 |
| Phóng to theo điểm chạm | Hiện phóng quanh mép trái, chưa theo đúng vị trí hai ngón |
| Tìm kiếm PDF | Liệt kê trang + đoạn trích có kết quả, bấm để nhảy tới trang. **Chưa tô sáng** vị trí chữ trên trang (P2) |
| Chọn chữ trên trang PDF | Mới có "Sao chép chữ cả trang"; chọn từng đoạn bằng tay ở P2 |
| Đổi tên / xóa tệp thật | Chủ ý chỉ đổi tên hiển thị và xóa khỏi thư viện, để không bao giờ làm mất tệp gốc |
| Bản release ký chính thức | Cần tạo keystore phát hành và lưu vào GitHub Secrets trước khi lên Google Play |
| Gradle wrapper | Chưa có `gradlew` trong repo (máy build không tải được). CI dùng Gradle 8.14.3; Android Studio sẽ tự đề nghị tạo wrapper |
| Màu nhận diện | Đang dùng màu đề xuất `#3346D3`. Đổi ở `core/designsystem/.../Theme.kt` khi có bộ nhận diện chính thức |

## 4. Lỗi phát hiện & đã sửa trong quá trình build

| # | Lỗi | Cách sửa |
|---|---|---|
| 1 | Kiểu `Bitmap?` sai ở tạo ảnh thu nhỏ (lỗi biên dịch) | Tách biến trung gian |
| 2 | `.gitignore` chặn keystore debug → CI không ký được APK | Cho phép riêng `app/debug.keystore` |
| 3 | Đóng PDF khi đang render có thể làm crash tầng native | `close()` chờ lượt render/đọc chữ xong mới giải phóng |
| 4 | Màn hình có thể dựng lại khi vừa xong onboarding | Chốt màn hình bắt đầu một lần |
| 5 | Trang PDF đầu bị thanh tiêu đề che | Tăng khoảng đệm trên/dưới |

## 5. Hướng dẫn kiểm thử trên máy thật

1. Cài APK, mở app → xem onboarding (lần 2 mở lại không còn).
2. **Mở tài liệu** → chọn 1 PDF có chữ: cuộn, phóng 2 ngón, chạm đúp, kéo thanh trượt, "Đi tới trang", tìm "hop dong" (không dấu), "Sao chép chữ trang này", chế độ ban đêm. Thoát ra mở lại → về đúng trang đang đọc.
3. Mở 1 **PDF scan** → có banner "ảnh scan", nút tìm kiếm ẩn.
4. Mở **PDF có mật khẩu** → nhập sai (báo lỗi) → nhập đúng (mở được).
5. Mở PDF **300+ trang / > 50 MB** → cuộn nhanh, quan sát giật/lag, app có bị thoát không.
6. Từ **Zalo / Gmail**: chọn tệp → Chia sẻ / Mở bằng → VIGO Docs.
7. Mở DOCX, XLSX, PPTX → màn hình thông tin + "Mở bằng ứng dụng khác".
8. Mở ảnh JPG/PNG/HEIC, tệp TXT tiếng Việt, tệp CSV.
9. Tab **Tài liệu**: lọc, tìm không dấu, sắp xếp, nhấn giữ chọn nhiều → yêu thích / chia sẻ / thùng rác → khôi phục → xóa khỏi thư viện (tệp gốc vẫn còn trong máy).
10. **Cài đặt**: đổi chủ đề tối, đổi ngôn ngữ English, xóa bộ nhớ đệm.
11. Xoay màn hình khi đang đọc; đưa app xuống nền rồi quay lại.

Khi gặp lỗi, anh gửi: tên máy + phiên bản Android, bước thực hiện, ảnh chụp màn hình (và tệp mẫu nếu không chứa thông tin nhạy cảm).

## 6. Hướng dẫn chạy dự án

```bash
git clone https://github.com/Dattiennguye/Vigo-Docs.git
# Mở bằng Android Studio (Ladybug trở lên), JDK 17
gradle :domain:test          # unit test nhận diện định dạng & tìm không dấu
gradle :app:assembleDebug    # APK: app/build/outputs/apk/debug/
```

## 7. Bước tiếp theo (P1 — OCR Studio)

Sau khi P0 được kiểm thử và duyệt: tích hợp ML Kit Document Scanner, OCR tiếng Việt/Anh (ML Kit + Tesseract), OCR PDF scan, giao diện chia đôi ảnh ↔ văn bản, sửa trực tiếp, xuất TXT/DOCX/PDF có lớp chữ, và bộ benchmark tỉ lệ lỗi tiếng Việt.

---

## Cập nhật P0.1 — Icon & hiệu ứng (09/12/2026)

**Icon:** icon mới (tờ giấy trên nền gradient xanh VIGO) dạng adaptive icon — không bị cắt khi launcher bo tròn/bo vuông; có bản đơn sắc cho "themed icons" Android 13+; ảnh 512 px cho Google Play ở `app/src/main/ic_launcher-playstore.png`. Logo cũng hiện trong Trang chủ và Onboarding.

**Hiệu ứng:**

| Vị trí | Hiệu ứng |
|---|---|
| Mở app | Splash nền xanh đậm, icon phóng nhẹ rồi tan vào giao diện; Trang chủ hiện lần lượt (logo → tìm kiếm → 6 nút → danh sách) — chỉ lần đầu mỗi phiên |
| Nút bấm | Thu nhỏ & nảy lại khi nhấn (ô công cụ, dòng tài liệu, nút chính, nút nổi) + gợn sóng Material |
| Chuyển màn hình | Giữa các tab: mờ chéo · mở màn hình con: trượt nhẹ · mở tài liệu: phóng từ 94% · thanh điều hướng dưới trượt ẩn/hiện |
| Quét văn bản | Vệt quét sáng chạy dọc trang giấy + khung 4 góc: khi đang phân tích tệp mới nhập, khi mở tài liệu, khi trang PDF đang render, ở Onboarding. Thành phần này sẽ dùng lại cho máy quét / OCR ở P1 |
| Danh sách | Thêm / xóa / sắp xếp tài liệu có hiệu ứng mờ + dịch chỗ; dấu chọn nảy ra; nền dòng chuyển màu khi chọn |
| Trình đọc PDF | Trang mới render mờ dần vào, không nháy khi nâng độ nét |
| Onboarding | Trang chuyển có mờ + thu nhẹ theo ngón tay, chấm chỉ trang co giãn |

**Mượt trên máy yếu → mạnh:**
- Mọi hiệu ứng chỉ thay đổi lớp vẽ (scale / alpha / vị trí), không tính lại bố cục; hiệu ứng quét chỉ vẽ lại, không dựng lại giao diện.
- **Tự giảm hiệu ứng** khi máy RAM thấp (Android Go / heap ≤ 128 MB) hoặc người dùng tắt hoạt ảnh trong Android. Có tùy chọn trong *Cài đặt → Hiệu ứng chuyển động*: Tự động / Đầy đủ / Giảm.
- Máy yếu: trang PDF render tối đa 1600 px và cache nhỏ hơn.
- **Bản release tối ưu R8** (8,6 MB, so với 28 MB bản debug) + **baseline profile** Compose qua ProfileInstaller → mở app và cuộn nhanh hơn rõ rệt. Dùng bản `-release.apk` để trải nghiệm.
