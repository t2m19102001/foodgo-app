// Tinh diem SUS va ket qua nhiem vu tu hai file CSV canh file nay.
//   node docs/thuc-nghiem/tinh-diem.mjs [thu_muc_chua_csv]
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { join } from "node:path";

const dir = process.argv[2] || fileURLToPath(new URL(".", import.meta.url));
const fail = (message) => { console.error(message); process.exit(1); };

// trim() bo luon ky tu BOM Excel them vao dau file. ghi_chu la cot cuoi nen
// duoc phep chua dau phay.
const read = (name) => {
  const [head, ...lines] = readFileSync(join(dir, name), "utf8").trim().split(/\r?\n/).filter((l) => l.trim());
  const columns = head.split(",");
  return lines.map((line) => {
    const cells = line.split(",");
    return Object.fromEntries(columns.map((column, i) => [
      column, (i === columns.length - 1 ? cells.slice(i).join(",") : cells[i] ?? "").trim()]));
  });
};
const mean = (values) => values.reduce((sum, value) => sum + value, 0) / values.length;
const median = (values) => {
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2;
};

const sus = read("ket-qua-sus.csv");
const tasks = read("ket-qua-nhiem-vu.csv");
if (sus.length === 0 || tasks.length === 0) fail("CHƯA CÓ SỐ LIỆU: cần chạy thử nghiệm với người thật trước.");
if (new Set(sus.map((row) => row.ma_nguoi)).size !== sus.length) fail("Có mã người bị trùng trong ket-qua-sus.csv");

const scores = sus.map((row) => {
  let total = 0;
  for (let i = 1; i <= 10; i += 1) {
    const value = Number(row[`q${i}`]);
    if (!Number.isInteger(value) || value < 1 || value > 5) fail(`${row.ma_nguoi}: q${i} phải là số nguyên 1-5`);
    total += i % 2 ? value - 1 : 5 - value;
  }
  return total * 2.5;
});

console.log("| Người | SUS |\n|---|---|");
sus.forEach((row, i) => console.log(`| ${row.ma_nguoi} | ${scores[i]} |`));
console.log(`\nSUS: n = ${scores.length}, trung bình ${mean(scores).toFixed(1)}, thấp nhất ${Math.min(...scores)}, cao nhất ${Math.max(...scores)}\n`);

console.log("| Nhiệm vụ | Tự làm được | Thời gian trung vị (giây, chỉ người làm được) | Số lỗi trung bình |\n|---|---|---|---|");
for (const id of [...new Set(tasks.map((row) => row.nhiem_vu))].sort()) {
  const rows = tasks.filter((row) => row.nhiem_vu === id);
  for (const row of rows) {
    if (!/^[01]$/.test(row.hoan_thanh)) fail(`${row.ma_nguoi} ${id}: hoan_thanh phải là 0 hoặc 1`);
    if (!/^\d+$/.test(row.giay) || !/^\d+$/.test(row.so_loi)) fail(`${row.ma_nguoi} ${id}: giay và so_loi phải là số nguyên`);
  }
  const done = rows.filter((row) => row.hoan_thanh === "1");
  console.log(`| ${id} | ${done.length}/${rows.length} | ${done.length ? median(done.map((row) => Number(row.giay))) : "-"} | ${mean(rows.map((row) => Number(row.so_loi))).toFixed(1)} |`);
}
