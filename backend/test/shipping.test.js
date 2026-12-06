import test from "node:test";
import assert from "node:assert/strict";
import { haversineDistanceKm, calcShippingFee } from "../util/shipping.js";

// Dung config co dinh trong test, khong phu thuoc .env thuc.
const config = {
  flatFeeNoCoordinates: 15000,
  baseFee: 15000,
  baseFeeKm: 3,
  perKmFee: 5000,
  maxFee: 50000,
};

test("haversineDistanceKm: cung mot diem thi khoang cach bang 0", () => {
  assert.equal(haversineDistanceKm(10.77, 106.7, 10.77, 106.7), 0);
});

test("haversineDistanceKm: Ben Thanh - San bay Tan Son Nhat xap xi 6-7km", () => {
  // Cho Ben Thanh (10.7725, 106.6980) - San bay Tan Son Nhat (10.8188, 106.6520)
  const distance = haversineDistanceKm(10.7725, 106.6980, 10.8188, 106.6520);
  assert.ok(distance > 5 && distance < 8, `distance=${distance}`);
});

test("calcShippingFee: khong co toa do -> phi co dinh, distanceKm null", () => {
  assert.deepEqual(calcShippingFee(null, config), { shippingFee: 15000, distanceKm: null });
});

test("calcShippingFee: trong ban kinh co ban (<= baseFeeKm) -> chi tinh phi co ban", () => {
  assert.deepEqual(calcShippingFee(2, config), { shippingFee: 15000, distanceKm: 2 });
  assert.deepEqual(calcShippingFee(3, config), { shippingFee: 15000, distanceKm: 3 });
});

test("calcShippingFee: vuot ban kinh co ban -> cong them theo km, lam tron LEN", () => {
  // 3.2km vuot 3km co ban: extraKm = ceil(0.2) = 1 -> 15000 + 5000 = 20000
  assert.deepEqual(calcShippingFee(3.2, config), { shippingFee: 20000, distanceKm: 3.2 });
  // 5km: extraKm = ceil(2) = 2 -> 15000 + 10000 = 25000
  assert.deepEqual(calcShippingFee(5, config), { shippingFee: 25000, distanceKm: 5 });
});

test("calcShippingFee: khong bao gio vuot tran maxFee", () => {
  const result = calcShippingFee(100, config);
  assert.equal(result.shippingFee, 50000);
  assert.equal(result.distanceKm, 100);
});
