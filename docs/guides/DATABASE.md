# Database của Me&Be

Tính tới migration V13 (2027-01-01). Bảng nào thuộc module nào thì chỉ module đó được ghi.

## 1. Sơ đồ

Chỉ vẽ các bảng nghiệp vụ. Không vẽ bảng kỹ thuật: `mail_outbox`, `EVENT_PUBLICATION`, `shedlock`, `refresh_token`, `iam_audit`, `flyway_schema_history`.

```mermaid
erDiagram
    category ||--o{ subcategory : "có"
    subcategory ||--o{ product : "chứa"

    user |o--o{ order : "đặt (khách vãng lai: trống)"
    voucher |o--o{ order : "giảm giá"
    order ||--|{ order_detail : "gồm"
    product ||--o{ order_detail : "được mua"
    order ||--o{ payment : "trả tiền"
    warehouse |o--o{ order : "xuất hàng"

    branch |o--o{ warehouse : "có (kho tổng: trống)"
    warehouse ||--o{ stock_level : "đang có"
    product ||--o{ stock_level : "tồn"
    warehouse ||--o{ stock_movement : "sổ kho"
    product ||--o{ stock_movement : "nhập xuất"
    warehouse ||--o{ stock_transfer : "chuyển đi, nhận về"
    stock_transfer ||--|{ stock_transfer_line : "gồm"
    product ||--o{ stock_transfer_line : "hàng chuyển"

    user ||--o{ address : "có"
    user ||--o{ review : "viết"
    product ||--o{ review : "được đánh giá"
    user ||--o{ wishlist : "chờ hàng"
    product ||--o{ wishlist : "được chờ"
    user ||--o{ iam_user_role : "giữ"
    iam_role ||--o{ iam_user_role : "được gán"
    iam_role ||--o{ iam_role_permission : "gồm"
    iam_permission ||--o{ iam_role_permission : "thuộc"
    user ||--o{ staff_branch : "làm ở"
    branch ||--o{ staff_branch : "có nhân viên"
```

| Module | Bảng |
|---|---|
| `catalog` | category, subcategory, product, review |
| `order` | order, order_detail |
| `payment` | payment |
| `voucher` | voucher |
| `inventory` | warehouse, stock_level, stock_movement, stock_transfer, stock_transfer_line |
| `branch` | branch, staff_branch |
| `user` | user, address |
| `iam` | iam_* |
| `wishlist` | wishlist |

## 2. Các chỗ yếu đã sửa (V12)

Các bảng từ V4 về sau có đủ `NOT NULL`, `UNIQUE`, `CHECK`, index. Các bảng đời đầu (V1, V2) gần như không có, mọi quy tắc đều dựa vào code. Code kiểm tra rồi mới ghi, nên hai request cùng lúc có thể cùng qua bước kiểm tra. V12 đưa các quy tắc đó xuống database; code vẫn kiểm tra trước để báo lỗi dễ hiểu.

| # | Lỗi từng xảy ra (đã tái hiện bằng test trên SQL Server) | Cách sửa |
|---|---|---|
| 1 | Xoá hẳn sản phẩm chưa có đơn thì sổ kho của nó mất theo | Bỏ `ON DELETE CASCADE`. Có sổ kho, đơn hoặc đánh giá thì API trả 409 và nhắc chuyển sang "Không còn bán" |
| 2 | Hai người đăng ký cùng `username` cùng lúc: cả hai tạo được, sau đó tìm theo tên ra nhiều dòng nên không ai đăng nhập được | Unique index, bỏ qua dòng trống. Số điện thoại cũng vậy |
| 3 | Hai voucher trùng mã | Unique index |
| 4 | Một khách đặt 6 đơn cùng lúc, cả 6 đơn đều được giảm bằng mã chỉ dùng một lần | Trừ lượt trước (khoá dòng voucher), rồi hỏi lại "đã dùng chưa" |
| 5 | Đơn từ 100 triệu trở lên không lưu được | Tiền là `DECIMAL(19,2)` |
| 6 | Dòng hàng không thuộc đơn nào, số lượng âm, tồn âm, điểm đánh giá 999, trạng thái tuỳ ý | `NOT NULL` và `CHECK` |
| 7 | Hai danh mục trùng đường dẫn thì mở danh mục báo lỗi | `slug` rút còn 255 ký tự rồi thêm unique index |
| 8 | Khoá ngoại không có index | Thêm 8 index |

**Khi thêm quy tắc mới:**

- Thêm một trạng thái vào enum thì phải kèm migration sửa `CHECK` tương ứng. Quên thì test `statusChecks_acceptEveryEnumLabel` đỏ.
- Unique index mới muốn có thông báo riêng thì thêm tên vào `DuplicateKeys.java`. Không thêm thì người dùng thấy câu "tải lại và thử lại".
- Migration dừng nếu dữ liệu đang vi phạm, không tự gộp hay xoá. Cần xem rồi sửa tay dữ liệu, sau đó chạy lại.

### Index: đo được gì

Mở lịch sử mua của một khách, 200.000 đơn và 600.000 dòng hàng:

| | Số trang phải đọc | Thời gian |
|---|---|---|
| Chưa có index | 7.892 | khoảng 30 ms |
| Có index `order(user_id)` và `order_detail(order_id)` | 122 | dưới 1 ms |

Lần đo này dữ liệu nằm sẵn trong bộ nhớ và chỉ có một người dùng, nên 30 ms trông vẫn nhanh. Con số đáng nhìn là số trang: nó tăng theo tổng số đơn của cả shop chứ không theo số đơn của khách đó.

Bốn khoá ngoại chưa đánh index: `order.voucher_id`, `review.user_id`, `wishlist.user_id`, `subcategory.parent_id`. Ít dòng hoặc ít truy vấn, mà mỗi index đều làm chậm lúc ghi.

## 3. Chỗ nhìn lạ nhưng đúng

- **`order.user_id` trống:** khách vãng lai đặt hàng. Không được đổi thành `NOT NULL`.
- **`order_detail` chép lại tên và giá:** đơn là việc đã xảy ra, sản phẩm đổi thì đơn không được đổi theo.
- **`product.quantity` trùng với `stock_level.on_hand` của kho bán online:** bản chép để trang bán hàng đọc nhanh. Hai chỗ có thể lệch, sẽ gỡ ở mục `stock-owner` trong kế hoạch.

## 4. Quyết định lớn còn mở

**Sản phẩm có size hoặc dung tích không** (400g/900g, bỉm M/L). Nếu có thì tồn kho, giỏ, đơn, giá, lô hạn dùng đều phải trỏ vào từng biến thể thay vì sản phẩm. Hiện đã có 5 bảng trỏ vào `product` ngoài đơn hàng; càng thêm nhiều thì đổi càng khó. Đang nằm ở mục `variants` trong [kế hoạch](../plans/ECOMMERCE_PLAN.md).
