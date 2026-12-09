# 01 — Phân tích khả thi & lựa chọn công nghệ

> Trạng thái: **CHỜ PHÊ DUYỆT** · Phiên bản 0.1 · 09/12/2026
> Phạm vi: bước 1–2 trong mục 21 của PRD (nghiên cứu tham khảo, đánh giá thư viện).

---

## 1. Kết luận nhanh

| Nhóm tính năng | Khả thi trên Android native? | Ghi chú thẳng thắn |
|---|---|---|
| Đọc PDF, tìm kiếm, chọn chữ | ✅ Cao | Dùng PdfRenderer (pdfium có sẵn trong Android). |
| Thao tác trang PDF (tách, gộp, xoay, xóa, mật khẩu, watermark) | ✅ Cao | PdfBox-Android (Apache 2.0). |
| Quét tài liệu bằng camera | ✅ Cao | ML Kit Document Scanner làm sẵn mép giấy, phối cảnh, khử bóng. |
| OCR tiếng Việt in máy | ✅ Khá | ML Kit liệt kê tiếng Việt là ngôn ngữ "Supported". Cần benchmark thực tế với dấu chồng (ẫ, ợ, ữ…) — sẽ đo ở P1. |
| OCR chữ viết tay tiếng Việt | ⚠️ Thấp | Không cam kết. Chỉ thử qua OCR đám mây khi người dùng đồng ý. |
| Giữ bố cục **trực quan** (PDF có lớp chữ ẩn) | ✅ Cao | Ảnh gốc + lớp chữ vô hình đúng tọa độ → nhìn y hệt bản gốc, tìm/chép được. |
| Giữ bố cục khi xuất **DOCX chỉnh sửa được** | ⚠️ Trung bình | Giữ được đoạn, tiêu đề, cỡ chữ ước lượng, đậm, căn lề, cột đơn giản. **Font chữ gốc và màu chữ chỉ ước lượng.** Không cam kết giống tuyệt đối (đúng tinh thần mục 4.4 PRD). |
| Nhận dạng bảng | ⚠️ Trung bình | ML Kit không nhận dạng bảng. Trên máy: dò đường kẻ bằng OpenCV + gán chữ vào ô (tốt với bảng có viền, kém với bảng không viền). Bảng phức tạp: Document AI (đám mây, có phí, cần đồng ý). |
| AI tóm tắt/dịch/hỏi đáp | ✅ Cao | Qua máy chủ trung gian, không nhúng API key vào APK. Có chi phí theo lượt. |
| **Chỉnh sửa Word/Excel/PowerPoint đầy đủ** | ❌ Rủi ro lớn nhất | Xem mục 4. Cần anh quyết định hướng đi trước P4. |

**Đề xuất:** dự án khả thi theo lộ trình P0→P4 của PRD. Ba ưu tiên đặc biệt (OCR tiếng Việt, giữ bố cục, đa định dạng) đều làm được ở mức thương mại, **trừ phần chỉnh sửa Office đầy đủ** cần chọn giữa trả phí bản quyền, chấp nhận APK rất nặng, hoặc giới hạn tính năng.

---

## 2. Bài học từ ứng dụng tham khảo (chỉ lấy ý tưởng chức năng/UX)

| Ứng dụng | Điểm nên học | Áp dụng vào VIGO Docs |
|---|---|---|
| Adobe Acrobat Reader | Thanh công cụ theo ngữ cảnh, chế độ "Liquid mode" đọc lại văn bản | Trình đọc có chế độ "Văn bản" (reflow) sau OCR |
| Xodo | Annotation nhanh, thanh công cụ nổi gọn | Thanh annotation dạng bottom bar cuộn ngang ở P2 |
| WPS Office | Trang chủ dạng lưới công cụ + "Gần đây" | Trang chủ: 6 lối tắt + danh sách gần đây |
| Foxit | Phân biệt rõ PDF scan / PDF chữ, đề xuất OCR khi mở PDF scan | Banner "Tài liệu này là ảnh scan — Nhận dạng chữ?" |
| ONLYOFFICE | Giao diện editor tách tab Văn bản/Chèn/Bố cục | Tham khảo cho P4 |
| Microsoft Lens | Chế độ quét theo loại (tài liệu, bảng trắng, danh thiếp) | Chế độ quét: Tài liệu / Hóa đơn / Giấy tờ / Sách |
| CamScanner | Bộ lọc làm sạch nền, xuất nhiều trang | Bộ lọc sau quét ở P1 |
| ABBYY FineReader (ảnh anh gửi) | Chia đôi ảnh gốc ↔ văn bản, tô vùng nhận dạng theo loại (chữ/ảnh/bảng), nút Verify từ có độ tin cậy thấp | **Lõi của OCR Studio**: highlight vùng tương ứng, tô vàng từ có confidence thấp, bước "Kiểm tra từ nghi ngờ" |
| Chat with PDF (ảnh anh gửi) | Gợi ý câu hỏi sẵn, panel AI bên cạnh tài liệu | AI Assistant dạng bottom sheet với gợi ý "Tóm tắt / Dịch / Hỏi" |
| PDF Converter (ảnh anh gửi) | Chọn định dạng bằng thẻ màu, DPI, phạm vi trang | Convert Studio: lưới thẻ định dạng + tùy chọn DPI/phạm vi trang |

Không sao chép giao diện hay thương hiệu nào.

---

## 3. Đánh giá thư viện (giấy phép · khả năng · chi phí)

Ký hiệu: ✅ dùng · 🟡 dùng có điều kiện / giai đoạn sau · ❌ không dùng

### 3.1 Nền tảng
| Thư viện | Giấy phép | Quyết định |
|---|---|---|
| Kotlin, Jetpack Compose, Material 3, Coroutines/Flow | Apache 2.0 | ✅ |
| Hilt (DI) | Apache 2.0 | ✅ |
| Room, DataStore, WorkManager | Apache 2.0 | ✅ |
| Navigation Compose (type-safe) | Apache 2.0 | ✅ |
| Coil 3 (thumbnail) | Apache 2.0 | ✅ |

### 3.2 PDF
| Thư viện | Giấy phép | Vai trò | Quyết định |
|---|---|---|---|
| `android.graphics.pdf.PdfRenderer` | Một phần Android (pdfium, BSD) | Render trang thành bitmap theo nhu cầu | ✅ P0 — viewer tự viết bằng Compose để kiểm soát render từng trang và tái dùng cho OCR Studio |
| `androidx.pdf` (Jetpack PDF) | Apache 2.0 | Viewer có sẵn, tìm kiếm, chọn chữ, annotation (`EditablePdfViewerFragment`) | 🟡 Đang **beta** (1.0.0-beta01, 26/08/2026). Đánh giá lại ở P2 cho annotation |
| PdfBox-Android `com.tom-roush:pdfbox-android:2.0.27.0` | Apache 2.0 | Đọc lớp chữ, ghi PDF, tách/gộp, mật khẩu, watermark, tạo PDF có lớp chữ OCR | ✅ P0 (phát hiện PDF scan) + P1/P2. Lưu ý: dự án cập nhật chậm, cần test kỹ font Unicode tiếng Việt |
| MuPDF | AGPL / thương mại | Render + chỉnh sửa mạnh | ❌ AGPL buộc mở toàn bộ mã nguồn VIGO Docs |
| PSPDFKit/Nutrient, Apryse, Foxit SDK | Thương mại (đắt) | Bộ PDF đầy đủ | 🟡 Chỉ cân nhắc nếu sau này cần chỉnh sửa nội dung chữ trong PDF gốc |

### 3.3 OCR & xử lý ảnh
| Thư viện | Giấy phép | Vai trò | Quyết định |
|---|---|---|---|
| ML Kit Text Recognition v2 (Latin bundled) | Miễn phí, điều khoản Google | Engine OCR chính trên máy: chữ → block/line/element + bounding box + confidence; tiếng Việt thuộc nhóm "Supported" | ✅ P1 engine chính |
| ML Kit Text Recognition (Chinese/Japanese/Korean) | Như trên | Trung/Nhật/Hàn | ✅ P1, tải khi người dùng chọn ngôn ngữ |
| Tesseract4Android (`cz.adaptech.tesseract4android`) + `vie.traineddata` | Apache 2.0 (engine & dữ liệu) | Engine thứ hai: tiếng Nga, so sánh chất lượng tiếng Việt, nhận dạng có thông tin font (đậm/nghiêng) | ✅ P1, gói ngôn ngữ tải theo nhu cầu (không nhồi vào APK) |
| ML Kit Document Scanner (`play-services-mlkit-document-scanner`) | Miễn phí, chạy qua Google Play services | Phát hiện mép, tự chụp, cắt, xoay, khử bóng/vết bẩn, xuất JPEG/PDF; app không cần quyền camera | ✅ P1. Hạn chế: cần Google Play services, giao diện do Google cung cấp |
| CameraX + OpenCV | Apache 2.0 | Máy quét tự viết (chế độ hóa đơn/sách, máy không có GMS) + dò đường kẻ bảng + tiền xử lý ảnh | 🟡 OpenCV ở P1 (tiền xử lý, bảng); máy quét tự viết là phương án dự phòng |
| PaddleOCR / VietOCR | Apache 2.0 | Mô hình nhận dạng tiếng Việt mạnh | 🟡 Thử nghiệm nếu benchmark P1 cho thấy ML Kit chưa đạt |
| Google Cloud Document AI / Vision | Trả phí theo trang | OCR nâng cao, bảng phức tạp, chữ viết tay | 🟡 P3+, chỉ khi người dùng đồng ý gửi tài liệu, qua máy chủ VIGO |

### 3.4 Office
| Thư viện | Giấy phép | Đánh giá | Quyết định |
|---|---|---|---|
| ONLYOFFICE | Engine AGPLv3; app di động của họ theo giấy phép thương mại riêng | Nhúng vào app đóng nguồn phải mua bản Developer/thương mại | 🟡 Cần báo giá |
| Collabora Office / LibreOffice core | MPL 2.0 | Dùng được thương mại, nhưng APK tăng rất lớn (ước tính trên 100 MB), build phức tạp, giao diện khó làm "premium" | 🟡 Phương án B |
| Apache POI | Apache 2.0 | Đọc/ghi DOCX/XLSX tốt, nhưng nặng và vướng `java.awt` trên Android. Không có engine hiển thị | 🟡 Dùng cho chuyển đổi dữ liệu, không làm editor |
| Tự viết bộ ghi DOCX/XLSX tối giản (OOXML = ZIP + XML) | — | Đủ để xuất kết quả OCR ra DOCX/XLSX, nhẹ, kiểm soát được tiếng Việt | ✅ P1 cho xuất OCR |

### 3.5 AI & máy chủ
| Thành phần | Đề xuất |
|---|---|
| Cổng AI | Máy chủ trung gian (Supabase Edge Functions hoặc Cloudflare Workers) giữ API key, giới hạn hạn mức, ghi chi phí |
| Nhà cung cấp mô hình | Interface `AiProvider` để đổi được (Claude, Gemini, OpenAI…) — đúng mục 14 PRD |
| Đăng nhập & gói dịch vụ | Để P4 |

---

## 4. Rủi ro chính & phương án

| # | Rủi ro | Mức | Phương án |
|---|---|---|---|
| R1 | Chỉnh sửa Office đầy đủ: không có engine tốt, miễn phí và nhẹ | Cao | (A) Mua giấy phép ONLYOFFICE/thương mại · (B) Nhúng LibreOffice/Collabora (MPL) · (C) Giới hạn: xem Office bằng cách render, chỉnh sửa "nhẹ" (văn bản thuần, ô bảng tính) qua editor tự viết. **Đề xuất (C) cho P4 đầu, để ngỏ (A).** Không hiển thị nút "Sửa" cho định dạng chưa hỗ trợ (mục 3, 21 PRD) |
| R2 | OCR tiếng Việt chưa đạt kỳ vọng với ảnh xấu | Trung bình | Bộ test chuẩn ~50 trang tiếng Việt (hợp đồng, công văn, hóa đơn, sách) đo tỉ lệ lỗi ký tự (CER). Tiền xử lý ảnh + chạy song song 2 engine + từ điển sửa dấu |
| R3 | Xuất DOCX lệch bố cục | Trung bình | Luôn có bước xem trước; chế độ "Giữ bố cục" ưu tiên PDF có lớp chữ |
| R4 | Máy không có Google Play services (một số máy nhập) | Thấp–TB | Máy quét dự phòng bằng CameraX + OpenCV; Tesseract chạy không cần GMS |
| R5 | Chi phí AI/OCR đám mây | Trung bình | Hạn mức theo gói, ước tính chi phí trước khi chạy, cache kết quả |
| R6 | PDF lớn gây tràn RAM | Trung bình | Render từng trang theo nhu cầu, cache LRU giới hạn theo RAM máy, không nạp cả tệp |

---

## 5. Thông số mặc định đề xuất

- Package: `com.vigo.docs`
- minSdk **26** (Android 8.0), targetSdk / compileSdk **36**
- Ngôn ngữ giao diện: Tiếng Việt (mặc định) + English
- Build APK debug/release qua **GitHub Actions** (giống các dự án VIGO khác)
