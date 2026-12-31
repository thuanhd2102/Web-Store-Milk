# Database của Me&Be

Rà ngày 2026-12-31, tính tới migration V11. Bảng nào thuộc module nào thì chỉ module đó được ghi.

## 1. Sơ đồ

Chỉ vẽ các bảng nghiệp vụ. Không vẽ bảng kỹ thuật: `mail_outbox`, `shedlock`, `refresh_token`, `iam_audit`, `flyway_schema_history`.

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

Sơ đồ vẽ quan hệ **đúng ra phải có**. Ở các bảng đời đầu (V1, V2), database chưa bắt buộc điều đó, xem mục 2.

## 2. Chỗ yếu

Các bảng từ V4 về sau có đủ `NOT NULL`, `UNIQUE`, `CHECK`, index. Các bảng đời đầu gần như không có, nên mọi quy tắc đều dựa vào code. Code kiểm tra rồi mới ghi, nên hai request cùng lúc có thể cùng qua bước kiểm tra.

Cột "Đã thử" là ghi thẳng dữ liệu sai vào một database nháp chạy SQL Server.

### Nặng: sai tiền, mất dữ liệu, không dùng được

| # | Chỗ yếu | Lỗi gì sẽ xảy ra | Đã thử | Cách sửa |
|---|---|---|---|---|
| 1 | Xoá hẳn sản phẩm thì sổ kho của nó bị xoá theo (`ON DELETE CASCADE`) | Mất lịch sử nhập xuất, không đối chiếu được. Chỉ gặp với sản phẩm chưa có đơn nào, vì có đơn thì khoá ngoại chặn | Sổ kho còn 0 dòng | Bỏ cascade; đã có sổ kho thì chỉ cho "ngừng bán" |
| 2 | `username` không bắt buộc duy nhất | Hai người đăng ký cùng tên cùng lúc: tìm theo tên ra hai dòng nên **cả hai không đăng nhập được** | Ghi được 2 dòng trùng | `UNIQUE` |
| 3 | `voucher_code` không bắt buộc duy nhất | Hai mã trùng thì tra mã báo lỗi | Ghi được 2 dòng trùng | `UNIQUE` |
| 4 | "Mỗi khách dùng mã một lần" chỉ kiểm tra trước khi trừ lượt | Một khách đặt hai đơn cùng lúc có thể dùng một mã hai lần | Chưa thử, suy ra từ code | Trừ lượt trước (khoá dòng voucher), kiểm tra sau |
| 5 | Tiền là `DECIMAL(10,2)`, tối đa 99.999.999,99 | Đơn từ 100 triệu trở lên không lưu được | Lỗi tràn số | `DECIMAL(19,2)` |

### Vừa: database nhận dữ liệu vô nghĩa

| # | Chỗ yếu | Đã thử | Cách sửa |
|---|---|---|---|
| 6 | Dòng hàng không thuộc đơn nào, số lượng âm, giá âm | Ghi được | `NOT NULL`, `CHECK (quantity > 0)` |
| 7 | `product.quantity` âm. `stock_level.on_hand` thì đã chặn | Ghi được | `CHECK (quantity >= 0)` |
| 8 | Trạng thái đơn, thanh toán là chữ tuỳ ý | Ghi được "Bay lên trời" | `NOT NULL`, `CHECK` theo danh sách |
| 9 | Điểm đánh giá 999. API đã chặn 1–5 | Ghi được | `CHECK (rate BETWEEN 1 AND 5)` |
| 10 | `slug` danh mục là `NVARCHAR(MAX)`, trùng được. Trùng thì mở danh mục báo lỗi | Ghi được | Rút còn `NVARCHAR(200)` rồi `UNIQUE` |
| 11 | Số điện thoại trùng được dù code có kiểm tra | Ghi được | `UNIQUE`, bỏ qua dòng trống |

### Nhẹ bây giờ, nặng khi nhiều dữ liệu: thiếu index

SQL Server **không** tự tạo index cho khoá ngoại. 12 cột khoá ngoại ở các bảng đời đầu đều thiếu.

Đo mở lịch sử mua của một khách, 200.000 đơn và 600.000 dòng hàng:

| | Số trang phải đọc | Thời gian |
|---|---|---|
| Chưa có index | 7.892 | khoảng 30 ms |
| Có index `order(user_id)` và `order_detail(order_id)` | 122 | dưới 1 ms |

Lần đo này dữ liệu nằm sẵn trong bộ nhớ và chỉ có một người dùng, nên 30 ms trông vẫn nhanh. Con số đáng nhìn là số trang: nó tăng theo tổng số đơn của cả shop chứ không theo số đơn của khách đó.

Nên thêm: `order(user_id)`, `order_detail(order_id)`, `order_detail(product_id)`, `payment(order_id)`, `product(subcategory_id)`, `review(product_id)`, `wishlist(product_id)`, `address(user_id)`. Các cột còn lại (`order.voucher_id`, `review.user_id`, `wishlist.user_id`, `subcategory.parent_id`) để sau: ít dòng hoặc ít truy vấn, mà mỗi index đều làm chậm lúc ghi.

## 3. Chỗ nhìn lạ nhưng đúng

- **`order.user_id` trống:** khách vãng lai đặt hàng. Không được đổi thành `NOT NULL`.
- **`order_detail` chép lại tên và giá:** đơn là việc đã xảy ra, sản phẩm đổi thì đơn không được đổi theo.
- **`product.quantity` trùng với `stock_level.on_hand` của kho bán online:** bản chép để trang bán hàng đọc nhanh. Hai chỗ có thể lệch, sẽ gỡ ở mục `stock-owner` trong kế hoạch.

## 4. Quyết định lớn còn mở

**Sản phẩm có size hoặc dung tích không** (400g/900g, bỉm M/L). Nếu có thì tồn kho, giỏ, đơn, giá, lô hạn dùng đều phải trỏ vào từng biến thể thay vì sản phẩm. Hiện đã có 5 bảng trỏ vào `product` ngoài đơn hàng; càng thêm nhiều thì đổi càng khó. Đang nằm ở mục `variants` trong [kế hoạch](../plans/ECOMMERCE_PLAN.md).
