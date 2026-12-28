// Nguon chan ly DUY NHAT cho cau hoi "phuong thuc nao dang dung duoc?".
// Truoc day app luon hien ca 3 phuong thuc, ke ca cong chua cau hinh: khach
// chon ZaloPay thi don da tao, kho da tru, roi moi bao loi 502.
//
// Mot cong chi bat khi DU khoa trong .env VA (neu co dat PAYMENT_METHODS) nam
// trong danh sach do. PAYMENT_METHODS dung de tat mot cong da co khoa nhung
// chua duoc duyet, vd VNPay tra loi 71 "website not approved".
// COD khong phu thuoc ben ngoai nen luon bat.

export const ALL_PAYMENT_METHODS = ["cod", "vnpay", "zalopay"];

const has = (...names) => names.every((name) => (process.env[name] || "").trim() !== "");

const isConfigured = {
  cod: () => true,
  vnpay: () => has("VNPAY_TMN_CODE", "VNPAY_HASH_SECRET", "VNPAY_URL", "VNPAY_RETURN_URL"),
  zalopay: () => has("ZALOPAY_APP_ID", "ZALOPAY_KEY1", "ZALOPAY_KEY2"),
};

// Cong sandbox khong tru tien that - app phai noi ro voi khach
const isSandbox = {
  cod: () => false,
  vnpay: () => /sandbox/i.test(process.env.VNPAY_URL || ""),
  zalopay: () => /\/\/sb-/i.test(process.env.ZALOPAY_ENDPOINT || "https://sb-openapi.zalopay.vn/v2/create"),
};

export const isPaymentMethodConfigured = (method) => Boolean(isConfigured[method]?.());

export const isPaymentMethodAvailable = (method) => {
  if (method === "cod") return true;
  const allowed = (process.env.PAYMENT_METHODS || "")
    .split(",").map((value) => value.trim().toLowerCase()).filter(Boolean);
  if (allowed.length > 0 && !allowed.includes(method)) return false;
  return isPaymentMethodConfigured(method);
};

export const availablePaymentMethods = () => ALL_PAYMENT_METHODS
  .filter(isPaymentMethodAvailable)
  .map((id) => ({ id, sandbox: isSandbox[id]() }));
