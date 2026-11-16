// Tang truy cap du lieu cho diem thuong (xem migration 014).
//
// Nguyen tac giong db/vouchers.js: khong biet gi ve req/res, khong tra ma HTTP.
// Cac ham dung trong transaction dat hang/doi trang thai (lockOrCreateLoyaltyAccount,
// insertLoyaltyTransaction, setLoyaltyBalance) nhan `client` BAT BUOC vi phai
// chay trong CUNG transaction voi placeOrder/updateOrderStatus de khoa co hieu luc.
import { query } from "./index.js";

const run = (client, text, params) => (client ? client.query(text, params) : query(text, params));

// Tao tai khoan (so du 0) neu user chua co, roi KHOA dong do FOR UPDATE trong
// CUNG cau lenh - moi giao dich tich/doi diem cua user nay deu phai doi o day,
// nen doc-roi-ghi ben trong transaction la an toan truoc race condition
// (giong tinh than lockVoucherByCode cua db/vouchers.js).
export const lockOrCreateLoyaltyAccount = async (client, userId) => {
  await client.query(
    "INSERT INTO loyalty_accounts (user_id) VALUES ($1) ON CONFLICT (user_id) DO NOTHING",
    [userId]
  );
  const { rows } = await client.query(
    "SELECT user_id, points_balance FROM loyalty_accounts WHERE user_id = $1 FOR UPDATE",
    [userId]
  );
  return rows[0];
};

// Doc khong khoa - chi de hien thi (man "Diem thuong cua toi")
export const findLoyaltyAccount = async (userId) => {
  const { rows } = await query(
    "SELECT user_id, points_balance, created_at, updated_at FROM loyalty_accounts WHERE user_id = $1",
    [userId]
  );
  return rows[0];
};

export const listLoyaltyTransactions = async (userId, { limit, skip }) => {
  const [list, count] = await Promise.all([
    query(
      `SELECT * FROM loyalty_transactions WHERE user_id = $1
       ORDER BY created_at DESC, id LIMIT $2 OFFSET $3`,
      [userId, limit, skip]
    ),
    query("SELECT count(*)::int AS total FROM loyalty_transactions WHERE user_id = $1", [userId]),
  ]);
  return { rows: list.rows, total: count.rows[0].total };
};

export const setLoyaltyBalance = (client, userId, newBalance) => client.query(
  "UPDATE loyalty_accounts SET points_balance = $2 WHERE user_id = $1",
  [userId, newBalance]
);

export const insertLoyaltyTransaction = (client, { userId, orderId, type, points, balanceAfter, note = "" }) =>
  client.query(
    `INSERT INTO loyalty_transactions (user_id, order_id, type, points, balance_after, note)
     VALUES ($1, $2, $3, $4, $5, $6)`,
    [userId, orderId, type, points, balanceAfter, note]
  );

// Ghi snapshot diem da doi vao chinh don - dung THAY CHO setOrderAmount
// (db/orders.js) khi don co doi diem, giong applyOrderVoucher.
export const applyOrderPointsRedeemed = (client, orderId, { amount, pointsRedeemed, pointsDiscountAmount }) =>
  client.query(
    "UPDATE orders SET amount = $2, points_redeemed = $3, points_discount_amount = $4 WHERE id = $1",
    [orderId, amount, pointsRedeemed, pointsDiscountAmount]
  );

export const setOrderPointsEarned = (client, orderId, pointsEarned) => client.query(
  "UPDATE orders SET points_earned = $2 WHERE id = $1",
  [orderId, pointsEarned]
);

// Hoan diem da doi khi don bi huy (goi CUNG transaction voi cancelOrderIfStatus/
// cancelOrderNow, ngay canh restoreStock - xem 4 cho goi trong orderController.js).
// Khong lam gi neu don khong doi diem (points_redeemed = 0). ON CONFLICT DO
// NOTHING tren unique index "1 refund / don" lam idempotent: lo goi lai (vd
// code sai) cung khong hoan diem hai lan.
export const restoreLoyaltyPoints = async (client, orderId) => {
  const { rows } = await client.query(
    "SELECT user_id, points_redeemed FROM orders WHERE id = $1",
    [orderId]
  );
  const order = rows[0];
  if (!order || order.points_redeemed <= 0) return;

  const account = await lockOrCreateLoyaltyAccount(client, order.user_id);
  const newBalance = account.points_balance + order.points_redeemed;

  const { rowCount } = await client.query(
    `INSERT INTO loyalty_transactions (user_id, order_id, type, points, balance_after, note)
     VALUES ($1, $2, 'refund', $3, $4, 'Hoàn điểm do đơn hàng bị hủy')
     ON CONFLICT (order_id) WHERE type = 'refund' DO NOTHING`,
    [order.user_id, orderId, order.points_redeemed, newBalance]
  );
  if (rowCount > 0) {
    await setLoyaltyBalance(client, order.user_id, newBalance);
  }
};
