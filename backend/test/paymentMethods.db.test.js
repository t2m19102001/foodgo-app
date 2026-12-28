import test, { before, after, beforeEach, afterEach } from "node:test";
import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import {
  hasDb, dbMissingReason, getDb, migrate, resetDb, closeDb, makeResponse,
  makeUser, makeCategory, makeFood, makeVoucher, countRows,
} from "./helpers/db.mjs";
import { availablePaymentMethods, isPaymentMethodAvailable } from "../util/paymentMethods.js";

process.env.JWT_SECRET = process.env.JWT_SECRET || "secret-chi-dung-trong-test-0123456789";

const KEYS = [
  "PAYMENT_METHODS", "VNPAY_TMN_CODE", "VNPAY_HASH_SECRET", "VNPAY_URL", "VNPAY_RETURN_URL",
  "ZALOPAY_APP_ID", "ZALOPAY_KEY1", "ZALOPAY_KEY2", "ZALOPAY_ENDPOINT",
];
const originalEnv = Object.fromEntries(KEYS.map((key) => [key, process.env[key]]));
const setVnpay = () => Object.assign(process.env, {
  VNPAY_TMN_CODE: "TEST01", VNPAY_HASH_SECRET: "secret",
  VNPAY_URL: "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
  VNPAY_RETURN_URL: "http://localhost:5000/api/order/vnpay/return",
});

const skip = hasDb ? false : dbMissingReason;
let order;

before(async () => {
  if (!hasDb) return;
  await getDb();
  await migrate();
  order = await import("../controllers/orderController.js");
});
beforeEach(async () => {
  for (const key of KEYS) delete process.env[key];
  if (hasDb) await resetDb();
});
afterEach(() => {
  for (const key of KEYS) {
    if (originalEnv[key] === undefined) delete process.env[key];
    else process.env[key] = originalEnv[key];
  }
});
after(async () => { if (hasDb) await closeDb(); });

const place = async (userId, foodId, paymentMethod, clientRequestId = randomUUID(), extra = {}) => {
  const response = makeResponse();
  await order.placeOrder({
    userId, ip: "127.0.0.1",
    body: {
      items: [{ foodId, quantity: 1 }], clientRequestId, paymentMethod,
      address: { fullName: "Khach", phone: "0900000000", address: "1 Duong ABC", note: "" },
      ...extra,
    },
  }, response);
  return response;
};

test("chua cau hinh cong nao thi chi con COD", () => {
  assert.deepEqual(availablePaymentMethods(), [{ id: "cod", sandbox: false }]);
});

test("cong thieu mot khoa thi khong bat; du khoa thi bat va bao la sandbox", () => {
  setVnpay();
  delete process.env.VNPAY_HASH_SECRET;
  assert.equal(isPaymentMethodAvailable("vnpay"), false);
  setVnpay();
  assert.deepEqual(availablePaymentMethods(),
    [{ id: "cod", sandbox: false }, { id: "vnpay", sandbox: true }]);
});

test("PAYMENT_METHODS tat duoc cong da co khoa, nhung khong tat duoc COD va khong bat duoc cong thieu khoa", () => {
  setVnpay();
  process.env.PAYMENT_METHODS = "zalopay";
  assert.deepEqual(availablePaymentMethods().map((m) => m.id), ["cod"]);
});

test("dat hang bang cong chua san sang -> 400, KHONG tao don va KHONG tru kho", { skip }, async () => {
  const userId = await makeUser();
  const foodId = await makeFood(await makeCategory(), { stock: 5, trackStock: true });
  const response = await place(userId, foodId, "zalopay");
  assert.equal(response.statusCode, 400);
  assert.equal(await countRows("orders"), 0);
  assert.equal(await countRows("foods", "WHERE stock = 5"), 1);
});

test("phuong thuc la bi tu choi thay vi am tham doi sang COD; bo trong van la COD", { skip }, async () => {
  const userId = await makeUser();
  const foodId = await makeFood(await makeCategory());
  assert.equal((await place(userId, foodId, "momo")).statusCode, 400);
  assert.equal(await countRows("orders"), 0);
  assert.equal((await place(userId, foodId, undefined)).statusCode, 201);
  assert.equal(await countRows("orders", "WHERE payment_method = 'cod'"), 1);
});

test("cong bi tat giua chung: don VNPay da tao van lay lai duoc payUrl", { skip }, async () => {
  setVnpay();
  const userId = await makeUser();
  const foodId = await makeFood(await makeCategory());
  const requestId = randomUUID();
  const first = await place(userId, foodId, "vnpay", requestId);
  assert.ok(first.body.payUrl);
  process.env.PAYMENT_METHODS = "cod";
  const again = await place(userId, foodId, "vnpay", requestId);
  assert.equal(again.body.payUrl, first.body.payUrl);
  assert.equal((await place(userId, foodId, "vnpay")).statusCode, 400);
});

test("don 0d: cong online bi tu choi va quay lui het, COD van dat duoc", { skip }, async () => {
  setVnpay();
  Object.assign(process.env, { ZALOPAY_APP_ID: "1", ZALOPAY_KEY1: "k1", ZALOPAY_KEY2: "k2" });
  const userId = await makeUser();
  const foodId = await makeFood(await makeCategory(), { price: 50000, stock: 5, trackStock: true });
  await makeVoucher({ code: "FREE", discountType: "percent", discountValue: 100, usageLimitPerUser: 1 });
  const placeFree = (paymentMethod) => place(userId, foodId, paymentMethod, randomUUID(), { voucherCode: "FREE" });

  for (const method of ["vnpay", "zalopay"]) {
    const refused = await placeFree(method);
    assert.equal(refused.statusCode, 400, method);
    assert.equal(refused.body.message, "Đơn 0đ, vui lòng chọn thanh toán khi nhận hàng");
  }
  assert.equal(await countRows("orders"), 0);
  assert.equal(await countRows("voucher_redemptions"), 0);
  assert.equal(await countRows("foods", "WHERE stock = 5"), 1);

  const cod = await placeFree("cod");
  assert.equal(cod.statusCode, 201);
  assert.equal(cod.body.order.amount, 0);
});
