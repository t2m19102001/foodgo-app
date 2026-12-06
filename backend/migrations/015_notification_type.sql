-- 015_notification_type.sql
--
-- Phan loai thong bao (order | admin) de client chia tab va dieu huong khi
-- bam vao: thong bao loai 'order' co order_id kem theo, bam vao mo thang man
-- Theo doi don hang. Thong bao loai 'admin' la thong bao chung tu quan tri
-- vien, khong gan voi don nao ca.
--
-- Du lieu cu (truoc migration nay) deu la thong bao don hang (xem
-- backend/db/orders.js) nen duoc gan mac dinh type = 'order'.

BEGIN;

ALTER TABLE notifications ADD COLUMN type text NOT NULL DEFAULT 'order' CHECK (type IN ('order', 'admin'));
ALTER TABLE notifications ADD COLUMN order_id uuid REFERENCES orders(id) ON DELETE CASCADE;
CREATE INDEX notifications_type_idx ON notifications (user_id, type, created_at DESC);

COMMIT;
