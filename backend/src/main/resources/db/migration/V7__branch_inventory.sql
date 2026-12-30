-- Nhiều cửa hàng, nhiều kho (docs/POS_PLAN.md F1, K1, K3).
-- stock_level là tồn của từng kho; stock_movement là sổ kho, mọi thay đổi tồn đều ghi một dòng.
-- product.quantity = tồn của kho bán online (số web bán được), StockService luôn cập nhật cùng lúc.

CREATE TABLE branch (
    branch_id  INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_branch PRIMARY KEY,
    code       VARCHAR(20)   NOT NULL CONSTRAINT UQ_branch_code UNIQUE,
    name       NVARCHAR(100) NOT NULL,
    address    NVARCHAR(255) NULL,
    phone      VARCHAR(20)   NULL,
    is_active  BIT           NOT NULL CONSTRAINT DF_branch_active DEFAULT 1,
    created_at DATETIME2     NOT NULL CONSTRAINT DF_branch_created DEFAULT SYSDATETIME(),
    [version]  BIGINT        NOT NULL CONSTRAINT DF_branch_version DEFAULT 0
);

-- Nhân viên chỉ làm việc với kho của cửa hàng được gán (trừ người có quyền inventory:scope:all)
CREATE TABLE staff_branch (
    user_id   INT NOT NULL CONSTRAINT FK_staff_branch_user REFERENCES [user] ([user_id]) ON DELETE CASCADE,
    branch_id INT NOT NULL CONSTRAINT FK_staff_branch_branch REFERENCES branch (branch_id),
    CONSTRAINT PK_staff_branch PRIMARY KEY (user_id, branch_id)
);
CREATE INDEX IX_staff_branch_branch ON staff_branch (branch_id);

CREATE TABLE warehouse (
    warehouse_id     INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_warehouse PRIMARY KEY,
    code             VARCHAR(30)   NOT NULL CONSTRAINT UQ_warehouse_code UNIQUE,
    name             NVARCHAR(100) NOT NULL,
    address          NVARCHAR(255) NULL,
    branch_id        INT           NULL CONSTRAINT FK_warehouse_branch REFERENCES branch (branch_id), -- NULL: kho tổng
    is_online_source BIT           NOT NULL CONSTRAINT DF_warehouse_online DEFAULT 0,
    is_active        BIT           NOT NULL CONSTRAINT DF_warehouse_active DEFAULT 1,
    created_at       DATETIME2     NOT NULL CONSTRAINT DF_warehouse_created DEFAULT SYSDATETIME(),
    [version]        BIGINT        NOT NULL CONSTRAINT DF_warehouse_version DEFAULT 0
);
CREATE INDEX IX_warehouse_branch ON warehouse (branch_id);

CREATE TABLE stock_level (
    warehouse_id INT NOT NULL CONSTRAINT FK_stock_level_warehouse REFERENCES warehouse (warehouse_id),
    product_id   INT NOT NULL CONSTRAINT FK_stock_level_product REFERENCES product (product_id) ON DELETE CASCADE,
    on_hand      INT NOT NULL CONSTRAINT DF_stock_level_on_hand DEFAULT 0,
    min_stock    INT NOT NULL CONSTRAINT DF_stock_level_min DEFAULT 0,
    CONSTRAINT PK_stock_level PRIMARY KEY (warehouse_id, product_id),
    CONSTRAINT CK_stock_level_on_hand CHECK (on_hand >= 0)
);
CREATE INDEX IX_stock_level_product ON stock_level (product_id);

CREATE TABLE stock_movement (
    movement_id   BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_movement PRIMARY KEY,
    warehouse_id  INT           NOT NULL CONSTRAINT FK_stock_movement_warehouse REFERENCES warehouse (warehouse_id),
    product_id    INT           NOT NULL CONSTRAINT FK_stock_movement_product REFERENCES product (product_id) ON DELETE CASCADE,
    type          VARCHAR(20)   NOT NULL,
    quantity      INT           NOT NULL,  -- dương: nhập, âm: xuất
    balance_after INT           NOT NULL,
    ref_code      VARCHAR(30)   NULL,      -- mã đơn, mã phiếu
    note          NVARCHAR(255) NULL,
    created_by    INT           NULL,
    created_at    DATETIME2     NOT NULL CONSTRAINT DF_stock_movement_created DEFAULT SYSDATETIME()
);
CREATE INDEX IX_stock_movement_product ON stock_movement (warehouse_id, product_id, movement_id DESC);

CREATE TABLE stock_transfer (
    transfer_id       INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_transfer PRIMARY KEY,
    code              VARCHAR(30)   NOT NULL CONSTRAINT UQ_stock_transfer_code UNIQUE,
    from_warehouse_id INT           NOT NULL CONSTRAINT FK_stock_transfer_from REFERENCES warehouse (warehouse_id),
    to_warehouse_id   INT           NOT NULL CONSTRAINT FK_stock_transfer_to REFERENCES warehouse (warehouse_id),
    status            VARCHAR(20)   NOT NULL,
    note              NVARCHAR(255) NULL,
    receive_note      NVARCHAR(255) NULL,
    created_by        INT           NULL,
    created_at        DATETIME2     NOT NULL CONSTRAINT DF_stock_transfer_created DEFAULT SYSDATETIME(),
    shipped_at        DATETIME2     NULL,
    finished_at       DATETIME2     NULL,
    [version]         BIGINT        NOT NULL CONSTRAINT DF_stock_transfer_version DEFAULT 0,
    CONSTRAINT CK_stock_transfer_two_warehouses CHECK (from_warehouse_id <> to_warehouse_id)
);
CREATE INDEX IX_stock_transfer_status ON stock_transfer (status, transfer_id DESC);

CREATE TABLE stock_transfer_line (
    line_id           INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_transfer_line PRIMARY KEY,
    transfer_id       INT NOT NULL CONSTRAINT FK_stock_transfer_line_transfer REFERENCES stock_transfer (transfer_id) ON DELETE CASCADE,
    product_id        INT NOT NULL CONSTRAINT FK_stock_transfer_line_product REFERENCES product (product_id),
    quantity          INT NOT NULL CONSTRAINT CK_stock_transfer_line_quantity CHECK (quantity > 0),
    received_quantity INT NULL,
    CONSTRAINT UQ_stock_transfer_line UNIQUE (transfer_id, product_id)
);

-- Đơn lấy hàng từ kho nào, để huỷ đơn thì trả đúng kho đó
ALTER TABLE [order] ADD warehouse_id INT NULL CONSTRAINT FK_order_warehouse REFERENCES warehouse (warehouse_id);
GO
-- Đúng một kho cấp hàng cho website
CREATE UNIQUE INDEX UX_warehouse_online ON warehouse (is_online_source) WHERE is_online_source = 1;
GO

-- Dữ liệu đang có: một cửa hàng, một kho, tồn lấy từ product.quantity
INSERT INTO branch (code, name) VALUES ('CH01', N'Cửa hàng chính');
INSERT INTO warehouse (code, name, branch_id, is_online_source)
SELECT 'KHO-CH01', N'Kho Cửa hàng chính', branch_id, 1 FROM branch WHERE code = 'CH01';

UPDATE product SET quantity = 0 WHERE quantity IS NULL OR quantity < 0;

INSERT INTO stock_level (warehouse_id, product_id, on_hand)
SELECT w.warehouse_id, p.product_id, p.quantity FROM product p CROSS JOIN warehouse w;

INSERT INTO stock_movement (warehouse_id, product_id, type, quantity, balance_after, note)
SELECT warehouse_id, product_id, 'OPENING', on_hand, on_hand, N'Tồn đầu kỳ' FROM stock_level WHERE on_hand > 0;

UPDATE [order] SET warehouse_id = (SELECT warehouse_id FROM warehouse WHERE is_online_source = 1);

-- Trước đây ai sửa được sản phẩm thì sửa được số lượng: giữ khả năng đó bằng quyền kho mới.
-- Tên, mô tả sẽ được ghi đè từ code ở lần khởi động đầu.
INSERT INTO iam_permission (code, module, module_name, name, scope, sort_order) VALUES
('inventory:read',      'inventory', N'Kho hàng', N'Xem tồn kho', NULL, 0),
('inventory:adjust',    'inventory', N'Kho hàng', N'Nhập, xuất huỷ, kiểm kê', NULL, 1),
('inventory:transfer',  'inventory', N'Kho hàng', N'Chuyển kho', NULL, 2),
('inventory:scope:all', 'inventory', N'Kho hàng', N'Làm việc với mọi kho', 'all', 3);

INSERT INTO iam_role_permission (role_id, permission_code)
SELECT rp.role_id, p.code
FROM iam_role_permission rp
JOIN iam_permission p ON p.module = 'inventory'
WHERE rp.permission_code = 'product:update';
