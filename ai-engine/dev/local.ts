/** `npm run dev`: the engine and the stand-in for the API, on this computer only. `.env` or the environment can name a model: BRAIN=claude, alibaba or local. */
import { existsSync } from "node:fs";
import type { AddressInfo } from "node:net";
import { createMockApi } from "./mock-api.ts";

const api = createMockApi();
api.listen(0, "127.0.0.1", async () => {
  process.env.API_BASE_URL ||= `http://127.0.0.1:${(api.address() as AddressInfo).port}`;
  process.env.AI_WEBHOOK_SECRET ||= "local-development-secret-not-for-a-server";
  process.env.BRAIN ||= "offline";
  const traditions = `${import.meta.dirname}/../data/traditions.json`;
  if (existsSync(traditions)) process.env.TRADITIONS_FILE ||= traditions;
  await import("../src/main.ts");
});
