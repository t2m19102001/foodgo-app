-- 018_reset_code_attempts.sql
--
-- Dem so lan nhap sai theo TUNG ma dat lai mat khau. Gioi han theo IP
-- (authRouter.js) khong chan duoc ke doan ma tu nhieu dia chi mang.

BEGIN;

ALTER TABLE password_reset_codes
  ADD COLUMN failed_attempts integer NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0);

COMMIT;
