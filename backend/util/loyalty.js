// Logic thuan cho diem thuong (loyalty points): khong doc DB, khong req/res -
// test duoc bang `node --test` khong can TEST_DATABASE_URL (xem test/loyalty.test.js).
//
// Quy doi diem <-> tien (co dinh, khong doc DB nen dat o day):
// - Tich: 1 diem / 10.000d thanh toan THUC TE (finalAmount, sau khi tru voucher
//   neu co) - tinh luc don chuyen sang "delivered" (xem orderController.updateOrderStatus).
// - Doi: 1 diem = 500d giam gia - tinh luc dat hang (xem orderController.placeOrder).
export const POINTS_PER_VND_SPENT = 10000;
export const POINT_VALUE_VND = 500;

// finalAmount: so tien THUC TE khach da tra cho don (VND, so nguyen, >= 0)
export const calcPointsEarned = (finalAmount) =>
  Math.max(0, Math.floor(Number(finalAmount) / POINTS_PER_VND_SPENT));

// points: so diem muon doi. orderAmount: so tien con lai CAN giam (VND, sau voucher).
// Tra ve so tien duoc giam, khong bao gio am va khong bao gio vuot orderAmount
// (giong calcDiscountAmount cua voucher - danh cho khach du diem nhung don da re).
export const calcPointsDiscount = (points, orderAmount) =>
  Math.max(0, Math.min(Number(points) * POINT_VALUE_VND, Number(orderAmount)));

// So diem THUC SU can tru: khach doi du thi phan du o lai tai khoan. Lam tron
// len de diem cuoi cung van dua duoc don ve 0d.
export const capPointsToRedeem = (points, orderAmount) =>
  Math.min(Number(points), Math.ceil(Number(orderAmount) / POINT_VALUE_VND));

// Kiem dinh dang THUAN (khong can DB): so nguyen, khong am, khong qua lon.
// Viec kiem co du so du trong tai khoan hay khong can doc DB nen nam o
// orderController.placeOrder (sau khi lockOrCreateLoyaltyAccount).
export const invalidPointsToRedeem = (value) => {
  if (value === undefined || value === null || value === "") return null; // khong doi diem
  const n = Number(value);
  if (!Number.isInteger(n) || n < 0) return "Số điểm muốn đổi không hợp lệ";
  if (n > 1_000_000) return "Số điểm muốn đổi không hợp lệ";
  return null;
};
