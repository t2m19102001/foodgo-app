-- 014_loyalty.sql
--
-- Diem thuong (loyalty points): tich diem khi don chuyen sang "delivered",
-- doi diem lay giam gia luc dat hang. Quy doi co dinh, xem backend/util/loyalty.js:
-- - Tich: 1 diem / 10.000d thanh toan thuc te (sau voucher neu co).
-- - Doi: 1 diem = 500d giam gia.
--
-- loyalty_accounts la "so du" (lock FOR UPDATE theo user_id khi tich/doi diem -
-- xem backend/controllers/orderController.js, giong tinh than lockVoucherByCode).
-- loyalty_transactions la ledger append-only, nguon chan ly duy nhat - so du
-- tren loyalty_accounts chi la snapshot de doc nhanh, luon khop voi tong cac
-- dong ledger vi moi lan doi/tich deu cap nhat ca hai trong CUNG mot cau lenh
-- (xem db/loyalty.js).
--
-- Ba partial unique index duoi day chan ghi trung MOT LOAI giao dich cho MOT
-- don: 1 don chi duoc tich diem dung 1 lan (khi chuyen sang delivered - trang
-- thai nay la terminal, khong co duong quay lai nen khong can lo tich lai),
-- doi diem dung 1 lan (luc dat hang), hoan diem dung 1 lan (khi don bi huy ma
-- truoc do co doi diem).

BEGIN;

CREATE TABLE loyalty_accounts (
  user_id       uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  points_balance integer NOT NULL DEFAULT 0 CHECK (points_balance >= 0),
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE TRIGGER loyalty_accounts_updated_at BEFORE UPDATE ON loyalty_accounts
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE loyalty_transactions (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id       uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  order_id      uuid REFERENCES orders(id) ON DELETE CASCADE,
  type          text NOT NULL CHECK (type IN ('earn', 'redeem', 'refund')),
  -- earn/refund: duong. redeem: am. balance_after la snapshot ngay sau giao
  -- dich nay - phuc vu hien thi lich su, khong dung de tinh lai so du.
  points        integer NOT NULL,
  balance_after integer NOT NULL CHECK (balance_after >= 0),
  note          text NOT NULL DEFAULT '',
  created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX loyalty_transactions_user_idx ON loyalty_transactions (user_id, created_at DESC);
CREATE UNIQUE INDEX loyalty_transactions_one_earn_per_order
  ON loyalty_transactions (order_id) WHERE type = 'earn';
CREATE UNIQUE INDEX loyalty_transactions_one_redeem_per_order
  ON loyalty_transactions (order_id) WHERE type = 'redeem';
CREATE UNIQUE INDEX loyalty_transactions_one_refund_per_order
  ON loyalty_transactions (order_id) WHERE type = 'refund';

-- Snapshot tren orders de hien thi nhanh khong can JOIN/tinh lai moi lan doc.
ALTER TABLE orders ADD COLUMN points_earned integer NOT NULL DEFAULT 0 CHECK (points_earned >= 0);
ALTER TABLE orders ADD COLUMN points_redeemed integer NOT NULL DEFAULT 0 CHECK (points_redeemed >= 0);
ALTER TABLE orders ADD COLUMN points_discount_amount bigint NOT NULL DEFAULT 0 CHECK (points_discount_amount >= 0);

COMMIT;
