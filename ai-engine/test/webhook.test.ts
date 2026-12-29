import assert from "node:assert/strict";
import { once } from "node:events";
import type { Server } from "node:http";
import type { AddressInfo } from "node:net";
import { after, before, test } from "node:test";
import Anthropic from "@anthropic-ai/sdk";
import { createMockApi, LISTS } from "../dev/mock-api.ts";
import { Boussole } from "../src/boussole.ts";
import type { Brain } from "../src/brain/brain.ts";
import { ClaudeBrain } from "../src/brain/claude.ts";
import { OfflineBrain } from "../src/brain/offline.ts";
import { readConfig } from "../src/config.ts";
import type { AssistantResponse } from "../src/contract.ts";
import { Catalog } from "../src/knowledge/catalog.ts";
import { createEngineServer } from "../src/server.ts";

const SECRET = "s".repeat(40);
const servers: Server[] = [];
let api = "";

async function listen(server: Server): Promise<string> {
  servers.push(server);
  server.listen(0, "127.0.0.1");
  await once(server, "listening");
  return `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
}
const engine = (brain: Brain, answerTimeoutMs = 5_000, base = api, maxActive = 8) =>
  listen(createEngineServer(new Boussole(brain, new Catalog(base, 60_000)), { webhookSecret: SECRET, answerTimeoutMs, maxActive }));
const ask = (url: string, body: unknown, secret = SECRET, path = "/webhook/assistant") => fetch(url + path, {
  method: "POST", headers: { "x-webhook-secret": secret }, body: typeof body === "string" ? body : JSON.stringify(body),
});
const request = (message: string) => ({ requestId: "r", conversationId: "c", clientId: "client-secret-id", message, history: [] });

before(async () => { api = await listen(createMockApi()); });
after(() => servers.forEach((s) => { s.closeAllConnections(); s.close(); }));

test("a trip follows the contract, with real ids only and an exact budget", async () => {
  const res = await ask(await engine(new OfflineBrain()), request("Un itinéraire calme de 3 jours à Marrakech"));
  assert.equal(res.status, 200);
  const answer = await res.json() as AssistantResponse;
  assert.equal(answer.intent, "itinerary");
  assert.equal(answer.itinerary!.days.length, 3);
  const known = new Map(Object.values(LISTS).flat().map((e) => [(e as { id: string }).id, e as Record<string, number>]));
  let total = 0;
  for (const s of answer.itinerary!.days.flatMap((d) => d.stops)) {
    if (s.kind === "NOTE") { assert.ok(s.title && !s.refId); continue; }
    assert.ok(known.has(s.refId!) && s.title);
    total += known.get(s.refId!)!.entryFee ?? known.get(s.refId!)!.pricePerPerson ?? 0;
  }
  assert.ok(total > 0 && answer.reply.includes(`${total / 100} MAD`), answer.reply);
  assert.ok(answer.sources.length > 0 && answer.sources.length <= 20);
});

test("a wrong secret, a wrong body and an unknown path are refused", async () => {
  const url = await engine(new OfflineBrain());
  assert.equal((await ask(url, request("Bonjour"), "wrong")).status, 401);
  assert.equal((await ask(url, "not json")).status, 400);
  assert.equal((await ask(url, { message: "Bonjour" })).status, 400);
  assert.equal((await ask(url, request("x"), SECRET, "/webhook/other")).status, 404);
  assert.equal((await ask(url, {}, SECRET, "/webhook/pricing")).status, 501);
  assert.equal((await fetch(`${url}/healthz`)).status, 200);
});

test("the brain never receives the client's id", async () => {
  let seen = "";
  const offline = new OfflineBrain();
  const spy: Brain = {
    name: "spy",
    readDesire: (...args) => { seen += JSON.stringify(args); return offline.readDesire(args[0]); },
    traceQuest: (input) => { seen += JSON.stringify(input); return offline.traceQuest(input); },
  };
  assert.equal((await ask(await engine(spy), request("2 jours à Fès"))).status, 200);
  assert.ok(seen.includes("Fès") && !seen.includes("client-secret-id"));
});

test("a model that fails, or is too slow, gives an error without details", async () => {
  const failing: Brain = { ...new OfflineBrain(), name: "f", readDesire: () => Promise.reject(new Error("private")), traceQuest: () => Promise.reject(new Error("x")) };
  const res = await ask(await engine(failing), request("Bonjour"));
  assert.equal(res.status, 502);
  assert.ok(!(await res.text()).includes("private"));
  let aborted = false;
  const slow: Brain = { ...failing, readDesire: (_c, _t, signal) => new Promise(() => signal.addEventListener("abort", () => { aborted = true; })) };
  assert.equal((await ask(await engine(slow, 100), request("Bonjour"))).status, 502);
  assert.ok(aborted);
});

test("too many answers at once are refused before the model is called, and a place comes back", async () => {
  const offline = new OfflineBrain();
  let calls = 0;
  let open = () => {};
  const gate = new Promise<void>((resolve) => { open = resolve; });
  const held: Brain = {
    name: "held",
    readDesire: async (...args) => { calls++; await gate; return offline.readDesire(args[0]); },
    traceQuest: (input) => offline.traceQuest(input),
  };
  const url = await engine(held, 5_000, api, 2);
  const asked = Array.from({ length: 5 }, () => ask(url, { ...request("2 jours à Fès"), history: [{ role: "user", content: "Bonjour" }] }).then((r) => r.status));
  // The refused ones answer while the two others are still held.
  const refused: number[] = [];
  await new Promise<void>((resolve) => asked.forEach((a) => a.then((s) => { if (refused.push(s) === 3) resolve(); })));
  assert.deepEqual(refused, [503, 503, 503]);
  assert.equal(calls, 2);
  assert.equal((await fetch(`${url}/healthz`)).status, 200);
  open();
  assert.deepEqual((await Promise.all(asked)).sort(), [200, 200, 503, 503, 503]);
  assert.equal((await ask(url, request("2 jours à Fès"))).status, 200);
});

test("a failure gives its place back, and stops the model's call still running", async () => {
  let aborted = 0;
  const waiting: Brain = {
    ...new OfflineBrain(), name: "w", traceQuest: () => Promise.reject(new Error("x")),
    readDesire: (_c, _t, signal) => new Promise((_, reject) => signal.addEventListener("abort", () => { aborted++; reject(new Error("aborted")); })),
  };
  // The API's lists fail at once, long before the deadline.
  const url = await engine(waiting, 5_000, "http://127.0.0.1:1", 1);
  for (const n of [1, 2]) {
    assert.equal((await ask(url, { ...request("Et demain ?"), history: [{ role: "user", content: "Bonjour" }] })).status, 502);
    assert.equal(aborted, n);
  }
});

test("an API that does not answer gives an error, never an answer from nothing", async () => {
  assert.equal((await ask(await engine(new OfflineBrain(), 5_000, "http://127.0.0.1:1"), request("2 jours à Fès"))).status, 502);
});

test("wrong settings stop the start, and offline is refused in production", () => {
  const good = { AI_WEBHOOK_SECRET: SECRET, API_BASE_URL: "http://localhost:8080/" };
  assert.equal(readConfig(good).apiBaseUrl, "http://localhost:8080");
  assert.throws(() => readConfig({}), /AI_WEBHOOK_SECRET[\s\S]*API_BASE_URL/);
  for (const wrong of [{ AI_WEBHOOK_SECRET: "s".repeat(31) }, { API_BASE_URL: "localhost:8080" }, { BRAIN: "gpt" }, { PORT: "70000" }, { PORT: "x" }, { MAX_ACTIVE_ANSWERS: "0" }]) {
    assert.throws(() => readConfig({ ...good, ...wrong }), new RegExp(Object.keys(wrong)[0]!), JSON.stringify(wrong));
  }
  assert.throws(() => readConfig({ ...good, BRAIN: "offline", NODE_ENV: "production" }), /development only/);
});

test("the log gives each answer's tokens and cost, failed ones included", async (t) => {
  const offline = new OfflineBrain();
  const counting = (fail: boolean): Brain => ({
    name: "c",
    readDesire: (c, _t, _s, meter) => { meter.add("claude-opus-5-6", { input: 1_000, output: 100 }); return offline.readDesire(c); },
    traceQuest: (input, _s, meter) => {
      meter.add("claude-opus-5-6", { input: 5_000, output: 1_000 });
      return fail ? Promise.reject(new Error("x")) : offline.traceQuest(input);
    },
  });
  const log: string[] = [];
  for (const level of ["error", "info"] as const) t.mock.method(console, level, (line: string) => { log.push(line); });
  for (const fail of [false, true]) await ask(await engine(counting(fail)), request("2 jours à Fès"));
  assert.equal(log.length, 2);
  for (const line of log) assert.match(line, /in=6000 out=1100 usd=0\.0460/);
});

test("a body too large is refused", async () => {
  assert.equal((await ask(await engine(new OfflineBrain()), request("a".repeat(2_000_001)))).status, 413);
});

test("the log never quotes the traveller, even when the model's answer cannot be read", async (t) => {
  const client = new Anthropic({ apiKey: "test", maxRetries: 0, fetch: async () => Response.json({
    id: "m", type: "message", role: "assistant", model: "test", stop_reason: "end_turn", stop_sequence: null,
    content: [{ type: "text", text: "secret-du-voyageur" }], usage: { input_tokens: 1, output_tokens: 1 },
  }) });
  const log: unknown[] = [];
  for (const level of ["error", "info", "warn"] as const) t.mock.method(console, level, (...line: unknown[]) => { log.push(line); });
  assert.equal((await ask(await engine(new ClaudeBrain("test", client)), request("Bonjour"))).status, 502);
  assert.match(JSON.stringify(log), /failed after/);
  assert.doesNotMatch(JSON.stringify(log), /secret|voyageur/);
});
