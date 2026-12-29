/** The engine's settings, read once at start. A wrong one stops the start and names the variable. */
export interface Config {
  host: string;
  port: number;
  webhookSecret: string;
  apiBaseUrl: string;
  brain: "claude" | "alibaba" | "local" | "offline";
  model: string;
  /** Another model of the same workspace, asked when the first is down or its quota is used up. Null: none, and the traveller is told. */
  backupModel: string | null;
  /** The open model's server, for BRAIN=local. */
  localUrl: string;
  /** The workspace's address in Model Studio, for BRAIN=alibaba. */
  alibabaUrl: string;
  alibabaKey: string;
  /** Written by `npm run import:traditions`; without it the answers have no such background. */
  traditionsFile: string | null;
  /** The API waits 60 s (AI_ASSISTANT_TIMEOUT): we give up a little earlier, with a clean error. */
  answerTimeoutMs: number;
  /** Answers written at the same time, each up to two calls to the model, one after the other. */
  maxActive: number;
  catalogTtlMs: number;
}

export function readConfig(env: Record<string, string | undefined>): Config {
  const problems: string[] = [];
  const number = (name: string, fallback: number, min: number, max: number): number => {
    const raw = env[name];
    if (raw === undefined || raw === "") return fallback;
    const n = Number(raw);
    if (!Number.isInteger(n) || n < min || n > max) problems.push(`${name} must be a whole number from ${min} to ${max}`);
    return n;
  };
  const webhookSecret = env.AI_WEBHOOK_SECRET ?? "";
  if (webhookSecret.length < 32) problems.push("AI_WEBHOOK_SECRET must have at least 32 characters");
  const apiBaseUrl = (env.API_BASE_URL ?? "").replace(/\/+$/, "");
  if (!/^https?:\/\//.test(apiBaseUrl)) problems.push("API_BASE_URL must be an http(s) address");
  const brain = env.BRAIN || "claude";
  if (brain !== "claude" && brain !== "alibaba" && brain !== "local" && brain !== "offline") {
    problems.push("BRAIN must be claude, alibaba, local or offline");
  }
  const localUrl = (env.LOCAL_LLM_URL || "http://127.0.0.1:8091").replace(/\/+$/, "");
  if (!/^https?:\/\//.test(localUrl)) problems.push("LOCAL_LLM_URL must be an http(s) address");
  // The console shows the address with /v1 at its end.
  const alibabaUrl = (env.ALIBABA_LLM_URL ?? "").replace(/\/+$/, "").replace(/\/v1$/, "");
  const alibabaKey = env.ALIBABA_API_KEY ?? "";
  if (brain === "alibaba") {
    // The key and the travellers' messages travel there: https, and Alibaba's own machines only.
    if (!/^https:\/\/[a-z0-9.-]+\.aliyuncs\.com\/compatible-mode$/i.test(alibabaUrl)) {
      problems.push("ALIBABA_LLM_URL must be https://<workspace>.<region>.maas.aliyuncs.com/compatible-mode/v1");
    }
    if (!alibabaKey) problems.push("ALIBABA_API_KEY is missing");
  }
  if (env.LLM_BACKUP_MODEL && brain !== "alibaba") problems.push("LLM_BACKUP_MODEL is for BRAIN=alibaba only");
  if (brain === "offline" && env.NODE_ENV === "production") {
    problems.push("BRAIN=offline is for development only");
  }
  const config: Config = {
    host: env.HOST || "127.0.0.1",
    port: number("PORT", 8090, 0, 65535),
    webhookSecret,
    apiBaseUrl,
    brain: brain === "offline" || brain === "local" || brain === "alibaba" ? brain : "claude",
    model: env.LLM_MODEL || (brain === "local" ? "local" : brain === "alibaba" ? "qwen4-35b-a3b" : "claude-opus-5-6"),
    backupModel: env.LLM_BACKUP_MODEL || null,
    localUrl,
    alibabaUrl,
    alibabaKey,
    traditionsFile: env.TRADITIONS_FILE || null,
    answerTimeoutMs: number("ANSWER_TIMEOUT_MS", 55_000, 1_000, 600_000),
    maxActive: number("MAX_ACTIVE_ANSWERS", 8, 1, 1_000),
    catalogTtlMs: number("CATALOG_TTL_MS", 300_000, 0, 86_400_000),
  };
  if (problems.length > 0) throw new Error(`Wrong settings:\n- ${problems.join("\n- ")}`);
  return config;
}
