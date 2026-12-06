// Tinh phi ship rule-based tu khoang cach duong chim (haversine) giua nha
// hang (RESTAURANT_LAT/LNG, xem restaurantController.js) va toa do giao hang
// (address.lat/lng - khach chon tren ban do hoac go dia chi qua Google
// Places). Khong goi API tinh khoang cach duong di that (Directions API) de
// khong phat sinh chi phi - cung tinh than voi Smart ETA (util/eta.js):
// rule-based, khong ML, danh cho do an mot thanh pho.
//
// Module nay thuan (khong doc DB, khong req/res) de test duoc bang
// `node --test` khong can TEST_DATABASE_URL - xem test/shipping.test.js.

const EARTH_RADIUS_KM = 6371;

const intFromEnv = (name, fallback) => {
  const value = Number.parseInt(process.env[name] || "", 10);
  return Number.isSafeInteger(value) && value > 0 ? value : fallback;
};

export const loadShippingConfig = () => ({
  // Khong co toa do (khach khong chon tren ban do/khong go qua Places) -> KHONG
  // tinh phi ship (gia tri cu truoc migration 016, tranh phat sinh phi "am
  // thia" cho don cu/dia chi nhap tay thuan tuy khong co toa do) - he thong
  // khuyen khich khach chon dia chi qua Places/ban do de duoc tinh phi dung.
  flatFeeNoCoordinates: intFromEnv("SHIPPING_FLAT_FEE", 0),
  baseFee: intFromEnv("SHIPPING_BASE_FEE", 15000),
  baseFeeKm: intFromEnv("SHIPPING_BASE_FEE_KM", 3),
  perKmFee: intFromEnv("SHIPPING_PER_KM_FEE", 5000),
  maxFee: intFromEnv("SHIPPING_MAX_FEE", 50000),
});

const toRad = (deg) => (deg * Math.PI) / 180;

// Khoang cach duong chim giua hai toa do (km)
export const haversineDistanceKm = (lat1, lng1, lat2, lng2) => {
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a = Math.sin(dLat / 2) ** 2
    + Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) ** 2;
  return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
};

// distanceKm = null khi khong co toa do (mot trong hai dau khong xac dinh).
// Tra ve { shippingFee, distanceKm } - distanceKm lam tron 2 chu so de hien thi.
export const calcShippingFee = (distanceKm, config = loadShippingConfig()) => {
  if (distanceKm == null || !Number.isFinite(distanceKm)) {
    return { shippingFee: config.flatFeeNoCoordinates, distanceKm: null };
  }
  const extraKm = Math.max(0, Math.ceil(distanceKm - config.baseFeeKm));
  const fee = Math.min(config.baseFee + extraKm * config.perKmFee, config.maxFee);
  return { shippingFee: fee, distanceKm: Math.round(distanceKm * 100) / 100 };
};
