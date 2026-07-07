-- ============================================================
-- V11: Hoàn thiện schema cho tính năng Voucher
-- ============================================================

-- 1. Thêm cột created_at vào bảng vouchers
ALTER TABLE `vouchers`
    ADD COLUMN `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- 3. Thêm cột discount_amount vào bảng orders
ALTER TABLE `orders`
    ADD COLUMN `discount_amount` decimal(18,2) DEFAULT NULL;
