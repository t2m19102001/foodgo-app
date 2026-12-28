// Bao cao su dung AI tu ai_usage_logs (chi doc): npm run ai:report
import "dotenv/config";
import { closeDB } from "../db/index.js";
import { summarizeAiUsage, countAiTools } from "../db/aiUsage.js";

const rows = await summarizeAiUsage();
if (rows.length === 0) {
  console.log("Chưa có lượt gọi AI nào được ghi nhận.");
} else {
  console.log("| Chức năng | Nhà cung cấp | Model | Lượt gọi | Thành công | TB (ms) | p95 (ms) | Token vào | Token ra |");
  console.log("|---|---|---|---|---|---|---|---|---|");
  for (const r of rows) {
    console.log(`| ${r.feature} | ${r.provider} | ${r.model} | ${r.calls} | ${r.succeeded} | ${r.avg_ms ?? "-"} | ${r.p95_ms ?? "-"} | ${r.prompt_tokens} | ${r.completion_tokens} |`);
  }
  console.log("\nTool model đã gọi:", (await countAiTools()).map((t) => `${t.tool} × ${t.calls}`).join(", ") || "không có");
}
await closeDB();
