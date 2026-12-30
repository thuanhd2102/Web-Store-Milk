-- Phân quyền động (module iam). Xem docs/BE_EXTENSIBILITY_PLAN.md mục 4.
-- Code chỉ biết permission; role, quyền của role và role của user là dữ liệu, admin sửa trên giao diện.

-- Danh sách quyền: app tự đồng bộ lúc khởi động từ các bean PermissionProvider.
-- Quyền bị xoá khỏi code không bị xoá ở đây mà chuyển is_active = 0 (giữ lịch sử, audit).
CREATE TABLE iam_permission (
    code         VARCHAR(100)  NOT NULL CONSTRAINT PK_iam_permission PRIMARY KEY,
    module       VARCHAR(50)   NOT NULL,
    module_name  NVARCHAR(100) NOT NULL,
    name         NVARCHAR(100) NOT NULL,
    description  NVARCHAR(255) NULL,
    scope        VARCHAR(10)   NULL,                 -- own / all / NULL
    sort_order   INT           NOT NULL CONSTRAINT DF_iam_permission_sort DEFAULT 0,
    is_active    BIT           NOT NULL CONSTRAINT DF_iam_permission_active DEFAULT 1,
    synced_at    DATETIME2     NOT NULL CONSTRAINT DF_iam_permission_synced DEFAULT SYSDATETIME()
);
CREATE INDEX IX_iam_permission_module ON iam_permission (module, sort_order);

CREATE TABLE iam_role (
    role_id        INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_iam_role PRIMARY KEY,
    code           VARCHAR(50)   NOT NULL CONSTRAINT UQ_iam_role_code UNIQUE,
    name           NVARCHAR(100) NOT NULL,
    description    NVARCHAR(255) NULL,
    is_system      BIT NOT NULL CONSTRAINT DF_iam_role_system DEFAULT 0,  -- không xoá, không đổi code
    is_super_admin BIT NOT NULL CONSTRAINT DF_iam_role_super DEFAULT 0,   -- tự có mọi quyền, kể cả quyền mới thêm
    created_at     DATETIME2 NOT NULL CONSTRAINT DF_iam_role_created DEFAULT SYSDATETIME(),
    updated_at     DATETIME2 NULL,
    [version]      BIGINT NOT NULL CONSTRAINT DF_iam_role_version DEFAULT 0
);

CREATE TABLE iam_role_permission (
    role_id         INT          NOT NULL CONSTRAINT FK_iam_rp_role REFERENCES iam_role (role_id) ON DELETE CASCADE,
    permission_code VARCHAR(100) NOT NULL CONSTRAINT FK_iam_rp_permission REFERENCES iam_permission (code) ON DELETE CASCADE,
    CONSTRAINT PK_iam_role_permission PRIMARY KEY (role_id, permission_code)
);
CREATE INDEX IX_iam_rp_permission ON iam_role_permission (permission_code);

-- Một user có nhiều role. Thay cho cột [user].[role] (cột cũ giữ lại tạm thời cho FE hiển thị).
CREATE TABLE iam_user_role (
    user_id     INT NOT NULL CONSTRAINT FK_iam_ur_user REFERENCES [user] ([user_id]) ON DELETE CASCADE,
    role_id     INT NOT NULL CONSTRAINT FK_iam_ur_role REFERENCES iam_role (role_id),
    assigned_at DATETIME2 NOT NULL CONSTRAINT DF_iam_ur_assigned DEFAULT SYSDATETIME(),
    assigned_by INT NULL,
    CONSTRAINT PK_iam_user_role PRIMARY KEY (user_id, role_id)
);
CREATE INDEX IX_iam_ur_role ON iam_user_role (role_id);

CREATE TABLE iam_audit (
    audit_id      BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_iam_audit PRIMARY KEY,
    actor_user_id INT          NULL,
    action        VARCHAR(40)  NOT NULL,
    target_type   VARCHAR(20)  NOT NULL,
    target_id     VARCHAR(50)  NOT NULL,
    detail        NVARCHAR(MAX) NULL,
    created_at    DATETIME2 NOT NULL CONSTRAINT DF_iam_audit_created DEFAULT SYSDATETIME()
);
CREATE INDEX IX_iam_audit_created ON iam_audit (created_at DESC);
CREATE INDEX IX_iam_audit_target ON iam_audit (target_type, target_id);

-- Quyền ban đầu (để gán cho role mặc định). Tên/mô tả sẽ được ghi đè từ code ở lần khởi động đầu.
INSERT INTO iam_permission (code, module, module_name, name, scope, sort_order) VALUES
('category:manage',     'catalog', N'Sản phẩm & danh mục', N'Quản lý danh mục', NULL, 0),
('product:create',      'catalog', N'Sản phẩm & danh mục', N'Tạo sản phẩm', NULL, 1),
('product:update',      'catalog', N'Sản phẩm & danh mục', N'Sửa sản phẩm', NULL, 2),
('product:delete',      'catalog', N'Sản phẩm & danh mục', N'Xoá sản phẩm', NULL, 3),
('review:create',       'catalog', N'Sản phẩm & danh mục', N'Viết đánh giá', NULL, 4),
('review:manage:own',   'catalog', N'Sản phẩm & danh mục', N'Sửa/xoá đánh giá của mình', 'own', 5),
('review:manage:all',   'catalog', N'Sản phẩm & danh mục', N'Kiểm duyệt đánh giá', 'all', 6),
('order:read:own',      'order',   N'Đơn hàng', N'Xem đơn của mình', 'own', 0),
('order:read:all',      'order',   N'Đơn hàng', N'Xem mọi đơn hàng', 'all', 1),
('order:cancel:own',    'order',   N'Đơn hàng', N'Huỷ đơn của mình', 'own', 2),
('order:cancel:all',    'order',   N'Đơn hàng', N'Huỷ mọi đơn hàng', 'all', 3),
('order:update',        'order',   N'Đơn hàng', N'Cập nhật đơn hàng', NULL, 4),
('order:refund',        'order',   N'Đơn hàng', N'Hoàn tiền', NULL, 5),
('user:read:all',       'user',    N'Người dùng', N'Xem mọi người dùng', 'all', 0),
('address:manage:own',  'user',    N'Người dùng', N'Quản lý địa chỉ của mình', 'own', 6),
('voucher:manage',      'voucher', N'Khuyến mãi', N'Quản lý voucher', NULL, 0);

-- Role hệ thống, tương ứng 4 giá trị cũ của [user].[role].
INSERT INTO iam_role (code, name, description, is_system, is_super_admin) VALUES
('SUPER_ADMIN', N'Quản trị viên cao nhất', N'Có mọi quyền, kể cả quyền mới thêm sau này', 1, 1),
('STAFF',       N'Nhân viên',              N'Quản lý sản phẩm, đơn hàng, voucher', 1, 0),
('MEMBER',      N'Thành viên',             N'Khách hàng có tài khoản', 1, 0),
('GUEST',       N'Khách vãng lai',         N'Khách đặt hàng không đăng ký', 1, 0);

INSERT INTO iam_role_permission (role_id, permission_code)
SELECT r.role_id, p.code
FROM iam_role r
JOIN (VALUES
    ('STAFF', 'category:manage'), ('STAFF', 'product:create'), ('STAFF', 'product:update'),
    ('STAFF', 'product:delete'), ('STAFF', 'review:manage:all'), ('STAFF', 'order:read:all'),
    ('STAFF', 'order:cancel:all'), ('STAFF', 'order:update'), ('STAFF', 'order:refund'),
    ('STAFF', 'voucher:manage'), ('STAFF', 'user:read:all'),
    ('MEMBER', 'review:create'), ('MEMBER', 'review:manage:own'),
    ('MEMBER', 'order:read:own'), ('MEMBER', 'order:cancel:own'), ('MEMBER', 'address:manage:own'),
    ('GUEST', 'order:read:own'), ('GUEST', 'order:cancel:own'), ('GUEST', 'address:manage:own')
) AS g (role_code, permission_code) ON g.role_code = r.code
JOIN iam_permission p ON p.code = g.permission_code;

-- Chép role cũ của user sang bảng mới.
INSERT INTO iam_user_role (user_id, role_id)
SELECT u.[user_id], r.role_id
FROM [user] u
JOIN iam_role r ON r.code = CASE LOWER(LTRIM(RTRIM(u.[role])))
        WHEN 'admin'  THEN 'SUPER_ADMIN'
        WHEN 'staff'  THEN 'STAFF'
        WHEN 'member' THEN 'MEMBER'
        WHEN 'guest'  THEN 'GUEST'
    END;
