-- Mã giao dịch gửi sang cổng thanh toán (VNPay: vnp_TxnRef). Unique: một lần thanh toán chỉ tạo được một đơn,
-- dù cổng gọi lại nhiều lần hoặc URL quay về và IPN tới cùng lúc.
-- Cột mới (không đặt unique lên transaction_reference) vì dữ liệu cũ có thể đã trùng. COD để NULL.
ALTER TABLE payment ADD gateway_txn_ref VARCHAR(50) NULL;
GO
CREATE UNIQUE INDEX UX_payment_gateway_txn_ref ON payment (gateway_txn_ref) WHERE gateway_txn_ref IS NOT NULL;
