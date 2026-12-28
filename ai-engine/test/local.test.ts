import assert from "node:assert/strict";
import { type TestContext, test } from "node:test";
import { LocalBrain } from "../src/brain/local.ts";
import { desire } from "./helpers.ts";

const GOOD = JSON.stringify(desire());
function server(t: TestContext, content: string, finish_reason = "stop", status = 200) {
  const sent: { signal: AbortSignal; body: { messages: { role: string; content: string }[]; response_format: { type: string } } }[] = [];
  t.mock.restoreAll();
  t.mock.method(globalThis, "fetch", async (_url: string, init: RequestInit) => {
    sent.push({ signal: init.signal!, body: JSON.parse(String(init.body)) });
    return Response.json({ choices: [{ finish_reason, message: { content } }] }, { status });
  });
  return sent;
}
const read = (signal = new AbortController().signal) => new LocalBrain("http://model", "m")
  .readDesire({ message: "Bonjour", history: [{ role: "assistant", content: "A" }] }, "2026-12-28", signal);

test("a local model's answer is read, asked with the schema and the deadline", async (t) => {
  const deadline = new AbortController();
  const sent = server(t, GOOD);
  assert.deepEqual(await read(deadline.signal), desire());
  assert.deepEqual(sent[0]!.body.messages.map((m) => m.role), ["system", "user"]);
  assert.equal(sent[0]!.body.response_format.type, "json_schema");
  assert.equal(sent[0]!.signal, deadline.signal);
});

test("a local answer that is cut, malformed or refused is an error", async (t) => {
  server(t, GOOD, "length");
  await assert.rejects(read(), /length/);
  server(t, JSON.stringify({ ...desire(), pace: "fast" }));
  await assert.rejects(read());
  server(t, GOOD, "stop", 500);
  await assert.rejects(read(), /answered 500/);
});
