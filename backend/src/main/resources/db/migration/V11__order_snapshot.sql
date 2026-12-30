-- Đơn hàng tự giữ những gì khách đã thấy lúc mua: admin đổi tên, ảnh, voucher về sau không làm đổi đơn cũ.
ALTER TABLE order_detail ADD product_name NVARCHAR(255) NULL, product_image NVARCHAR(MAX) NULL;
ALTER TABLE [order] ADD voucher_code NVARCHAR(50) NULL, subtotal DECIMAL(10, 2) NULL,
    discount_amount DECIMAL(10, 2) NULL, shipping_fee DECIMAL(10, 2) NULL;
GO
-- Đơn cũ: tên lúc mua đã mất, lấy tên hiện tại là gần đúng nhất.
UPDATE d SET product_name = p.[name], product_image = p.images
FROM order_detail d JOIN product p ON p.product_id = d.product_id;
UPDATE order_detail SET product_name = N'(không còn thông tin)' WHERE product_name IS NULL;

UPDATE o SET voucher_code = v.voucher_code FROM [order] o JOIN voucher v ON v.voucher_id = o.voucher_id;

-- Tiền: chỉ điền khi các dòng hàng khớp với tổng đã thu. Đơn không khớp để NULL (không rõ) thay vì bịa số.
UPDATE o SET subtotal = s.amount, discount_amount = s.amount - o.total_amount, shipping_fee = 0
FROM [order] o JOIN (
    SELECT order_id, SUM(quantity * CASE WHEN sale_price > 0 THEN sale_price ELSE price END) AS amount
    FROM order_detail GROUP BY order_id
) s ON s.order_id = o.order_id
WHERE s.amount = o.total_amount OR (o.voucher_id IS NOT NULL AND s.amount > o.total_amount);
GO
ALTER TABLE order_detail ALTER COLUMN product_name NVARCHAR(255) NOT NULL;
