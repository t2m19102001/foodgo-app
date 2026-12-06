// Content-based filtering cho "Mon tuong tu" (khac voi recommendationController.js
// - thuan rule-based tren LICH SU DON HANG). Y tuong theo dung slide Recommender
// Systems (trang 13-23): moi mon la mot ITEM PROFILE (vector dac trung: danh
// muc + gia + thoi gian che bien da chuan hoa min-max), do do tuong tu giua hai
// item bang COSINE SIMILARITY - khong can du lieu nguoi dung khac nen khong bi
// cold-start/sparsity (slide trang 21), va giai thich duoc ly do bang chinh cac
// feature da khop (slide trang 21: "list content-features that caused the item
// to be recommended").
//
// Catalog cua FoodGo la MOT nha hang duy nhat (vai chuc mon), nen tinh truc tiep
// luc goi API la du nhanh - KHONG can pre-compute nhu slide trang 38 goi y cho
// du lieu lon kieu Netflix (480,000 users x 17,700 movies).
import { query } from "./index.js";

const CATEGORY_WEIGHT = 2; // tin hieu manh nhat: hai mon "tuong tu" truoc het phai cung danh muc
const PRICE_WEIGHT = 1;
const PREP_TIME_WEIGHT = 0.5;
const PRICE_CLOSE_RATIO = 0.2; // lech gia <= 20% duoc xem la "muc gia tuong duong" trong ly do

const minMaxNormalize = (values) => {
  const min = Math.min(...values);
  const max = Math.max(...values);
  const range = max - min;
  return values.map((v) => (range === 0 ? 0 : (v - min) / range));
};

const dot = (a, b) => a.reduce((sum, v, i) => sum + v * b[i], 0);

// cos(x, i) = (x . i) / (|x| * |i|) - dung cong thuc slide trang 17
const cosineSimilarity = (a, b) => {
  const normA = Math.sqrt(dot(a, a));
  const normB = Math.sqrt(dot(b, b));
  return normA === 0 || normB === 0 ? 0 : dot(a, b) / (normA * normB);
};

const isPriceClose = (a, b) => Math.abs(a - b) / Math.max(a, b, 1) <= PRICE_CLOSE_RATIO;

// Tra null khi khong tim thay foodId (controller tra 404), [] khi mon ton tai
// nhung khong con mon nao khac dang ban de so sanh.
export const getSimilarFoods = async (foodId, limit = 6) => {
  const { rows: all } = await query(
    "SELECT id, category_id, price, prep_time_minutes, is_available FROM foods"
  );
  const target = all.find((food) => food.id === foodId);
  if (!target) return null;

  const candidates = all.filter((food) => food.is_available && food.id !== foodId);
  if (candidates.length === 0) return [];

  // Chuan hoa gia/thoi gian che bien tren CA pool (mon dang xem + cac mon ung
  // vien), giong tinh than "normalize weights" o slide trang 17.
  const pool = [target, ...candidates];
  const categoryIds = [...new Set(pool.map((food) => food.category_id))];
  const normPrice = minMaxNormalize(pool.map((food) => Number(food.price)));
  const normPrepTime = minMaxNormalize(pool.map((food) => Number(food.prep_time_minutes) || 0));

  const vectors = pool.map((food, index) => [
    ...categoryIds.map((id) => (id === food.category_id ? CATEGORY_WEIGHT : 0)),
    normPrice[index] * PRICE_WEIGHT,
    normPrepTime[index] * PREP_TIME_WEIGHT,
  ]);
  const targetVector = vectors[0];

  return candidates
    .map((food, index) => ({
      id: food.id,
      sameCategory: food.category_id === target.category_id,
      priceIsClose: isPriceClose(Number(target.price), Number(food.price)),
      similarity: cosineSimilarity(targetVector, vectors[index + 1]),
    }))
    .filter((item) => item.similarity > 0)
    .sort((a, b) => b.similarity - a.similarity)
    .slice(0, limit);
};
