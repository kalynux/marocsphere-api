import assert from "node:assert/strict";
import { test } from "node:test";
import Anthropic from "@anthropic-ai/sdk";
import type { Conversation } from "../src/brain/brain.ts";
import { ClaudeBrain } from "../src/brain/claude.ts";
import { LocalBrain } from "../src/brain/local.ts";
import { Meter } from "../src/brain/meter.ts";
import { desire } from "./helpers.ts";

const ASKED: [Conversation, string, AbortSignal] = [{ message: "Bonjour", history: [] }, "2026-12-28", new AbortController().signal];
function claude(usage: object, stop_reason = "end_turn", text = JSON.stringify(desire())) {
  return new ClaudeBrain("claude-opus-5-6", new Anthropic({ apiKey: "test", maxRetries: 0, fetch: async () => Response.json({
    id: "m", type: "message", role: "assistant", model: "claude-opus-5-6", stop_reason, stop_sequence: null, content: [{ type: "text", text }], usage,
  }) }));
}

test("the cost adds every kind of token, over the calls of one answer", async () => {
  const meter = new Meter();
  const brain = claude({ input_tokens: 1_000, output_tokens: 500, cache_read_input_tokens: 10_000, cache_creation_input_tokens: 2_000 });
  await brain.readDesire(...ASKED, meter);
  // 1000 x 4 + 500 x 20 + 10000 x 0.2 + 2000 x 5, per million.
  assert.equal(String(meter), "in=13000 out=500 cached=10000 usd=0.0260");
  await brain.readDesire(...ASKED, meter);
  assert.equal(String(meter), "in=26000 out=1000 cached=20000 usd=0.0520");
});

test("an answer that cannot be used is counted too", async () => {
  for (const [stop, text] of [["max_tokens", "{"], ["end_turn", "not json"]] as const) {
    const meter = new Meter();
    await assert.rejects(claude({ input_tokens: 1_000_000, output_tokens: 0 }, stop, text).readDesire(...ASKED, meter));
    assert.equal(String(meter), "in=1000000 out=0 usd=4.0000");
  }
});

test("after a refusal, each model counts at its own price", async () => {
  const meter = new Meter();
  const run = { cache_read_input_tokens: 0, cache_creation_input_tokens: 0 };
  await claude({ input_tokens: 1_000_000, output_tokens: 0, iterations: [
    { type: "message", model: "claude-opus-5-6", input_tokens: 1_000_000, output_tokens: 0, ...run },
    { type: "fallback_message", model: "claude-opus-4-8", input_tokens: 1_000_000, output_tokens: 0, ...run },
  ] }).readDesire(...ASKED, meter);
  assert.equal(String(meter), "in=2000000 out=0 usd=9.0000");
});

test("a local model's tokens are counted, and an unknown price is said", async (t) => {
  t.mock.method(globalThis, "fetch", async () => Response.json({
    choices: [{ finish_reason: "stop", message: { content: JSON.stringify(desire()) } }], usage: { prompt_tokens: 900, completion_tokens: 80 },
  }));
  const meter = new Meter();
  await new LocalBrain("http://model", "m").readDesire(...ASKED, meter);
  assert.equal(String(meter), "in=900 out=80 usd=unknown");
  meter.add("claude-opus-5-6", { input: 1, output: 1 });
  assert.match(String(meter), /usd=unknown/);
});
