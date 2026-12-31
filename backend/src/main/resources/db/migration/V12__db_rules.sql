-- Database tự chặn dữ liệu sai ở các bảng đời đầu. Vì sao từng cái: docs/guides/DATABASE.md mục 2.
-- Dữ liệu đang có vi phạm (vd. hai username trùng) thì migration dừng và báo rõ dòng nào, app không khởi động.
-- Cố ý không tự sửa: gộp hay xoá tài khoản nào là việc người phải quyết.

-- 1. Tiền: DECIMAL(10,2) không chứa được đơn từ 100 triệu
ALTER TABLE product ALTER COLUMN price DECIMAL(19, 2) NOT NULL;
ALTER TABLE product ALTER COLUMN sale_price DECIMAL(19, 2) NULL;
ALTER TABLE voucher ALTER COLUMN discount_value DECIMAL(19, 2) NOT NULL;
ALTER TABLE voucher ALTER COLUMN cost DECIMAL(19, 2) NULL;
ALTER TABLE voucher ALTER COLUMN minimum_apply DECIMAL(19, 2) NULL;
ALTER TABLE voucher ALTER COLUMN max_discount DECIMAL(19, 2) NULL;
ALTER TABLE [order] ALTER COLUMN total_amount DECIMAL(19, 2) NOT NULL;
ALTER TABLE [order] ALTER COLUMN subtotal DECIMAL(19, 2) NULL;
ALTER TABLE [order] ALTER COLUMN discount_amount DECIMAL(19, 2) NULL;
ALTER TABLE [order] ALTER COLUMN shipping_fee DECIMAL(19, 2) NULL;
ALTER TABLE order_detail ALTER COLUMN price DECIMAL(19, 2) NOT NULL;
ALTER TABLE order_detail ALTER COLUMN sale_price DECIMAL(19, 2) NULL;
ALTER TABLE payment ALTER COLUMN amount DECIMAL(19, 2) NOT NULL;
ALTER TABLE wishlist ALTER COLUMN total_amount DECIMAL(19, 2) NULL;
GO

-- 2. Cột bắt buộc. order.user_id vẫn được trống: khách vãng lai.
-- Dòng thanh toán mẫu ở V2 thiếu trạng thái: lấy theo đơn của nó.
UPDATE p SET payment_status = o.payment_status
FROM payment p JOIN [order] o ON o.order_id = p.order_id WHERE p.payment_status IS NULL;
GO
ALTER TABLE order_detail ALTER COLUMN order_id INT NOT NULL;
ALTER TABLE order_detail ALTER COLUMN product_id INT NOT NULL;
ALTER TABLE order_detail ALTER COLUMN quantity INT NOT NULL;
ALTER TABLE [order] ALTER COLUMN [status] NVARCHAR(50) NOT NULL;
ALTER TABLE [order] ALTER COLUMN payment_status NVARCHAR(50) NOT NULL;
ALTER TABLE [order] ALTER COLUMN order_type NVARCHAR(50) NOT NULL;
ALTER TABLE payment ALTER COLUMN order_id INT NOT NULL;
ALTER TABLE payment ALTER COLUMN payment_type NVARCHAR(50) NOT NULL;
ALTER TABLE payment ALTER COLUMN payment_status NVARCHAR(50) NOT NULL;
ALTER TABLE product ALTER COLUMN subcategory_id INT NOT NULL;
ALTER TABLE product ALTER COLUMN [name] NVARCHAR(255) NOT NULL;
ALTER TABLE product ALTER COLUMN quantity INT NOT NULL;
ALTER TABLE product ALTER COLUMN [status] NVARCHAR(50) NOT NULL;
ALTER TABLE category ALTER COLUMN slug NVARCHAR(255) NOT NULL;
ALTER TABLE subcategory ALTER COLUMN parent_id INT NOT NULL;
ALTER TABLE subcategory ALTER COLUMN slug NVARCHAR(255) NOT NULL;
ALTER TABLE voucher ALTER COLUMN voucher_code NVARCHAR(50) NOT NULL;
ALTER TABLE voucher ALTER COLUMN discount_type NVARCHAR(50) NOT NULL;
ALTER TABLE voucher ALTER COLUMN quantity INT NOT NULL;
ALTER TABLE review ALTER COLUMN [user_id] INT NOT NULL;
ALTER TABLE review ALTER COLUMN product_id INT NOT NULL;
ALTER TABLE review ALTER COLUMN rate INT NOT NULL;
ALTER TABLE wishlist ALTER COLUMN [user_id] INT NOT NULL;
ALTER TABLE wishlist ALTER COLUMN product_id INT NOT NULL;
ALTER TABLE [address] ALTER COLUMN [user_id] INT NOT NULL;
GO

-- 3. Giá trị phải có nghĩa. Thêm trạng thái mới trong enum thì phải kèm migration sửa CHECK tương ứng.
-- order_code đang có UNIQUE nên không đổi được thành NOT NULL trực tiếp, dùng CHECK thay.
ALTER TABLE [order] ADD
    CONSTRAINT CK_order_code CHECK (order_code IS NOT NULL),
    CONSTRAINT CK_order_total CHECK (total_amount >= 0),
    CONSTRAINT CK_order_status CHECK ([status] IN (N'Chờ xác nhận', N'Đang được xử lý', N'Đang thanh toán',
        N'Đang giao', N'Đã giao', N'Đã hủy', N'Hoàn trả')),
    CONSTRAINT CK_order_payment_status CHECK (payment_status IN (N'Chưa thanh toán', N'Đã thanh toán', N'Hủy thanh toán')),
    CONSTRAINT CK_order_type CHECK (order_type IN (N'COD', N'VNPay', N'Online'));
ALTER TABLE order_detail ADD
    CONSTRAINT CK_order_detail_quantity CHECK (quantity > 0),
    CONSTRAINT CK_order_detail_price CHECK (price >= 0 AND sale_price >= 0);
ALTER TABLE payment ADD
    CONSTRAINT CK_payment_amount CHECK (amount >= 0),
    CONSTRAINT CK_payment_status CHECK (payment_status IN (N'Chưa thanh toán', N'Đã thanh toán', N'Hủy thanh toán')),
    CONSTRAINT CK_payment_type CHECK (payment_type IN (N'COD', N'VNPay', N'Online'));
ALTER TABLE product ADD
    CONSTRAINT CK_product_quantity CHECK (quantity >= 0),
    CONSTRAINT CK_product_price CHECK (price >= 0 AND sale_price >= 0),
    CONSTRAINT CK_product_status CHECK ([status] IN (N'Còn hàng', N'Hết hàng', N'Không còn bán'));
ALTER TABLE voucher ADD CONSTRAINT CK_voucher_quantity CHECK (quantity >= 0);
ALTER TABLE review ADD CONSTRAINT CK_review_rate CHECK (rate BETWEEN 1 AND 5);
ALTER TABLE wishlist ADD CONSTRAINT CK_wishlist_status CHECK ([status] IN (N'Chờ thông báo', N'Đã có hàng'));
GO

-- 4. Không trùng. Tên các index này được dùng để báo lỗi cho người dùng (DuplicateKeys.java).
CREATE UNIQUE INDEX UX_user_username ON [user] (username) WHERE username IS NOT NULL AND username <> '';
CREATE UNIQUE INDEX UX_user_phone ON [user] (phone) WHERE phone IS NOT NULL AND phone <> '';
CREATE UNIQUE INDEX UX_voucher_code ON voucher (voucher_code);
CREATE UNIQUE INDEX UX_category_slug ON category (slug);
CREATE UNIQUE INDEX UX_subcategory_slug ON subcategory (slug);
GO

-- 5. Xoá sản phẩm không được xoá theo sổ kho
ALTER TABLE stock_movement DROP CONSTRAINT FK_stock_movement_product;
ALTER TABLE stock_movement ADD CONSTRAINT FK_stock_movement_product FOREIGN KEY (product_id) REFERENCES product (product_id);
GO

-- 6. SQL Server không tự tạo index cho khoá ngoại
CREATE INDEX IX_order_user ON [order] ([user_id]);
CREATE INDEX IX_order_detail_order ON order_detail (order_id);
CREATE INDEX IX_order_detail_product ON order_detail (product_id);
CREATE INDEX IX_payment_order ON payment (order_id);
CREATE INDEX IX_product_subcategory ON product (subcategory_id);
CREATE INDEX IX_review_product ON review (product_id);
CREATE INDEX IX_wishlist_product ON wishlist (product_id);
CREATE INDEX IX_address_user ON [address] ([user_id]);
GO
