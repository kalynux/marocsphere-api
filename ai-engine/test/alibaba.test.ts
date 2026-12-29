import assert from "node:assert/strict";
import { type TestContext, test } from "node:test";
import { AlibabaBrain } from "../src/brain/alibaba.ts";
import { brainOf } from "../src/brain/choose.ts";
import { Meter } from "../src/brain/meter.ts";
import { readConfig } from "../src/config.ts";
import { desire } from "./helpers.ts";

const URL = "https://ws1.ap-southeast-1.maas.aliyuncs.com/compatible-mode";
const SETTINGS = { AI_WEBHOOK_SECRET: "s".repeat(32), API_BASE_URL: "http://localhost:8080", BRAIN: "alibaba", ALIBABA_LLM_URL: `${URL}/v1/`, ALIBABA_API_KEY: "sk-test" };

function answer(t: TestContext, content: string, status = 200) {
  const sent: { url: string; headers: Record<string, string>; body: Record<string, unknown> & { messages: { content: string }[] } }[] = [];
  t.mock.method(globalThis, "fetch", async (url: string, init: RequestInit) => {
    sent.push({ url, headers: init.headers as Record<string, string>, body: JSON.parse(String(init.body)) });
    return Response.json({
      choices: [{ finish_reason: "stop", message: { content } }],
      usage: { prompt_tokens: 1_000_000, completion_tokens: 1_000_000, prompt_tokens_details: { cached_tokens: 500_000 } },
    }, { status });
  });
  return sent;
}
const read = (meter = new Meter()) => new AlibabaBrain(URL, "qwen4-35b-a3b", "sk-test")
  .readDesire({ message: "Bonjour", history: [] }, "2026-12-28", new AbortController().signal, meter);

test("Qwen at Alibaba is asked with the key, without thinking, and with the enforced schema", async (t) => {
  const [meter, sent] = [new Meter(), answer(t, JSON.stringify(desire()))];
  assert.deepEqual(await read(meter), desire());
  const { url, headers, body } = sent[0]!;
  assert.equal(url, `${URL}/v1/chat/completions`);
  assert.equal(headers.authorization, "Bearer sk-test");
  assert.equal(body.model, "qwen4-35b-a3b");
  assert.equal(body.enable_thinking, false);
  assert.deepEqual((body.messages[0]!.content as unknown as object[]).map((c) => ({ ...c, text: "" })), [{ type: "text", text: "", cache_control: { type: "ephemeral" } }]);
  assert.equal((body.response_format as { type: string }).type, "json_schema");
  assert.match(JSON.stringify(body.response_format), /"strict":true.*"changesTrip"/);
  // 500000 x 0.06 + 1000000 x 0.36 + 500000 x 0.003, per million.
  assert.equal(String(meter), "in=1000000 out=1000000 cached=500000 usd=0.3915");
});

test("an answer that does not follow the schema is refused, and an error never shows the key", async (t) => {
  answer(t, JSON.stringify({ ...desire(), pace: "fast" }));
  await assert.rejects(read());
  t.mock.restoreAll();
  answer(t, "", 401);
  await assert.rejects(read(), (e: Error) => /alibaba model answered 401/.test(e.message) && !e.message.includes("sk-test"));
});

test("the start wants Alibaba's own https address and a key", () => {
  const config = readConfig(SETTINGS);
  assert.deepEqual([config.brain, config.alibabaUrl, config.model], ["alibaba", URL, "qwen4-35b-a3b"]);
  for (const wrong of ["", "http://ws1.ap-southeast-1.maas.aliyuncs.com/compatible-mode/v1", "https://aliyuncs.com.example.org/compatible-mode/v1", "https://ws1.maas.aliyuncs.com"]) {
    assert.throws(() => readConfig({ ...SETTINGS, ALIBABA_LLM_URL: wrong }), /ALIBABA_LLM_URL/, wrong);
  }
  assert.throws(() => readConfig({ ...SETTINGS, ALIBABA_API_KEY: "" }), /ALIBABA_API_KEY/);
  assert.doesNotThrow(() => readConfig({ ...SETTINGS, BRAIN: "claude", ALIBABA_LLM_URL: "", ALIBABA_API_KEY: "" }));
});

test("when the first model is down, the backup answers; a late one is not asked", async (t) => {
  const warned = t.mock.method(console, "warn", () => {});
  const asked: string[] = [];
  t.mock.method(globalThis, "fetch", async (_url: string, init: RequestInit) => {
    const { model } = JSON.parse(String(init.body));
    asked.push(model);
    return model === "first" ? Response.json({}, { status: 403 }) : Response.json({ choices: [{ finish_reason: "stop", message: { content: JSON.stringify(desire()) } }] });
  });
  const brain = brainOf(readConfig({ ...SETTINGS, LLM_MODEL: "first", LLM_BACKUP_MODEL: "second" }));
  const ask = (signal: AbortSignal, from = brain) => from.readDesire({ message: "Bonjour", history: [] }, "2026-12-29", signal, new Meter());
  assert.deepEqual(await ask(new AbortController().signal), desire());
  assert.deepEqual(asked, ["first", "second"]);
  assert.match(String(warned.mock.calls[0]!.arguments[0]), /answered 403/);
  await assert.rejects(ask(AbortSignal.abort()));
  assert.deepEqual(asked, ["first", "second", "first"]);
  await assert.rejects(ask(new AbortController().signal, brainOf(readConfig({ ...SETTINGS, LLM_MODEL: "first" }))), /answered 403/);
  assert.throws(() => readConfig({ ...SETTINGS, BRAIN: "claude", LLM_BACKUP_MODEL: "second" }), /LLM_BACKUP_MODEL/);
});
