-- 017_ai_usage.sql
--
-- Nhat ky ky thuat moi lan goi LLM: model nao, bao nhieu token, mat bao lau,
-- da goi tool gi. Lam minh chung va theo doi chi phi.
--
-- CO Y khong luu user_id va noi dung tin nhan: bang nay chi de do dac, khong
-- duoc tro thanh mot ban sao thu hai cua hoi thoai (xem /privacy).

BEGIN;

CREATE TABLE ai_usage_logs (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  feature           text NOT NULL CHECK (feature IN ('chat', 'search')),
  provider          text NOT NULL,
  model             text NOT NULL,
  ok                boolean NOT NULL,
  error             text,
  latency_ms        integer NOT NULL CHECK (latency_ms >= 0),
  prompt_tokens     integer,
  completion_tokens integer,
  tool_names        text[] NOT NULL DEFAULT '{}',
  created_at        timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ai_usage_logs_created_idx ON ai_usage_logs (created_at DESC);

COMMIT;
