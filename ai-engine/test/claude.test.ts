import assert from "node:assert/strict";
import { test } from "node:test";
import Anthropic from "@anthropic-ai/sdk";
import { ClaudeBrain } from "../src/brain/claude.ts";
import { desire } from "./helpers.ts";

type Turn = { role: "user" | "assistant"; content: string };
/** The real SDK, with the network replaced. */
function brain(text: string, stop_reason = "end_turn") {
  const calls: { messages: { role: string; content: unknown }[] }[] = [];
  const client = new Anthropic({ apiKey: "test", maxRetries: 0, fetch: async (_url, init) => {
    calls.push(JSON.parse(String(init!.body)));
    return Response.json({ id: "m", type: "message", role: "assistant", model: "test", stop_reason, stop_sequence: null,
      content: [{ type: "text", text }], usage: { input_tokens: 1, output_tokens: 1 } });
  } });
  return { claude: new ClaudeBrain("test", client), calls };
}
const read = (b: ClaudeBrain, history: Turn[] = [], signal = new AbortController().signal) =>
  b.readDesire({ message: "Bonjour", history }, "2026-12-28", signal);
const GOOD = JSON.stringify(desire());

test("a complete answer is read", async () => {
  assert.deepEqual(await read(brain(GOOD).claude), desire());
});

test("a cut or refused answer is an error, even when it can be read", async () => {
  for (const stop of ["max_tokens", "refusal", "schema_enforcement_failed"]) {
    await assert.rejects(read(brain(GOOD, stop).claude), new RegExp(stop));
  }
});

test("a history cut before a reply still starts with the traveller", async () => {
  const { claude, calls } = brain(GOOD);
  await read(claude, [{ role: "assistant", content: "A" }, { role: "user", content: "B" }, { role: "assistant", content: "C" }]);
  await read(claude, [{ role: "assistant", content: "A" }]);
  assert.deepEqual(calls.map((c) => c.messages.map((m) => m.role)), [["user", "assistant", "user"], ["user"]]);
});

test("the deadline stops the call to the model", async () => {
  const deadline = new AbortController();
  let stopped = false;
  const client = new Anthropic({ apiKey: "test", maxRetries: 0, fetch: (_url, init) => new Promise((resolve, reject) => {
    init!.signal!.addEventListener("abort", () => { stopped = true; reject(new Error("aborted")); });
    setTimeout(() => resolve(Response.json({})), 500).unref();
    deadline.abort();
  }) });
  await assert.rejects(read(new ClaudeBrain("test", client), [], deadline.signal));
  assert.ok(stopped);
});
