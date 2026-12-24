-- Chống đặt trùng khi bấm nhầm 2 lần / mạng chậm gửi lại: cùng Idempotency-Key chỉ ra một đơn.
-- Lưu SHA-256 (hex) của khoá và của nội dung request, không lưu khoá gốc. Đơn cũ và client không gửi khoá để NULL.
ALTER TABLE [order] ADD idempotency_key VARCHAR(64) NULL, idempotency_fingerprint VARCHAR(64) NULL;
GO
CREATE UNIQUE INDEX UX_order_idempotency_key ON [order] (idempotency_key) WHERE idempotency_key IS NOT NULL;
