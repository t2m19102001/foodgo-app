import test from "node:test";
import assert from "node:assert/strict";
import { calcPointsEarned, calcPointsDiscount, capPointsToRedeem, invalidPointsToRedeem } from "../util/loyalty.js";

// ---- calcPointsEarned ----

test("calcPointsEarned: 1 diem / 10.000d, lam tron xuong", () => {
  assert.equal(calcPointsEarned(100000), 10);
  assert.equal(calcPointsEarned(99999), 9); // 9.9999 -> floor 9
  assert.equal(calcPointsEarned(9999), 0); // chua du 10.000d
});

test("calcPointsEarned: khong bao gio am", () => {
  assert.equal(calcPointsEarned(0), 0);
  assert.equal(calcPointsEarned(-5000), 0);
});

// ---- calcPointsDiscount ----

test("calcPointsDiscount: 1 diem = 500d", () => {
  assert.equal(calcPointsDiscount(10, 100000), 5000);
});

test("calcPointsDiscount: kep lai bang orderAmount, khong vuot don", () => {
  // 100 diem = 50000d nhung don chi con 30000d
  assert.equal(calcPointsDiscount(100, 30000), 30000);
});

test("calcPointsDiscount: khong bao gio am", () => {
  assert.equal(calcPointsDiscount(0, 100000), 0);
  assert.equal(calcPointsDiscount(10, 0), 0);
});

// ---- capPointsToRedeem ----

test("capPointsToRedeem: khong tru qua so diem can, le duoi 500d van tinh 1 diem", () => {
  assert.equal(capPointsToRedeem(1000, 50000), 100);
  assert.equal(capPointsToRedeem(1000, 50001), 101);
  assert.equal(capPointsToRedeem(40, 50000), 40);
  assert.equal(capPointsToRedeem(10, 0), 0);
});

// ---- invalidPointsToRedeem ----

test("invalidPointsToRedeem: khong gui (khong doi diem) hop le", () => {
  assert.equal(invalidPointsToRedeem(undefined), null);
  assert.equal(invalidPointsToRedeem(null), null);
  assert.equal(invalidPointsToRedeem(""), null);
});

test("invalidPointsToRedeem: so nguyen khong am hop le", () => {
  assert.equal(invalidPointsToRedeem(0), null);
  assert.equal(invalidPointsToRedeem(50), null);
});

test("invalidPointsToRedeem: khong hop le", () => {
  assert.notEqual(invalidPointsToRedeem(-1), null);
  assert.notEqual(invalidPointsToRedeem(1.5), null);
  assert.notEqual(invalidPointsToRedeem("abc"), null);
  assert.notEqual(invalidPointsToRedeem(1_000_001), null);
});
