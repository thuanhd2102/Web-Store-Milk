-- Phiên đăng nhập. Chỉ lưu SHA-256 của token: lộ bảng này cũng không đăng nhập được.
-- family_id: mọi token đổi ra từ cùng một lần đăng nhập, thu hồi cả nhóm khi đăng xuất hoặc nghi bị đánh cắp.
CREATE TABLE refresh_token (
    token_id   BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_refresh_token PRIMARY KEY,
    user_id    INT         NOT NULL CONSTRAINT FK_refresh_token_user REFERENCES [user] ([user_id]) ON DELETE CASCADE,
    family_id  VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL CONSTRAINT UQ_refresh_token_hash UNIQUE,
    created_at DATETIME2   NOT NULL,
    expires_at DATETIME2   NOT NULL,
    used_at    DATETIME2   NULL,
    revoked_at DATETIME2   NULL
);
CREATE INDEX IX_refresh_token_family ON refresh_token (family_id);
CREATE INDEX IX_refresh_token_user ON refresh_token (user_id);
