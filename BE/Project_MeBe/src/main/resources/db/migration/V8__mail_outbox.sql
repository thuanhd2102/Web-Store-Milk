-- Hộp thư đi: mail được ghi cùng transaction với nghiệp vụ, MailOutboxDispatcher gửi nền và thử lại khi lỗi.
-- Không lưu mail chứa OTP hay mật khẩu tạm (những mail đó gửi thẳng).
CREATE TABLE mail_outbox (
    mail_id         BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_mail_outbox PRIMARY KEY,
    recipient       NVARCHAR(255) NOT NULL,
    subject         NVARCHAR(255) NOT NULL,
    body            NVARCHAR(MAX) NOT NULL,
    [status]        VARCHAR(10)   NOT NULL CONSTRAINT CK_mail_outbox_status CHECK ([status] IN ('PENDING', 'SENT', 'FAILED')),
    attempts        INT           NOT NULL CONSTRAINT DF_mail_outbox_attempts DEFAULT 0,
    next_attempt_at DATETIME2     NOT NULL,
    last_error      NVARCHAR(500) NULL,
    created_at      DATETIME2     NOT NULL,
    sent_at         DATETIME2     NULL
);
-- Chỉ mail đang chờ mới được quét
CREATE INDEX IX_mail_outbox_due ON mail_outbox (next_attempt_at) WHERE [status] = 'PENDING';
