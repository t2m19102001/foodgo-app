import { query } from "./index.js";
import logger from "../util/logger.js";

// Loi ghi nhat ky KHONG duoc lam hong cau tra loi cho khach
export const recordAiUsage = async ({
  feature, provider, model, ok, error = null, latencyMs, promptTokens = null,
  completionTokens = null, toolNames = [],
}) => {
  try {
    await query(
      `INSERT INTO ai_usage_logs (feature, provider, model, ok, error, latency_ms,
                                  prompt_tokens, completion_tokens, tool_names)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)`,
      [feature, provider, model, ok, error, latencyMs, promptTokens, completionTokens, toolNames]);
  } catch (dbError) {
    logger.error("Ghi ai_usage_logs loi:", dbError.message);
  }
};

export const summarizeAiUsage = async () => (await query(
  `SELECT feature, provider, model, count(*)::int AS calls,
          count(*) FILTER (WHERE ok)::int AS succeeded,
          round(avg(latency_ms) FILTER (WHERE ok))::int AS avg_ms,
          percentile_disc(0.95) WITHIN GROUP (ORDER BY latency_ms) FILTER (WHERE ok) AS p95_ms,
          coalesce(sum(prompt_tokens), 0)::int AS prompt_tokens,
          coalesce(sum(completion_tokens), 0)::int AS completion_tokens,
          min(created_at) AS first_at, max(created_at) AS last_at
   FROM ai_usage_logs GROUP BY 1, 2, 3 ORDER BY 1, 3`)).rows;

export const countAiTools = async () => (await query(
  `SELECT tool, count(*)::int AS calls
   FROM ai_usage_logs, unnest(tool_names) AS tool GROUP BY 1 ORDER BY 2 DESC`)).rows;
