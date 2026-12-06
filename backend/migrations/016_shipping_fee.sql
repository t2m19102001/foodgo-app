-- 016_shipping_fee.sql
--
-- Phi ship: tinh rule-based tu khoang cach (haversine) giua nha hang va toa
-- do giao hang luc dat don - xem backend/util/shipping.js. Luu snapshot tren
-- orders (khong tinh lai duoc sau do: dia chi co the doi/xoa).
--
-- shipping_fee duoc CONG vao orders.amount (xem orderController.placeOrder),
-- giong cach discount_amount/points_discount_amount da lam - orders.amount
-- van la so tien CUOI CUNG phai tra, gui cho VNPay/ZaloPay.

BEGIN;

ALTER TABLE orders ADD COLUMN shipping_fee bigint NOT NULL DEFAULT 0 CHECK (shipping_fee >= 0);
ALTER TABLE orders ADD COLUMN ship_distance_km double precision CHECK (ship_distance_km IS NULL OR ship_distance_km >= 0);

COMMIT;
