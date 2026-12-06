import test, { before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import {
  hasDb, dbMissingReason, getDb, migrate, resetDb, closeDb, makeResponse,
  makeCategory, makeFood,
} from "./helpers/db.mjs";

const skip = hasDb ? false : dbMissingReason;
let foodController;

before(async () => {
  if (!hasDb) return;
  await getDb();
  await migrate();
  foodController = await import("../controllers/foodController.js");
});
beforeEach(async () => { if (hasDb) await resetDb(); });
after(async () => { if (hasDb) await closeDb(); });

const getSimilar = async (foodId) => {
  const response = makeResponse();
  await foodController.getFoodSimilar({ params: { id: foodId } }, response);
  return response;
};

test("mon cung danh muc duoc xep truoc mon khac danh muc", { skip }, async () => {
  const drinkCategory = await makeCategory("Đồ uống");
  const mainCategory = await makeCategory("Món chính");
  const target = await makeFood(drinkCategory, { name: "Trà đào", price: 40000 });
  const sameCategory = await makeFood(drinkCategory, { name: "Trà sữa", price: 28000 });
  const otherCategory = await makeFood(mainCategory, { name: "Phở bò", price: 65000 });

  const response = await getSimilar(target);
  assert.equal(response.statusCode, 200);

  const ids = response.body.foods.map((item) => item.food._id);
  assert.deepEqual(ids, [sameCategory, otherCategory]);
  assert.match(response.body.foods[0].reason, /cùng danh mục Đồ uống/);
});

test("mon het hang khong duoc goi y", { skip }, async () => {
  const categoryId = await makeCategory();
  const target = await makeFood(categoryId, { name: "Trà đào" });
  await makeFood(categoryId, { name: "Hết hàng", isAvailable: false });

  const response = await getSimilar(target);
  assert.deepEqual(response.body.foods, []);
});

test("mon gia tuong duong duoc ghi trong ly do", { skip }, async () => {
  const categoryId = await makeCategory("Món chính");
  const otherCategory = await makeCategory("Đồ uống");
  const target = await makeFood(categoryId, { name: "Phở bò", price: 65000 });
  // Khac danh muc nhung gia gan target -> chi khop tren feature gia
  const closePrice = await makeFood(otherCategory, { name: "Bún chả", price: 68000 });
  // Cung danh muc target nhung gia rat xa -> chi khop tren feature danh muc
  const farPrice = await makeFood(categoryId, { name: "Nước suối", price: 10000 });

  const response = await getSimilar(target);
  const closeItem = response.body.foods.find((item) => item.food._id === closePrice);
  const farItem = response.body.foods.find((item) => item.food._id === farPrice);

  assert.match(closeItem.reason, /mức giá tương đương/);
  assert.doesNotMatch(closeItem.reason, /cùng danh mục/);
  assert.match(farItem.reason, /cùng danh mục/);
  assert.doesNotMatch(farItem.reason, /mức giá tương đương/);
});

test("khong tim thay mon -> 404", { skip }, async () => {
  const response = await getSimilar("11111111-1111-4111-8111-111111111111");
  assert.equal(response.statusCode, 404);
});

test("id khong hop le -> 400", { skip }, async () => {
  const response = await getSimilar("khong-phai-uuid");
  assert.equal(response.statusCode, 400);
});

test("chi con mot mon dang ban -> khong co goi y nao", { skip }, async () => {
  const categoryId = await makeCategory();
  const target = await makeFood(categoryId);

  const response = await getSimilar(target);
  assert.deepEqual(response.body.foods, []);
});
