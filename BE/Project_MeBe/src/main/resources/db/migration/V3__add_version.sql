-- Optimistic locking (@Version) cho product và [order].
-- Bản ghi cũ bắt đầu từ version 0.
ALTER TABLE product ADD [version] BIGINT NOT NULL CONSTRAINT DF_product_version DEFAULT 0;
ALTER TABLE [order] ADD [version] BIGINT NOT NULL CONSTRAINT DF_order_version DEFAULT 0;
