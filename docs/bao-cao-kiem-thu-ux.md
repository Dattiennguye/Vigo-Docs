# Báo cáo kiểm thử & cải thiện trải nghiệm (10/12/2026)

## Cách kiểm thử
Workflow `UI test (emulator)` chạy tự động mỗi lần đẩy mã lên GitHub:
- Cài APK release (R8) lên emulator Android 14 (Pixel 6), giao diện tiếng Việt.
- Đi qua các luồng chính bằng thao tác chạm thật và chụp màn hình từng bước:
  - giới thiệu → Trang chủ → 4 tab;
  - mở PDF, Word, Excel, PowerPoint, TXT;
  - OCR ảnh → Studio → sửa khối → Xuất;
  - Sửa PDF;
  - Chuyển đổi Word→PDF;
  - Dịch nhanh, tải gói ngôn ngữ, Dịch tài liệu;
  - Quét;
  - chế độ tối, cỡ chữ 130%.
- Monkey test: 4.000 thao tác ngẫu nhiên.
- Thu nhật ký crash.

Kết quả (ảnh chụp, nhật ký) được đẩy lên nhánh `ui-results`.

**Kết quả:** không có lần crash nào của app (kể cả sau monkey 4.000 thao tác). Số khung hình giật trên emulator không có giá trị tham khảo, vì emulator dùng GPU phần mềm.

## Lỗi tìm thấy & đã sửa
| # | Vấn đề | Cách sửa |
|---|---|---|
| 1 | Ô công cụ Trang chủ (4 cột) cắt mất chữ 2 dòng; khi chữ to, nhãn "Sắp có" đè biểu tượng | Ô cao theo nội dung, các ô cùng hàng bằng nhau; nhãn ngắn ("Mở tệp", "Chữ từ ảnh", "Sửa PDF"); "Sắp có" nằm dưới tên |
| 2 | Trình xem PDF: 6 biểu tượng chen trên thanh tiêu đề, tên tệp chỉ còn vài chữ | Dải nút có chữ ở đáy: Nhận dạng chữ · Sửa PDF · Dịch · Chuyển đổi · Chia sẻ (ảnh, TXT, CSV cũng có) |
| 3 | Office: thanh tiêu đề chật | Chỉ giữ Hoàn tác/Làm lại, Xong, Xuất; Sửa · Dịch · Trình chiếu · Mở bằng app khác chuyển xuống dải dưới |
| 4 | OCR ảnh: một ảnh chiếm cả màn hình, nút "Bắt đầu nhận dạng" bị đẩy khuất, phải cuộn mới thấy | Ảnh thu nhỏ cuộn ngang, có ô "Thêm ảnh"; nút bắt đầu ghim ở đáy |
| 5 | Chuyển đổi / Dịch tài liệu: nút chính nằm cuối trang | Ghim ở đáy màn hình |
| 6 | Dịch tài liệu tiếng Việt sang tiếng Việt tạo ra bản sao y hệt, không báo gì | Báo "Tài liệu đã là tiếng Việt", kèm nút "Dịch sang Tiếng Anh" một chạm; khoá nút khi nguồn = đích |
| 7 | Cài đặt: giá trị dài ("Tự động (giảm trên máy yếu)") chen ép tiêu đề | Giá trị nằm dưới tiêu đề, có mũi tên; thêm mục Gói ngôn ngữ; báo "Đã dọn bộ nhớ đệm" |
| 8 | Tài liệu (trống): 2 nút "Mở tệp" trùng nhau; hướng dẫn ghi "Mở tài liệu" sai tên nút | Ẩn nút nổi khi trống; sửa chữ, thêm mẹo giữ lâu để chọn nhiều tệp |
| 9 | Sửa PDF: bấm quay lại là mất hết thay đổi, không hỏi | Hỏi "Lưu / Bỏ thay đổi" |
| 10 | Word: danh sách gạch đầu dòng (kiểu đoạn "List Bullet") hiển thị như đoạn thường | Nhận cả danh sách khai báo trong kiểu đoạn |
| 11 | Chuyển đổi: 15 mục dài một danh sách | Chia nhóm: Từ PDF · Từ ảnh · Từ Word & văn bản · Bảng tính · Trình chiếu |
| 12 | Phiên bản hiển thị "0.1.0-p0" | 0.9.0 |

## Còn lại / chưa kiểm thử được tự động
- Máy quét ML Kit cần camera thật và Google Play services, nên emulator chỉ kiểm thử được màn hình chọn chế độ.
- Hiệu năng thực tế: cần đo trên máy thật.
