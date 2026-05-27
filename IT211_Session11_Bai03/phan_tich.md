# BÀI LÀM: KIỂM THỬ CÁC KỊCH BẢN PHỨC TẠP CHO GIỎ HÀNG

## PHẦN 1: PHÂN TÍCH LOGIC KỊCH BẢN ĐA NGƯỜI DÙNG (CONCURRENCY SCENARIO)

### 1. Mô tả kịch bản lỗi giả định
- **Bước 1:** Sản phẩm X ban đầu có tồn kho là **8**. Người dùng A thêm X vào giỏ hàng với số lượng **5** (Hợp lệ vì 5 <= 8). Lúc này Giỏ hàng A ghi nhận: `Quantity = 5`. Tồn kho thực tế của hệ thống vẫn là **8** vì người dùng A chưa thanh toán.
- **Bước 2:** Người dùng B vào mua hàng, chọn mua **3** sản phẩm X và bấm **Thanh toán thành công**. Hệ thống trừ tồn kho thực tế của X xuống còn: `8 - 3 = 5`.
- **Bước 3:** Người dùng A quay lại giỏ hàng của mình, cố gắng cập nhật số lượng sản phẩm X từ **5 lên 7**.

### 2. Những điểm tiềm ẩn gây lỗi trong ShoppingCartService
Nếu hệ thống không được thiết kế chặt chẽ và kiểm thử kỹ lưỡng, các lỗi logic và hành vi không mong muốn sau sẽ xảy ra:

- **Lỗi Overselling (Bán vượt tồn kho thực tế):** Nếu tại Bước 3, `ShoppingCartService` chỉ lấy số lượng tăng thêm là `7 - 5 = 2`, sau đó so sánh `2 <= 5` (số lượng tăng thêm nhỏ hơn hoặc bằng tồn kho hiện tại) rồi cho phép cập nhật. Khi đó, giỏ hàng người dùng A có số lượng là 7, nhưng tồn kho thực tế chỉ còn 5. Đến khi người dùng A thanh toán, hệ thống sẽ rơi vào trạng thái âm kho hoặc không có hàng để giao.
- **Lỗi Cache/Dữ liệu cũ (Stale Data):** Nếu Service lấy thông tin sản phẩm X từ một bản lưu tạm (Cache) hoặc Session đã tạo từ Bước 1 (lúc tồn kho vẫn là 8) mà không thực hiện gọi `productRepository.findById()` để lấy dữ liệu thời gian thực (Real-time), hệ thống sẽ phê duyệt cho người dùng A tăng lên 7 (vì nghĩ kho vẫn còn 8).
- **Hành vi không rõ ràng đối với người dùng (Poor UX):**
  Hệ thống đột ngột ném ra một lỗi hệ thống (như `NullPointerException` hoặc lỗi Database `ConstraintViolation`) thay vì ném ra một lỗi nghiệp vụ tường minh (ví dụ: *"Số lượng sản phẩm trong giỏ vượt quá tồn kho hiện có (Tối đa: 5)"*), khiến người dùng không biết phải xử lý thế nào.

### 3. Giải pháp thiết kế bắt buộc áp dụng trong code
- Mỗi lần `addProductToCart` hoặc `updateProductQuantity`, hệ thống **bắt buộc phải truy vấn lại DB** để lấy giá hiện hành và số lượng tồn kho mới nhất của sản phẩm.
- Điều kiện kiểm tra phải luôn là: `Tổng số lượng yêu cầu mới (newQuantity) <= Tồn kho hiện tại trong DB (currentInventory)`.