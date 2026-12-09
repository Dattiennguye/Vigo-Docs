# Báo cáo P1 · P2 · P4 — OCR Studio, PDF Studio, Convert Studio, Office

> 09/12/2026 · Build CI #13 thành công · Trạng thái: **chờ kiểm thử trên máy thật**
> APK: Releases → `latest-debug` → dùng **`…-release-arm64.apk`** (22 MB). Máy 32-bit cũ: `…-release-arm32.apk`.

## 1. Đã hoàn thành

### P1 — OCR Studio
| Hạng mục | Chi tiết |
|---|---|
| Quét tài liệu | ML Kit Document Scanner: tự dò mép, tự chụp, chỉnh phối cảnh, xoay, cắt, lọc, xóa bóng. 6 chế độ: Tài liệu màu, Văn bản đen trắng, Hóa đơn, Giấy tờ (2 mặt), Sách, Hợp đồng. Xem lại, xóa trang, quét thêm. Lưu PDF ("Đã quét") hoặc OCR ngay. Máy không có Google Play services → chọn ảnh chụp sẵn |
| Nhận dạng chữ | ML Kit Text Recognition v2 trên thiết bị: Việt/Anh/chữ Latin (đóng gói sẵn, offline), Trung/Nhật/Hàn (tải mô hình qua Google Play services lần đầu). Ảnh xoay theo EXIF, chuẩn hóa Unicode NFC cho tiếng Việt |
| Đầu vào | Camera, ảnh trong máy (nhiều ảnh), PDF scan / PDF bất kỳ (chọn khoảng trang), ảnh trong thư viện, mở từ banner "PDF scan" trong trình đọc |
| Phân tích bố cục | Thứ tự đọc 1–2 cột, tiêu đề (theo cỡ chữ), danh sách, đầu trang / chân trang / số trang, căn lề, cỡ chữ ước lượng, **nhận dạng bảng** theo hàng/cột thẳng hàng (phân biệt với văn bản 2 cột) |
| Chạy nền | Hàng đợi ở phạm vi ứng dụng: rời màn hình vẫn chạy, % theo trang, hủy được, xử lý tuần tự để tiết kiệm RAM |
| OCR Studio | Chia đôi ảnh ↔ chữ (dọc khi cầm đứng, ngang khi xoay ngang), kéo thanh chia; chế độ chỉ ảnh / chỉ chữ. Chạm vùng trên ảnh ↔ chọn đoạn tương ứng. Phóng to ảnh. Tô vàng **từ có độ tin cậy thấp**, chỉ số độ tin cậy. Sửa từng đoạn, thêm / xóa / di chuyển đoạn, đổi Tiêu đề ↔ Đoạn văn, chọn nhiều đoạn (gộp, xóa, đổi kiểu). Sửa bảng: sửa ô, thêm/xóa hàng & cột, gộp/tách ô. Tìm & thay thế. **Hoàn tác / làm lại**. **So sánh trước / sau khi sửa**. Thêm trang từ ảnh, sắp xếp lại, xóa trang. Đổi tên. Tự lưu |
| Xuất | **PDF giữ bố cục** (ảnh gốc + lớp chữ ẩn đúng vị trí → tìm & chép được), **PDF tài liệu sạch** (nền trắng, bỏ bóng), **DOCX** (tiêu đề, căn lề, bảng, ngắt trang), **XLSX** (mỗi bảng một trang tính, số được nhận dạng an toàn), **TXT** (UTF-8). Trước khi xuất hiển thị: đầu vào, đầu ra, dung lượng dự kiến, cảnh báo bố cục, vị trí lưu (trong app hoặc thư mục tự chọn). Sau khi xuất: Mở / Chia sẻ |
| Lưu trữ | Kết quả OCR lưu JSON riêng (`files/ocr/`), không đụng tệp gốc. Migration Room v1→v2 giữ nguyên thư viện cũ |

### P2 — PDF Studio & Convert Studio
| Hạng mục | Chi tiết |
|---|---|
| Trang | Lưới thu nhỏ, chọn nhiều: xoay trái/phải, xóa, di chuyển, chèn trang trống / ảnh / trang từ PDF khác, trích xuất thành PDF mới, tách (mỗi N trang hoặc theo khoảng "1-3; 4-6") |
| Chú thích & Ký | Bút vẽ tự do, tô sáng, gạch chân, gạch ngang (theo vùng kéo), thêm chữ, ghi chú (ô vàng), chèn ảnh, **chữ ký tay** (bảng ký, PNG trong suốt). Di chuyển, phóng to/thu nhỏ, xóa trước khi áp dụng. Đúng vị trí cả với trang đã xoay |
| Bảo mật & tối ưu | Đặt mật khẩu (AES-128, quyền in / sao chép), gỡ mật khẩu (khi biết mật khẩu), watermark chữ (nội dung, độ đậm, cỡ, màu), nén (3 mức, nén lại ảnh bên trong) |
| An toàn dữ liệu | Mọi thao tác trên **bản làm việc**, hoàn tác 10 bước, "Lưu bản mới" → bản gốc không bao giờ bị ghi đè. Gộp PDF từ tab Tài liệu (chọn ≥ 2 PDF) |
| Convert Studio | PDF → DOCX / XLSX / TXT / JPG / PNG; Ảnh → PDF (A4 hoặc vừa ảnh, gộp hoặc tách); Gộp PDF; DOCX → PDF / TXT / HTML; XLSX/CSV → PDF; XLSX → CSV; CSV → XLSX; PPTX → PDF; TXT → PDF. Chọn nhiều tệp (từ thư viện hoặc máy), sắp thứ tự, khoảng trang, DPI 72/150/300, ZIP ảnh. Hiển thị định dạng vào/ra, dung lượng dự kiến, cảnh báo bố cục, vị trí lưu (app hoặc thư mục tự chọn). Chạy nền, % tiến trình, hủy được |
| PDF → Word | Trang có lớp chữ: lấy chữ thật theo đoạn (chính xác). Trang scan: tự OCR |

### P4 — Office (xem & sửa nhẹ, tự viết bộ đọc/ghi OOXML)
| Định dạng | Xem | Sửa | Lưu / xuất |
|---|---|---|---|
| DOCX | Đoạn, tiêu đề, đậm/nghiêng/gạch chân, màu, cỡ chữ, căn lề, danh sách, bảng, ảnh, ngắt trang | Sửa chữ từng đoạn, tiêu đề 1–3, B/I/U, căn lề, danh sách, thêm/xóa/di chuyển đoạn, chèn bảng & sửa ô, chèn ảnh, tìm & thay thế, hoàn tác | DOCX, PDF, HTML |
| XLSX / CSV | Lưới ô, nhiều trang tính, tên cột A/B/C, số căn phải | Sửa ô, **công thức** (SUM, AVERAGE, MIN, MAX, COUNT, ROUND, ABS, + − × ÷, vùng A1:B3), thêm/xóa hàng & cột, sắp xếp A→Z/Z→A (hiểu số), **lọc** (không dấu), **biểu đồ cột**, thêm trang tính | XLSX, CSV, PDF |
| PPTX | Slide đúng vị trí khung chữ & ảnh, thu nhỏ, **trình chiếu toàn màn hình** | — (chỉ xem) | PDF |

Luôn lưu thành **tệp mới** ("Đã chỉnh sửa"); hỏi trước khi thoát nếu chưa lưu.

## 2. Chưa làm / giới hạn (nói rõ để không gây hiểu nhầm)

| Hạng mục | Tình trạng |
|---|---|
| **AI Assistant (P3)** | **Chưa triển khai** — cần anh quyết định nhà cung cấp AI, máy chủ trung gian và ngân sách (mục 4). Nút "Hỏi AI" vẫn ghi "Sắp có" |
| OCR tiếng Nga | ML Kit không hỗ trợ chữ Kirin. Cần thêm Tesseract (Apache 2.0, ~+15 MB) — đề xuất làm khi có nhu cầu thật |
| Chữ viết tay | Không cam kết (ML Kit tối ưu cho chữ in) |
| Font gốc khi xuất DOCX từ OCR | Không nhận được font gốc; dùng Times New Roman, cỡ chữ ước lượng |
| Bảng không có đường kẻ, bảng phức tạp | Nhận dạng tốt nhất với bảng ≥ 3 hàng thẳng cột; bảng lồng/ô gộp dọc chưa hỗ trợ |
| Chú thích PDF | Được "làm phẳng" vào trang (không sửa lại được bằng app khác). Tô sáng theo vùng kéo, chưa bám theo từng chữ |
| Office | Không đọc định dạng cũ .doc/.xls/.ppt và ODF (.odt/.ods/.odp) — mở bằng app khác. PPTX chỉ xem. Định dạng phức tạp (hiệu ứng, biểu đồ gốc, style đặc thù) bị đơn giản hóa khi lưu |
| Thông báo khi tác vụ nền xong | Hiện báo trong app (màn hình tiến trình, "Kết quả OCR"); chưa có thông báo hệ thống |
| Đồng bộ đám mây, tài khoản & gói dịch vụ | Chưa làm — cần máy chủ (đi cùng quyết định P3) |
| Kiểm thử máy thật & số đo hiệu năng | Chưa có — môi trường build không chạy được Android |

## 3. Kiểm thử tự động (CI)
- `domain`: nhận diện định dạng (29), tìm không dấu (3), phân tích bố cục & bảng (5), sửa OCR & hoàn tác (5), khoảng trang (6), công thức bảng tính (11)
- `services:conversion`: DOCX/XLSX là XML hợp lệ, tên cột, nhận số an toàn, đọc–ghi lại DOCX & XLSX (round-trip)

## 4. Hướng dẫn kiểm thử nhanh trên máy thật
1. **Quét**: Trang chủ → Quét tài liệu → "Hợp đồng" → quét 3 trang → Nhận dạng chữ → kiểm tra tiếng Việt có dấu, sửa vài từ, Hoàn tác, Xuất PDF giữ bố cục → mở PDF, thử tìm kiếm chữ.
2. **OCR ảnh**: OCR hình ảnh → chọn ảnh hóa đơn có bảng → Xuất XLSX → mở bằng Excel/WPS.
3. **PDF scan**: mở PDF scan → bấm "Nhận dạng" trên banner.
4. **PDF Studio**: mở PDF → biểu tượng ✎ → xoay/xóa/chèn ảnh → Chú thích: ký tên, tô sáng → Áp dụng → Lưu bản mới. Đặt mật khẩu → mở lại bản mới phải hỏi mật khẩu.
5. **Chuyển đổi**: PDF → Word (PDF có chữ và PDF scan), Ảnh → PDF (5 ảnh), Word → PDF (tệp có bảng & ảnh), Excel → PDF, PowerPoint → PDF.
6. **Office**: mở DOCX → Sửa → đổi tiêu đề, chèn bảng → Lưu DOCX; mở XLSX → nhập `=SUM(B2:B10)` → biểu đồ → Lưu XLSX; mở PPTX → Trình chiếu.
7. **Máy yếu**: lặp lại bước 1 và 4 với PDF 50+ trang, quan sát giật / thoát app.

## Bổ sung: Dịch thuật (bản build #16)

**Công nghệ:** Google ML Kit Translation 17.0.3 + Language ID 17.0.6 – miễn phí, chạy trên máy, ~59 ngôn ngữ. Mỗi gói ~30 MB tải một lần (tiếng Anh có sẵn), sau đó dịch ngoại tuyến. Tài liệu không bao giờ được tải lên; quyền INTERNET chỉ để tải gói.

**Đã làm**
- Dịch nhanh: tự nhận diện ngôn ngữ, đảo chiều, dịch trực tiếp khi gõ (trễ 0,5 s), dán, chụp ảnh / chọn ảnh → OCR → dịch, sao chép / chia sẻ.
- Dịch tài liệu chạy nền: PDF (lớp chữ, trang scan thì OCR, chọn khoảng trang), DOCX, XLSX/CSV (bỏ qua số và công thức), PPTX (→ PDF), TXT/HTML, ảnh, kết quả OCR. Xuất DOCX / PDF / TXT / XLSX, tuỳ chọn song ngữ. Bản dịch là tệp mới.
- Quản lý gói ngôn ngữ: tải (tuỳ chọn chỉ Wi‑Fi), xoá, tìm kiếm.
- Lối vào: ô "Dịch" ở Trang chủ, nút dịch trong Trình xem và Office, menu "Dịch kết quả" trong OCR Studio.

**Giới hạn**
- Chất lượng dịch máy trên thiết bị thấp hơn dịch AI đám mây, nhất là văn bản chuyên ngành.
- Bố cục giữ ở mức tiêu đề/đoạn/bảng/hình, không giữ vị trí chính xác của PDF.
- Nhận diện chữ trong ảnh khi dịch dùng bộ Latin (tiếng Việt, Anh, Pháp…); ảnh chữ Trung/Nhật/Hàn hãy OCR trước bằng OCR Studio rồi "Dịch kết quả".
- APK arm64 tăng từ 22 MB lên 39 MB do thư viện dịch gốc của ML Kit.
