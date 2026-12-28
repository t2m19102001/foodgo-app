// Kiem chung tung tuyen thanh toan: cau hinh -> goi that cong -> so giao dich.
//
//   npm run check:payments
//
// Chi DOC database. Co goi cong thanh toan that o moi truong SANDBOX (tao mot
// yeu cau 10.000d khong ai tra). Neu cong khong phai sandbox thi bo qua buoc goi.
import "dotenv/config";
import { randomUUID } from "node:crypto";
import { query, closeDB } from "../db/index.js";
import { buildPaymentUrl } from "../util/vnpay.js";
import { createOrder as createZalopayOrder } from "../util/zalopay.js";
import {
  availablePaymentMethods, isPaymentMethodAvailable, isPaymentMethodConfigured,
} from "../util/paymentMethods.js";

const probeVnpay = async () => {
  if (!/sandbox/i.test(process.env.VNPAY_URL)) return "bỏ qua (không phải sandbox)";
  const url = buildPaymentUrl({
    txnRef: `probe-${Date.now()}`, amount: 10000, orderInfo: "Kiem tra ket noi", ipAddr: "127.0.0.1",
  });
  // Chi doc lan chuyen huong DAU: fetch khong giu cookie, di tiep se luon ra trang loi
  const response = await fetch(url, { redirect: "manual", headers: { "User-Agent": "Mozilla/5.0" } });
  const finalUrl = new URL(response.headers.get("location") || url, url);
  if (/Error/i.test(finalUrl.pathname)) {
    const code = finalUrl.searchParams.get("code");
    return `TỪ CHỐI, mã lỗi ${code}${code === "71" ? " (website chưa được VNPay duyệt)" : ""}`;
  }
  return response.status === 302 ? "OK, cổng mở trang thanh toán" : `HTTP ${response.status}`;
};

const probeZalopay = async () => {
  const endpoint = process.env.ZALOPAY_ENDPOINT || "https://sb-openapi.zalopay.vn/v2/create";
  if (!/\/\/sb-/i.test(endpoint)) return "bỏ qua (không phải sandbox)";
  try {
    const { orderUrl } = await createZalopayOrder({ orderId: randomUUID(), amount: 10000, description: "Kiem tra ket noi" });
    return orderUrl ? "OK, cổng trả order_url" : "không có order_url";
  } catch (error) {
    return `TỪ CHỐI: ${error.message}`;
  }
};

const probes = { cod: async () => "không cần cổng", vnpay: probeVnpay, zalopay: probeZalopay };

const orders = (await query(
  `SELECT payment_method, count(*)::int AS total,
          count(*) FILTER (WHERE payment_status = 'paid')::int AS paid,
          count(*) FILTER (WHERE status = 'delivered')::int AS delivered
   FROM orders GROUP BY 1`)).rows;

const rows = [];
for (const method of ["cod", "vnpay", "zalopay"]) {
  const stat = orders.find((row) => row.payment_method === method) || { total: 0, paid: 0, delivered: 0 };
  const configured = isPaymentMethodConfigured(method);
  rows.push({
    "Tuyến": method,
    "Đủ khóa": configured ? "có" : "KHÔNG",
    "Đang bật cho khách": isPaymentMethodAvailable(method) ? "có" : "không",
    "Gọi thử cổng": configured ? await probes[method]().catch((e) => `lỗi mạng: ${e.message}`) : "-",
    "Số đơn": stat.total, "Đã trả": stat.paid, "Đã giao": stat.delivered,
  });
}
console.log(`Thời điểm kiểm tra: ${new Date().toISOString()}\n`);
const columns = Object.keys(rows[0]);
console.log(`| ${columns.join(" | ")} |\n|${columns.map(() => "---").join("|")}|`);
for (const row of rows) console.log(`| ${columns.map((column) => row[column]).join(" | ")} |`);
console.log("\nApp đang hiển thị:", availablePaymentMethods().map((m) => m.id + (m.sandbox ? " (sandbox)" : "")).join(", "));

// Giao dich that khong the co gio tra tien SOM HON gio tao don
const suspicious = (await query(
  `SELECT p.vnp_transaction_no, p.vnp_pay_date, o.created_at
   FROM payments p JOIN orders o ON o.id = p.order_id
   WHERE p.vnp_pay_date ~ '^[0-9]{14}$'
     AND to_timestamp(p.vnp_pay_date, 'YYYYMMDDHH24MISS')::timestamp
         < date_trunc('second', o.created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')`)).rows;
if (suspicious.length > 0) {
  console.log("\nCẢNH BÁO - giao dịch có dấu hiệu GIẢ LẬP (trả tiền trước khi tạo đơn), không dùng làm minh chứng:");
  for (const row of suspicious) console.log(`  mã ${row.vnp_transaction_no}, trả lúc ${row.vnp_pay_date}, đơn tạo ${row.created_at.toISOString()}`);
}
await closeDB();
