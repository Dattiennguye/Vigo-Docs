VIGO DOCS

TÀI LIỆU ĐẶC TẢ SẢN PHẨM VÀ KỸ THUẬT (PRD + TECHNICAL SPECIFICATION)

Tên dự án: VIGO Docs
Đơn vị phát triển: Vigo Software
Nền tảng ưu tiên: Android
Định hướng: Ứng dụng đọc, chỉnh sửa, quét, nhận dạng và chuyển đổi tài liệu chuyên nghiệp, tích hợp AI và OCR đa ngôn ngữ.

---

1. TẦM NHÌN SẢN PHẨM

VIGO Docs là ứng dụng quản lý và xử lý tài liệu toàn diện, cho phép người dùng mở, đọc, chỉnh sửa, quét, nhận dạng chữ bằng AI/OCR, chuyển đổi và xuất tài liệu sang nhiều định dạng khác nhau.

Điểm khác biệt quan trọng nhất là khả năng:

- Mở tài liệu PDF, Word, Excel, PowerPoint và nhiều định dạng phổ biến.
- Quét tài liệu giấy bằng camera.
- Nhận dạng chữ trong ảnh hoặc PDF scan bằng OCR.
- Chỉnh sửa trực tiếp nội dung chữ đã nhận dạng.
- Giữ bố cục, bảng biểu, hình ảnh và định dạng gần với tài liệu gốc.
- Dùng AI để tóm tắt, dịch, viết lại, phân tích và trích xuất nội dung.
- Chuyển đổi tài liệu qua lại giữa các định dạng.
- Xuất tài liệu thành PDF, DOCX, XLSX, PPTX, TXT, HTML và hình ảnh.

Ứng dụng phải có giao diện cao cấp, hiện đại, dễ sử dụng, tối ưu điện thoại Android và có khả năng mở rộng sang Windows, Web và iOS trong tương lai.

2. THAM KHẢO CÁC ỨNG DỤNG HIỆN CÓ

Claude cần nghiên cứu và tham khảo cách tổ chức chức năng, giao diện và trải nghiệm người dùng của các sản phẩm:

1. Adobe Acrobat Reader: đọc PDF, chỉnh sửa, ký tài liệu, OCR và xử lý PDF.
2. Xodo PDF: đọc, chú thích, chỉnh sửa và quản lý tài liệu PDF.
3. WPS Office: đọc và chỉnh sửa Word, Excel, PowerPoint, PDF.
4. Foxit PDF Editor: xử lý PDF chuyên sâu, OCR và chuyển đổi tài liệu.
5. ONLYOFFICE: bộ công cụ chỉnh sửa văn bản, bảng tính và trình chiếu.
6. Microsoft Lens: quét tài liệu, nhận dạng nội dung và tạo PDF.
7. CamScanner: quét giấy tờ, làm sạch ảnh và nhận dạng văn bản.
8. Google Drive/Google Docs: nhận dạng nội dung và cộng tác tài liệu.

Không sao chép nguyên bản giao diện hoặc thương hiệu của ứng dụng khác. Chỉ tham khảo những ưu điểm về chức năng và trải nghiệm.

3. ĐỊNH DẠNG TÀI LIỆU HỖ TRỢ

Ứng dụng cần xây dựng hệ thống đọc và xử lý định dạng tài liệu theo từng nhóm.

3.1. Tài liệu văn bản

- PDF.
- DOC.
- DOCX.
- RTF.
- ODT.
- TXT.
- HTML.
- EPUB.

3.2. Bảng tính

- XLS.
- XLSX.
- CSV.
- ODS.

3.3. Trình chiếu

- PPT.
- PPTX.
- ODP.

3.4. Hình ảnh

- JPG/JPEG.
- PNG.
- WEBP.
- TIFF.
- BMP.
- HEIC nếu nền tảng hỗ trợ.

3.5. Tài liệu scan

- PDF chứa hình ảnh.
- Ảnh chụp giấy tờ.
- Hóa đơn.
- Hợp đồng.
- Hồ sơ cá nhân.
- Văn bản hành chính.
- Sách và tài liệu học tập.

Ứng dụng cần tự nhận diện định dạng tệp khi mở tài liệu và điều hướng đến công cụ xử lý phù hợp.

Không được tuyên bố hỗ trợ chỉnh sửa đầy đủ một định dạng nếu thực tế chỉ hỗ trợ xem hoặc chuyển đổi.

4. TÍNH NĂNG TRỌNG TÂM: OCR STUDIO

Đây là tính năng quan trọng nhất của VIGO Docs và cần được đầu tư kỹ lưỡng.

4.1. Nhận dạng văn bản

Cho phép người dùng đưa tài liệu vào bằng các cách:

- Chụp ảnh trực tiếp bằng camera.
- Chọn ảnh từ thư viện.
- Chọn PDF scan.
- Chọn nhiều ảnh cùng lúc.
- Nhập tài liệu từ bộ nhớ điện thoại.
- Nhập tài liệu từ dịch vụ lưu trữ đám mây khi được kết nối.

Hệ thống tự động nhận dạng văn bản, ngôn ngữ, vùng chữ, đoạn văn, bảng biểu và cấu trúc tài liệu.

4.2. Ngôn ngữ OCR

Ưu tiên hỗ trợ:

- Tiếng Việt có dấu.
- Tiếng Anh.
- Tiếng Nga.
- Tiếng Trung.
- Tiếng Nhật.
- Tiếng Hàn.
- Các ngôn ngữ phổ biến khác tùy engine OCR.

Phải kiểm tra khả năng nhận dạng chữ có dấu, dấu câu, chữ nghiêng, chữ in đậm, chữ viết hoa và ký tự đặc biệt.

4.3. Giao diện chỉnh sửa OCR

Thiết kế giao diện chia đôi màn hình:

Bên trái: hiển thị ảnh hoặc trang tài liệu gốc.

Bên phải: hiển thị nội dung văn bản đã được nhận dạng và có thể chỉnh sửa trực tiếp.

Khi người dùng chọn một đoạn văn bản ở bên phải, ứng dụng cần làm nổi bật vùng tương ứng trên tài liệu gốc nếu có dữ liệu tọa độ.

Cho phép:

- Chọn và sửa từng từ.
- Sửa đoạn văn.
- Xóa nội dung.
- Thêm nội dung.
- Sao chép.
- Tìm kiếm và thay thế.
- Chỉnh sửa tiêu đề.
- Chỉnh sửa bảng.
- Thêm hoặc xóa trang.
- Sắp xếp lại thứ tự trang.
- Chọn nhiều đoạn để chỉnh sửa.
- Hoàn tác và làm lại.

Có thể bổ sung tính năng đối chiếu trước và sau khi sửa.

4.4. Giữ nguyên bố cục tài liệu

Đây là yêu cầu rất quan trọng.

Khi OCR xong, hệ thống phải cố gắng tái tạo:

- Vị trí đoạn văn.
- Tiêu đề.
- Khoảng cách dòng.
- Căn lề.
- Font chữ.
- Cỡ chữ.
- Màu chữ.
- Chữ in đậm.
- Chữ in nghiêng.
- Hình ảnh.
- Bảng biểu.
- Đánh số trang.
- Header và Footer.
- Các cột văn bản.

Cần cung cấp ba chế độ xử lý:

Chế độ 1 – Giữ nguyên bố cục: Ưu tiên giữ hình thức gần giống tài liệu gốc.

Chế độ 2 – Văn bản có thể chỉnh sửa: Chuyển nội dung thành văn bản thực sự, dễ sửa và tái định dạng.

Chế độ 3 – Tài liệu sạch: Tự động loại bỏ nền, bóng, vết bẩn, nhiễu ảnh và chuẩn hóa văn bản.

Không được cam kết giữ bố cục tuyệt đối đối với mọi tài liệu scan. Phải có bước xem trước và cho phép người dùng điều chỉnh kết quả.

4.5. Xử lý bảng biểu

OCR phải có khả năng nhận diện bảng trong tài liệu.

Sau khi nhận dạng, cho phép:

- Sửa nội dung từng ô.
- Thêm hoặc xóa hàng.
- Thêm hoặc xóa cột.
- Gộp ô.
- Tách ô nếu cấu trúc hỗ trợ.
- Xuất sang Excel.
- Xuất sang Word.
- Giữ đường viền và căn chỉnh cơ bản.

5. AI DOCUMENT ASSISTANT

Tích hợp trợ lý AI để hỗ trợ xử lý tài liệu.

Các chức năng:

1. Tóm tắt tài liệu.
2. Tóm tắt theo từng chương hoặc trang.
3. Hỏi đáp nội dung tài liệu.
4. Dịch toàn bộ tài liệu.
5. Dịch từng đoạn được chọn.
6. Viết lại nội dung.
7. Chỉnh sửa ngữ pháp.
8. Chuyển văn phong.
9. Trích xuất thông tin quan trọng.
10. Tìm tên, ngày tháng, số tiền, địa chỉ và số hợp đồng.
11. So sánh hai tài liệu.
12. Phát hiện những điểm khác nhau.
13. Tạo nội dung mới dựa trên tài liệu có sẵn.
14. Tạo dàn ý.
15. Trích xuất bảng dữ liệu.
16. Tạo câu hỏi và đáp án từ tài liệu.

Ví dụ:

Người dùng mở một hợp đồng PDF và yêu cầu: “Tóm tắt các điều khoản quan trọng”.

AI phải phân tích nội dung tài liệu đang mở và trả lời dựa trên nội dung thực tế. Khi có thể, phải chỉ rõ trang hoặc đoạn làm căn cứ.

AI không được tự ý sửa tài liệu gốc. Mọi nội dung được tạo ra phải có bước xem trước và xác nhận trước khi áp dụng.

6. PDF STUDIO

Xây dựng khu vực xử lý PDF chuyên nghiệp.

Các chức năng:

- Mở và đọc PDF.
- Tìm kiếm văn bản.
- Chọn và sao chép chữ.
- Thêm ghi chú.
- Tô sáng văn bản.
- Gạch chân.
- Gạch ngang.
- Vẽ tự do.
- Thêm chữ.
- Thêm hình ảnh.
- Chèn chữ ký.
- Xoay trang.
- Xóa trang.
- Thêm trang.
- Sắp xếp trang.
- Tách PDF.
- Gộp PDF.
- Nén PDF.
- Đặt mật khẩu.
- Gỡ mật khẩu khi người dùng có quyền và biết mật khẩu.
- Thêm watermark.
- Chuyển ảnh thành PDF.
- Chuyển PDF sang hình ảnh.
- Chuyển PDF sang DOCX.
- Chuyển PDF sang XLSX khi nội dung phù hợp.
- Chuyển PDF scan thành PDF có lớp văn bản OCR.

Phân biệt rõ:

- PDF có văn bản thực.
- PDF chỉ chứa hình ảnh scan.
- PDF hỗn hợp có cả văn bản và hình ảnh.

Đối với PDF scan, cần OCR trước khi cung cấp khả năng chỉnh sửa nội dung chữ.

7. DOCUMENT SCANNER

Xây dựng công cụ quét tài liệu bằng camera.

Tính năng:

- Tự động phát hiện mép giấy.
- Tự động chụp khi tài liệu ổn định.
- Chụp thủ công.
- Cắt vùng tài liệu.
- Xoay ảnh.
- Chỉnh phối cảnh.
- Làm thẳng trang.
- Tăng độ tương phản.
- Làm rõ chữ.
- Loại bỏ bóng.
- Làm sạch nền.
- Chuyển đen trắng.
- Chuyển màu tự nhiên.
- Quét nhiều trang liên tục.
- Sắp xếp trang.
- Xuất PDF.
- Xuất JPG/PNG.
- OCR ngay sau khi quét.

Có chế độ quét:

- Tài liệu màu.
- Văn bản đen trắng.
- Hóa đơn.
- Chứng minh giấy tờ.
- Sách.
- Hợp đồng.

Không được làm biến dạng nội dung hoặc cắt mất chữ khi xử lý ảnh.

8. OFFICE EDITOR

VIGO Docs cần có khả năng chỉnh sửa tài liệu Office.

Word Editor

- Mở và chỉnh sửa DOC/DOCX.
- Định dạng đoạn văn.
- Định dạng font.
- Chèn ảnh.
- Chèn bảng.
- Chèn tiêu đề.
- Chèn số trang.
- Căn lề.
- Đánh số danh sách.
- Tìm kiếm và thay thế.
- Xuất PDF và DOCX.

Spreadsheet Editor

- Mở XLS/XLSX/CSV.
- Chỉnh sửa ô.
- Công thức cơ bản.
- Định dạng ô.
- Thêm và xóa hàng/cột.
- Sắp xếp dữ liệu.
- Lọc dữ liệu.
- Tạo bảng.
- Tạo biểu đồ cơ bản.
- Xuất XLSX, CSV và PDF.

Presentation Viewer/Editor

- Mở PPT/PPTX.
- Xem từng slide.
- Trình chiếu.
- Thêm và sửa nội dung khi engine hỗ trợ.
- Thêm hình ảnh.
- Sắp xếp slide.
- Xuất PDF.

Ưu tiên sử dụng engine đã được kiểm chứng để đảm bảo tính tương thích. Không tự xây dựng một bộ Office hoàn chỉnh từ đầu nếu điều đó làm giảm chất lượng và tiến độ.

9. CONVERT STUDIO

Xây dựng trung tâm chuyển đổi định dạng.

Ví dụ:

- PDF → DOCX.
- DOCX → PDF.
- DOCX → TXT.
- DOCX → HTML.
- XLSX → PDF.
- XLSX → CSV.
- CSV → XLSX.
- PPTX → PDF.
- JPG → PDF.
- PNG → PDF.
- PDF → JPG.
- PDF → PNG.
- Ảnh scan → DOCX thông qua OCR.
- Ảnh scan → XLSX khi nhận dạng được bảng.

Cho phép chọn nhiều tệp và chuyển đổi hàng loạt.

Trước khi xuất phải hiển thị:

- Định dạng đầu vào.
- Định dạng đầu ra.
- Dung lượng dự kiến nếu tính được.
- Cảnh báo về khả năng thay đổi bố cục.
- Vị trí lưu tệp.

10. FILE MANAGER

Tạo thư viện quản lý tài liệu bên trong ứng dụng.

Các khu vực:

- Gần đây.
- Tất cả tài liệu.
- PDF.
- Word.
- Excel.
- PowerPoint.
- Hình ảnh.
- Tài liệu đã quét.
- Tài liệu yêu thích.
- Tài liệu đã chỉnh sửa.
- Tệp đã xuất.
- Thùng rác.

Chức năng:

- Tìm kiếm.
- Lọc theo định dạng.
- Sắp xếp theo tên.
- Sắp xếp theo ngày.
- Sắp xếp theo dung lượng.
- Đổi tên.
- Sao chép.
- Di chuyển.
- Chia sẻ.
- Xóa.
- Chọn nhiều tệp.
- Mở bằng ứng dụng khác.

Sử dụng Android Storage Access Framework để truy cập tệp đúng theo quyền người dùng cấp. Không yêu cầu quyền truy cập bộ nhớ quá rộng nếu không cần thiết.

11. GIAO DIỆN VÀ TRẢI NGHIỆM

Định hướng giao diện Premium, hiện đại, tối giản và chuyên nghiệp.

Phong cách:

- Sáng, sạch và tinh tế.
- Nền trắng hoặc màu trung tính.
- Màu nhận diện VIGO.
- Các thẻ chức năng rõ ràng.
- Biểu tượng đồng nhất.
- Bo góc vừa phải.
- Hiệu ứng chuyển động nhẹ.
- Không quá nhiều màu sắc.
- Không sử dụng giao diện giống một ứng dụng quản lý tệp thông thường.

Các màn hình chính:

1. Splash Screen.
2. Onboarding.
3. Trang chủ.
4. Danh sách tài liệu.
5. Trình đọc tài liệu.
6. OCR Studio.
7. PDF Studio.
8. Document Scanner.
9. AI Assistant.
10. Office Editor.
11. Convert Studio.
12. File Manager.
13. Lịch sử xử lý.
14. Cài đặt.
15. Tài khoản và gói dịch vụ.

Trang chủ cần có các lối tắt:

- Mở tài liệu.
- Quét tài liệu.
- OCR hình ảnh.
- Chỉnh sửa PDF.
- Chuyển đổi định dạng.
- Hỏi AI.
- Tài liệu gần đây.

Tối ưu cho màn hình điện thoại. Với giao diện chỉnh sửa OCR, có thể dùng chế độ chia đôi, chuyển tab hoặc kéo thanh phân chia để đảm bảo dễ thao tác.

12. KIẾN TRÚC KỸ THUẬT ANDROID

Ưu tiên kiến trúc native Android.

Công nghệ đề xuất:

- Kotlin.
- Jetpack Compose.
- Material 3.
- MVVM hoặc Clean Architecture.
- Coroutines và Flow.
- Hilt hoặc giải pháp Dependency Injection phù hợp.
- Room Database.
- DataStore.
- Android Storage Access Framework.
- WorkManager cho tác vụ nền.
- CameraX cho camera.
- PdfRenderer cho hiển thị PDF.
- ML Kit Text Recognition cho OCR trên thiết bị.
- Tesseract OCR khi cần bổ sung ngôn ngữ hoặc khả năng xử lý.
- PDFBox hoặc thư viện PDF phù hợp cho các thao tác xử lý.
- ONLYOFFICE hoặc Collabora để nghiên cứu khả năng tích hợp Office.
- Các dịch vụ OCR đám mây như Google Cloud Document AI chỉ sử dụng khi cần và khi người dùng đồng ý gửi tài liệu lên máy chủ.

Claude cần kiểm tra giấy phép, điều kiện sử dụng thương mại, khả năng tương thích Android và chi phí của từng thư viện trước khi lựa chọn.

Không đưa thư viện không rõ nguồn gốc vào ứng dụng.

13. KIẾN TRÚC OCR VÀ XỬ LÝ TÀI LIỆU

Thiết kế quy trình xử lý độc lập với giao diện.

Quy trình OCR:

1. Nhận tệp đầu vào.
2. Kiểm tra định dạng.
3. Phân tích số trang.
4. Phát hiện PDF có lớp văn bản hay chỉ có ảnh.
5. Render trang thành ảnh khi cần.
6. Tiền xử lý ảnh.
7. Nhận dạng văn bản.
8. Nhận dạng vị trí từng dòng và đoạn.
9. Nhận dạng cấu trúc bảng.
10. Xây dựng mô hình tài liệu trung gian.
11. Hiển thị nội dung để người dùng chỉnh sửa.
12. Xuất sang định dạng được chọn.

Cần xây dựng mô hình dữ liệu trung gian có thể lưu:

- Nội dung chữ.
- Ngôn ngữ.
- Số trang.
- Tọa độ vùng chữ.
- Đoạn văn.
- Dòng.
- Bảng.
- Hình ảnh.
- Định dạng chữ.
- Thứ tự đọc.
- Độ tin cậy OCR.

Lưu trữ nội dung OCR tách biệt với tệp gốc để tránh làm hỏng tài liệu ban đầu.

14. AI VÀ HẠ TẦNG MÁY CHỦ

Thiết kế AI theo dạng dịch vụ có thể thay đổi nhà cung cấp.

Không khóa toàn bộ ứng dụng vào một mô hình AI duy nhất.

Các tác vụ AI:

- OCR nâng cao.
- Tóm tắt.
- Dịch.
- Hỏi đáp.
- Phân tích.
- Trích xuất dữ liệu.
- Viết lại.

Yêu cầu:

- Có giới hạn dung lượng và số trang.
- Có giới hạn thời gian xử lý.
- Có cơ chế thử lại khi lỗi.
- Có hàng đợi tác vụ.
- Có trạng thái tiến trình.
- Có thông báo khi hoàn thành.
- Có xử lý lỗi mạng.
- Có cơ chế hủy tác vụ.
- Có quản lý chi phí API.

Tác vụ xử lý lớn nên chạy nền hoặc trên máy chủ. Tác vụ OCR cơ bản nên ưu tiên xử lý trực tiếp trên thiết bị để tăng tốc độ và bảo vệ quyền riêng tư.

Không nhúng API Key bí mật vào APK. Các khóa dịch vụ phải được bảo vệ ở phía máy chủ.

15. BẢO MẬT VÀ QUYỀN RIÊNG TƯ

Tài liệu có thể chứa thông tin cá nhân, hợp đồng, giấy tờ và dữ liệu kinh doanh.

Yêu cầu:

- Không tự động tải tài liệu lên máy chủ.
- Ưu tiên xử lý offline khi có thể.
- Thông báo rõ khi cần sử dụng AI/OCR đám mây.
- Yêu cầu sự đồng ý của người dùng trước khi gửi tài liệu.
- Truyền dữ liệu qua HTTPS.
- Không lưu nội dung tài liệu lâu hơn mức cần thiết.
- Có cơ chế xóa dữ liệu.
- Có chính sách quyền riêng tư rõ ràng.
- Không ghi nội dung tài liệu nhạy cảm vào log.
- Bảo vệ dữ liệu tài khoản.
- Không chia sẻ tài liệu cho bên thứ ba nếu không được người dùng cho phép.

16. HIỆU NĂNG VÀ ĐỘ ỔN ĐỊNH

Ứng dụng phải được tối ưu cho điện thoại Android phổ thông và cao cấp.

Yêu cầu:

- Khởi động nhanh.
- Mở tài liệu nhanh.
- Cuộn PDF mượt.
- Không tải toàn bộ tài liệu lớn vào RAM.
- Render trang theo nhu cầu.
- Xử lý OCR nền.
- Có tiến trình phần trăm.
- Không treo giao diện.
- Có thể tiếp tục tác vụ phù hợp sau khi ứng dụng bị đưa xuống nền.
- Có cơ chế phục hồi khi lỗi.
- Hỗ trợ tài liệu nhiều trang.
- Kiểm soát bộ nhớ và pin.

Cần thử nghiệm trên nhiều thiết bị và phiên bản Android khác nhau. Không đưa ra cam kết FPS cố định khi chưa đo thực tế.

17. MÔ HÌNH DỮ LIỆU

Các đối tượng dữ liệu chính:

Document

- id
- name
- originalUri
- mimeType
- fileSize
- pageCount
- createdAt
- updatedAt
- processingStatus
- thumbnailUri

OCRDocument

- id
- documentId
- language
- recognizedText
- pageStructure
- confidence
- createdAt

OCRBlock

- id
- pageNumber
- text
- boundingBox
- confidence
- blockType
- style

ConversionTask

- id
- sourceDocumentId
- outputFormat
- outputUri
- status
- progress
- errorMessage
- createdAt

AITask

- id
- documentId
- taskType
- input
- result
- status
- createdAt

UserSettings

- theme
- language
- defaultExportFormat
- OCRPreferences
- privacyPreferences

18. CẤU TRÚC DỰ ÁN

Claude cần tổ chức mã nguồn rõ ràng, dễ bảo trì và mở rộng.

Đề xuất phân chia:

- app
- core
- data
- domain
- feature_home
- feature_file_manager
- feature_document_viewer
- feature_pdf
- feature_ocr
- feature_scanner
- feature_ai
- feature_office
- feature_converter
- feature_settings
- services_ocr
- services_ai
- services_pdf
- services_conversion

Tách giao diện khỏi xử lý nghiệp vụ. Không viết toàn bộ ứng dụng trong một Activity hoặc một tệp lớn.

19. LỘ TRÌNH PHÁT TRIỂN

Không phát triển tất cả chức năng cùng lúc. Chia thành các giai đoạn có thể kiểm thử.

P0 – Nền tảng ứng dụng

- Khởi tạo dự án Android.
- Giao diện chính.
- File Manager.
- Mở tệp từ điện thoại.
- Nhận diện định dạng.
- PDF Viewer.
- Lưu lịch sử.

P1 – OCR Studio

- Quét ảnh.
- OCR tiếng Việt và tiếng Anh.
- OCR PDF scan.
- Hiển thị văn bản nhận dạng.
- Chỉnh sửa trực tiếp.
- Xuất TXT, DOCX và PDF.
- Xem trước kết quả.

P2 – PDF Studio và Convert Studio

- Chỉnh sửa PDF.
- Tách và gộp PDF.
- Nén PDF.
- Chuyển đổi định dạng.
- Quản lý trang.
- Xuất tài liệu.

P3 – AI Assistant

- Tóm tắt.
- Dịch.
- Hỏi đáp tài liệu.
- Viết lại.
- Trích xuất thông tin.
- So sánh tài liệu.

P4 – Office và tính năng nâng cao

- Word Editor.
- Spreadsheet Editor.
- Presentation Viewer/Editor.
- OCR bảng nâng cao.
- Xử lý hàng loạt.
- Đồng bộ đám mây.
- Tài khoản và gói dịch vụ.

20. TIÊU CHUẨN KIỂM THỬ VÀ NGHIỆM THU

Không được đánh giá ứng dụng chỉ dựa trên việc giao diện chạy được.

Phải kiểm thử thực tế:

OCR

- Văn bản tiếng Việt có dấu.
- Văn bản nhiều cột.
- Văn bản nghiêng.
- Văn bản mờ.
- Ảnh chụp nghiêng.
- Hợp đồng nhiều trang.
- Bảng biểu.
- Tài liệu có hình ảnh.
- PDF scan.

PDF

- PDF có lớp văn bản.
- PDF scan.
- PDF nhiều trang.
- PDF dung lượng lớn.
- PDF có bảng và hình ảnh.
- PDF có mật khẩu.

Chuyển đổi

- Kiểm tra nội dung sau chuyển đổi.
- Kiểm tra bố cục.
- Kiểm tra font.
- Kiểm tra bảng.
- Kiểm tra hình ảnh.
- Kiểm tra tiếng Việt.
- Kiểm tra lỗi mất dữ liệu.

Hiệu năng

- Kiểm tra RAM.
- Kiểm tra pin.
- Kiểm tra thời gian OCR.
- Kiểm tra thời gian mở tài liệu.
- Kiểm tra ứng dụng khi mất mạng.
- Kiểm tra khi thiếu dung lượng lưu trữ.

Tiêu chí nghiệm thu quan trọng: không được làm mất hoặc tự ý thay đổi nội dung gốc của người dùng.

21. YÊU CẦU ĐẦU RA CỦA CLAUDE

Claude đóng vai trò Phòng Kỹ thuật, chịu trách nhiệm phân tích, thiết kế kiến trúc, lập trình, kiểm thử và hoàn thiện sản phẩm.

Tôi là người phê duyệt cuối cùng.

Yêu cầu Claude thực hiện theo trình tự:

1. Nghiên cứu các ứng dụng tham khảo.
2. Đánh giá thư viện và công nghệ phù hợp.
3. Đề xuất kiến trúc tổng thể.
4. Lập kế hoạch phát triển chi tiết.
5. Thiết kế giao diện các màn hình.
6. Xây dựng P0 hoàn chỉnh.
7. Kiểm thử và sửa lỗi.
8. Tiếp tục triển khai từng giai đoạn.
9. Hoàn thiện APK cài đặt.
10. Bàn giao mã nguồn đầy đủ và tài liệu kỹ thuật.

Mỗi giai đoạn phải có:

- Danh sách chức năng hoàn thành.
- Chức năng chưa hoàn thành.
- Lỗi đã phát hiện.
- Lỗi đã sửa.
- Hướng dẫn chạy dự án.
- Hướng dẫn kiểm thử.
- APK hoặc bản build khi có thể.
- Báo cáo tiến độ.

Không tạo giao diện giả lập chức năng. Nút nào xuất hiện trên giao diện phải có chức năng thực tế hoặc được đánh dấu rõ là chưa triển khai.

Không sử dụng dữ liệu giả để đánh lừa người dùng rằng OCR, AI hoặc chuyển đổi đã hoạt động.

Nếu một chức năng chưa thể triển khai tốt do giới hạn thư viện hoặc chi phí, phải báo cáo và đề xuất giải pháp thay thế trước khi thực hiện.

22. YÊU CẦU ƯU TIÊN ĐẶC BIỆT

Ba yếu tố quan trọng nhất của VIGO Docs:

THỨ NHẤT: OCR THỰC SỰ TỐT

Đặc biệt là tiếng Việt. Người dùng phải có thể đưa ảnh hoặc PDF scan vào, nhận dạng chữ và chỉnh sửa nội dung ngay trong ứng dụng.

THỨ HAI: GIỮ BỐ CỤC

Sau khi OCR và xuất tài liệu, phải cố gắng giữ nguyên bố cục, bảng biểu, hình ảnh và định dạng. Cần có công cụ xem trước và chỉnh sửa kết quả.

THỨ BA: HỆ SINH THÁI ĐA ĐỊNH DẠNG

Không chỉ là một ứng dụng đọc PDF. VIGO Docs phải hướng đến một trung tâm xử lý tài liệu, có khả năng đọc, chỉnh sửa, chuyển đổi và phân tích nhiều loại tệp.

---

KẾT LUẬN

Hãy xây dựng VIGO Docs thành một ứng dụng xử lý tài liệu chuyên nghiệp, có chất lượng sản phẩm thương mại.

Không chạy theo số lượng tính năng mà bỏ qua chất lượng. Ưu tiên hoàn thiện OCR Studio, PDF Studio và khả năng chuyển đổi tài liệu trước.

Giao diện phải cao cấp, tốc độ tốt, thao tác đơn giản, bảo mật và có khả năng mở rộng lâu dài.

Hãy bắt đầu bằng việc phân tích tính khả thi kỹ thuật, lựa chọn công nghệ, đề xuất kiến trúc và lập kế hoạch P0. Sau khi tôi phê duyệt mới triển khai từng giai đoạn.

Sản phẩm cuối cùng: VIGO Docs – All-in-One Document & AI Workspace.