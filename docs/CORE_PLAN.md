# Plan dọn lõi BE

Mục tiêu: lõi Spring của `BE/Project_MeBe` đúng, dễ đọc để học, và thêm tính năng mới không phải sửa chéo module.
Làm thẳng trên code đang chạy, không viết lại. Mỗi phần một nhánh, API mà FE đang gọi giữ nguyên trừ chỗ ghi rõ.

## 1. Sửa lỗi (`fix/core-bugs`)

- [x] Job nửa đêm xoá ảnh Cloudinary không kiểm tra ảnh còn dùng hay không. Bỏ job, tên ảnh tải lên không trùng nhau.
- [x] Đổi trạng thái đơn: có bảng chuyển trạng thái hợp lệ; chọn "Đã hủy" thì trả hàng về kho như API huỷ đơn.
- [x] Hoàn đơn: chỉ cho đơn đã giao, trả hàng về kho, không nhận tiền hay dòng hàng từ client.
- [x] Sửa đơn: chỉ sửa địa chỉ và ghi chú; trước đây client đổi được tổng tiền và trạng thái thanh toán.
- [x] Job nửa đêm báo "đã có hàng" khi kho vẫn thiếu.
- [x] Lỗi 500 không để lại log.
- [x] API đánh giá trả nguyên entity `User`, có cả hash mật khẩu; danh sách đánh giá và danh sách chờ hàng lộ email, số điện thoại, đơn hàng của khách khác.
- [x] `GET /category/slug=` với slug lạ trả 500 thay vì báo không tồn tại.

## 2. Ranh giới module (`refactor/module-boundaries`)

Trước đây 11/12 module phụ thuộc vòng vào nhau. Giờ mỗi module chỉ được gọi module nằm **bên phải**:

| Module | Được dùng |
|---|---|
| `shared` | không module nào |
| `notification`, `branch`, `payment`, `voucher`, `user` | `shared` |
| `catalog` | `user` |
| `inventory` | `branch`, `catalog` |
| `order` | `user`, `catalog`, `inventory`, `voucher`, `payment`, `notification` |
| `wishlist` | `user`, `catalog`, `inventory`, `notification` |
| `auth` | `user`, `order`, `notification` |
| `iam` | `user` |

- [x] Module dưới cần báo cho module trên thì phát event hoặc khai báo interface để module trên cài đặt.
- [x] `notification` chỉ biết gửi mail; nội dung mail do module sở hữu dữ liệu soạn.
- [x] Test ArchUnit: đúng bảng trên, không vòng, controller không gọi repository.
- [x] Tách `UserService`: tạo tài khoản (`UserAccountService`), mật khẩu (`PasswordService`), tra cứu và sửa (`UserService`).
- [x] Mapper viết tay thay ModelMapper: sai tên trường là lỗi biên dịch.
- [x] API đổi: thông tin user không còn kèm danh sách đơn (`order`), thay bằng `GET /order/userId={id}`; bỏ `GET /login/check-token` không ai gọi (đưa token lên URL).

## 3. Dịch vụ gọn, dữ liệu trả về trong service (`refactor/service-layer`)

- [x] Service đọc có `@Transactional(readOnly = true)`, service ghi có `@Transactional`; tắt `open-in-view`.
- [x] Trang đơn hàng của admin phân trang ở server.
- [x] Bỏ code chết, `printStackTrace`, `System.out`; tắt in SQL mặc định.
- [x] Sản phẩm ngừng bán không tự mở bán lại khi huỷ đơn hoặc khi job nửa đêm chạy.

## 4. Quan sát hệ thống (`feature/observability`)

- [x] Actuator health check cho Docker; mỗi request có mã, mã đó nằm trong log và header trả về.
- [x] Tài liệu API (OpenAPI / Swagger UI), mặc định tắt, bật bằng biến môi trường.

## 5. Tài liệu học (`docs/learn-spring`)

- [x] `docs/LEARN_SPRING.md`: khái niệm Spring, trỏ tới file thật trong dự án, thứ tự đọc, bài tập.

## 6. Phần còn lại, mỗi việc một nhánh

- [x] `feature/admin-paging`: trang sản phẩm, người dùng và dashboard admin phân trang, tìm kiếm ở server.
- [x] `feature/mail-outbox`: mail ghi vào DB cùng transaction rồi gửi nền, lỗi thì tự thử lại.
- [x] `feature/job-lock`: chạy nhiều instance thì mỗi job chỉ chạy một nơi (ShedLock).
- [x] `feature/refresh-token`: access token ngắn hạn, refresh token trong cookie HttpOnly, đăng xuất thu hồi được.
- [ ] `refactor/java-time`: `Instant` và `LocalDate` thay `java.util.Date`.
- [ ] `refactor/rest-paths`: đường dẫn REST `/api/v1/...`, đường dẫn cũ vẫn chạy.

## Cách kiểm tra

Chạy bản cũ và bản mới trên cùng một bản sao DB, gọi hơn 100 request (đăng ký, OTP, COD, VNPay, huỷ, phiếu kho, mọi API đọc) rồi so từng trường trong kết quả. Khác biệt nào cũng phải nằm trong danh sách ở trên. Kèm unit test, integration test với SQL Server thật và CI.
