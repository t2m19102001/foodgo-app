import test, { before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import {
  hasDb, dbMissingReason, getDb, migrate, resetDb, closeDb, makeResponse,
  makeUser, makeCategory, makeFood, makeVoucher, makeLoyaltyAccount, countRows,
} from "./helpers/db.mjs";

process.env.JWT_SECRET = process.env.JWT_SECRET || "secret-chi-dung-trong-test-0123456789";

const skip = hasDb ? false : dbMissingReason;
let order;
let loyaltyController;
let db;

before(async () => {
  if (!hasDb) return;
  db = await getDb();
  await migrate();
  order = await import("../controllers/orderController.js");
  loyaltyController = await import("../controllers/loyaltyController.js");
});
beforeEach(async () => { if (hasDb) await resetDb(); });
after(async () => { if (hasDb) await closeDb(); });

const address = { fullName: "Khach", phone: "0900000000", address: "1 Duong ABC", note: "" };
const placeReq = (userId, foodId, extra = {}) => ({
  userId,
  body: {
    items: [{ foodId, quantity: 1 }],
    address,
    clientRequestId: randomUUID(),
    ...extra,
  },
});
const statusReq = (adminId, orderId, status) => ({ userId: adminId, params: { id: orderId }, body: { status } });
const cancelReq = (userId, orderId) => ({ userId, params: { id: orderId }, body: {} });

const findOrder = async (orderId) => {
  const { rows } = await db.query("SELECT * FROM orders WHERE id = $1", [orderId]);
  return rows[0];
};
const findBalance = async (userId) => {
  const { rows } = await db.query(
    "SELECT points_balance FROM loyalty_accounts WHERE user_id = $1", [userId]);
  return rows[0]?.points_balance ?? 0;
};
// Di het cac buoc trung gian (confirmed -> shipped -> delivered) - canTransition
// chi cho phep nhay dung mot buoc moi lan, giong luong admin bam tung nut.
const walkToDelivered = async (adminId, orderId) => {
  for (const status of ["confirmed", "shipped", "delivered"]) {
    const res = makeResponse();
    await order.updateOrderStatus(statusReq(adminId, orderId, status), res);
    assert.equal(res.statusCode, 200, `chuyen sang ${status} phai thanh cong`);
  }
};

test("don giao thanh cong (delivered) duoc tich diem dung cong thuc 1 diem/10.000d", { skip }, async () => {
  const userId = await makeUser();
  const adminId = await makeUser({ email: "admin@test.local", isAdmin: true });
  const foodId = await makeFood(await makeCategory(), { price: 65000 });

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId), placed);
  assert.equal(placed.statusCode, 201);

  await walkToDelivered(adminId, placed.body.orderId);

  // 65000 / 10000 = 6.5 -> floor 6
  assert.equal(await findBalance(userId), 6);
  const row = await findOrder(placed.body.orderId);
  assert.equal(row.points_earned, 6);
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'earn'"), 1);
});

test("khong tich diem lai duoc: delivered la trang thai terminal, chuyen lai bi tu choi", { skip }, async () => {
  const userId = await makeUser();
  const adminId = await makeUser({ email: "admin@test.local", isAdmin: true });
  const foodId = await makeFood(await makeCategory(), { price: 65000 });

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId), placed);
  await walkToDelivered(adminId, placed.body.orderId);
  assert.equal(await findBalance(userId), 6);

  // Thu goi lai delivered -> canTransition('delivered', 'delivered') = false
  const again = makeResponse();
  await order.updateOrderStatus(statusReq(adminId, placed.body.orderId, "delivered"), again);
  assert.equal(again.statusCode, 400);
  assert.equal(await findBalance(userId), 6, "so du khong duoc cong them lan hai");
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'earn'"), 1);
});

test("doi diem luc dat hang: giam dung 500d/diem va tru dung so du", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 100);
  const foodId = await makeFood(await makeCategory(), { price: 100000 });

  const response = makeResponse();
  await order.placeOrder(placeReq(userId, foodId, { pointsToRedeem: 40 }), response);
  assert.equal(response.statusCode, 201);

  const row = await findOrder(response.body.orderId);
  assert.equal(row.points_redeemed, 40);
  assert.equal(row.points_discount_amount, 20000); // 40 * 500
  assert.equal(row.amount, 80000); // 100000 - 20000
  assert.equal(await findBalance(userId), 60);
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'redeem'"), 1);
});

test("doi diem vuot qua so du bi tu choi VA rollback sach (khong tru diem, khong mat ton kho)", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 10);
  const foodId = await makeFood(await makeCategory(), { price: 100000, stock: 5, trackStock: true });

  const response = makeResponse();
  await order.placeOrder(placeReq(userId, foodId, { pointsToRedeem: 20 }), response);
  assert.equal(response.statusCode, 400);
  assert.match(response.body.message, /không có đủ điểm/);

  assert.equal(await countRows("orders"), 0);
  assert.equal(await findBalance(userId), 10, "so du khong doi khi don bi tu choi");
  const { rows } = await db.query("SELECT stock FROM foods WHERE id = $1", [foodId]);
  assert.equal(rows[0].stock, 5);
});

test("dong thoi dung ca voucher va doi diem: hai muc giam gia cong doc, tru dung thu tu", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 100);
  await makeVoucher({ code: "SALE10", discountType: "percent", discountValue: 10 });
  const foodId = await makeFood(await makeCategory(), { price: 100000 });

  const response = makeResponse();
  await order.placeOrder(
    placeReq(userId, foodId, { voucherCode: "SALE10", pointsToRedeem: 50 }), response);
  assert.equal(response.statusCode, 201);

  const row = await findOrder(response.body.orderId);
  // Voucher giam 10% = 10000 -> con 90000. Doi 50 diem = 25000 -> con 65000.
  assert.equal(row.discount_amount, 10000);
  assert.equal(row.points_discount_amount, 25000);
  assert.equal(row.amount, 65000);
  assert.equal(await findBalance(userId), 50);
});

// Case quan trong nhat: chung minh lockOrCreateLoyaltyAccount (SELECT ... FOR
// UPDATE trong db/loyalty.js) chong duoc doi vuot so du khi nhieu don DONG THOI
// cung tru vao MOT tai khoan - giong tinh than test race cua voucher.
test("hai don DONG THOI cung doi diem tu MOT tai khoan chi 80/100 diem -> dung 1 thanh cong", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 100);
  const categoryId = await makeCategory();
  const foodA = await makeFood(categoryId, { name: "Mon A", price: 200000 });
  const foodB = await makeFood(categoryId, { name: "Mon B", price: 200000 });

  const resA = makeResponse();
  const resB = makeResponse();
  await Promise.all([
    order.placeOrder(placeReq(userId, foodA, { pointsToRedeem: 80 }), resA),
    order.placeOrder(placeReq(userId, foodB, { pointsToRedeem: 80 }), resB),
  ]);

  const statusCodes = [resA.statusCode, resB.statusCode].sort();
  assert.deepEqual(statusCodes, [201, 400], "dung mot thanh cong, mot bi tu choi vi khong con du diem");
  assert.equal(await findBalance(userId), 20, "100 - 80, khoa FOR UPDATE phai serialize hai giao dich");
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'redeem'"), 1);
});

test("huy don da doi diem: hoan lai dung so diem, ghi nhan giao dich refund", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 100);
  const foodId = await makeFood(await makeCategory(), { price: 100000 });

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId, { pointsToRedeem: 30 }), placed);
  assert.equal(placed.statusCode, 201);
  assert.equal(await findBalance(userId), 70);

  const cancelled = makeResponse();
  await order.cancelOrder(cancelReq(userId, placed.body.orderId), cancelled);
  assert.equal(cancelled.statusCode, 200);

  assert.equal(await findBalance(userId), 100, "diem phai duoc hoan lai day du");
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'redeem'"), 1);
  assert.equal(await countRows("loyalty_transactions", "WHERE type = 'refund'"), 1);
});

test("don khong doi diem bi huy thi khong sinh giao dich refund", { skip }, async () => {
  const userId = await makeUser();
  const foodId = await makeFood(await makeCategory(), { price: 100000 });

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId), placed);
  assert.equal(placed.statusCode, 201);

  const cancelled = makeResponse();
  await order.cancelOrder(cancelReq(userId, placed.body.orderId), cancelled);
  assert.equal(cancelled.statusCode, 200);

  assert.equal(await countRows("loyalty_transactions"), 0);
  assert.equal(await countRows("loyalty_accounts"), 0, "khong tao tai khoan rong khong can thiet");
});

test("doi du diem: chi tru so diem can de don ve 0d, preview bao dung so do, huy don hoan du", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 1000);
  const foodId = await makeFood(await makeCategory(), { price: 50000 });

  const preview = makeResponse();
  await loyaltyController.previewRedeemPoints({ userId, body: { orderAmount: 50000, points: 1000 } }, preview);
  assert.equal(preview.body.pointsToRedeem, 100); // 50000 / 500
  assert.equal(preview.body.pointsDiscountAmount, 50000);

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId, { pointsToRedeem: 1000 }), placed);
  assert.equal(placed.statusCode, 201);
  const row = await findOrder(placed.body.orderId);
  assert.equal(row.points_redeemed, 100);
  assert.equal(row.points_discount_amount, 50000);
  assert.equal(row.amount, 0);
  assert.equal(await findBalance(userId), 900);

  const cancelled = makeResponse();
  await order.cancelOrder(cancelReq(userId, placed.body.orderId), cancelled);
  assert.equal(await findBalance(userId), 1000);
});

test("don da 0d nho voucher thi khong tru diem nao", { skip }, async () => {
  const userId = await makeUser();
  await makeLoyaltyAccount(userId, 100);
  await makeVoucher({ code: "FREE", discountType: "percent", discountValue: 100 });
  const foodId = await makeFood(await makeCategory(), { price: 50000 });

  const placed = makeResponse();
  await order.placeOrder(placeReq(userId, foodId, { voucherCode: "FREE", pointsToRedeem: 100 }), placed);
  assert.equal(placed.statusCode, 201);
  assert.equal(await findBalance(userId), 100);
  assert.equal(await countRows("loyalty_transactions"), 0);
});
