import assert from "node:assert/strict";
import { test } from "node:test";
import { Boussole } from "../src/boussole.ts";
import type { Desire, Quest } from "../src/brain/brain.ts";
import type { AssistantRequest } from "../src/contract.ts";
import type { Item } from "../src/knowledge/catalog.ts";
import { AnswerMemory } from "../src/knowledge/memory.ts";
import { desire, item, quest } from "./helpers.ts";

const GENERAL = desire({ intent: "question" });
/** How many times the model was asked for these messages, in different conversations. */
async function calls(messages: (string | Partial<AssistantRequest>)[], d: Desire = GENERAL, q: Quest = quest(), days = [0, 0, 0], items: Item[][] = [[item(1)]]) {
  let asked = 0, day = 0, read = 0;
  const engine = new Boussole({ name: "says", readDesire: async () => { asked++; return d; }, traceQuest: async () => q },
    { all: async () => items[Math.min(read++, items.length - 1)]! }, [], () => new Date(Date.UTC(2026, 11, 28 + day, 12)));
  for (const [i, m] of messages.entries()) {
    day = days[i] ?? 0;
    const answer = await engine.answer({ requestId: "r", conversationId: `c${i}`, clientId: `x${i}`, message: "", history: [], lastItinerary: null, ...(typeof m === "string" ? { message: m } : m) }, AbortSignal.timeout(5_000));
    assert.match(answer.reply, /^Voici/);
  }
  return asked;
}

test("a general question already answered is answered again without the model", async () => {
  assert.equal(await calls(["Que porter en hiver ?", "que porter  EN hiver", "Que porter en été ?"]), 2);
});

test("an answer that names or uses a place is never given again to someone else", async () => {
  const twice = ["Que voir ?", "Que voir ?"];
  assert.equal(await calls(twice, GENERAL, quest({ used: ["L1"] })), 2);
  assert.equal(await calls(twice, GENERAL, quest({ reply: "Voici Lieu 1.", names: ["Lieu 1"] })), 2);
  assert.equal(await calls(twice, desire({ intent: "question", needs: ["eat"] })), 2);
  assert.equal(await calls(twice, desire({ intent: "recommendation" })), 2);
});

test("a question that follows a conversation, or tells a story, is never shared", async () => {
  const history = [{ role: "user" as const, content: "Bonjour" }];
  assert.equal(await calls([{ message: "Et en hiver ?", history }, { message: "Et en hiver ?", history }]), 2);
  assert.equal(await calls(["a".repeat(201), "a".repeat(201)]), 2);
});

test("an answer does not outlive its day nor the catalogue it came from", async () => {
  assert.equal(await calls(["Que porter ?", "Que porter ?"], GENERAL, quest(), [0, 1]), 2);
  assert.equal(await calls(["Que porter ?", "Que porter ?"], GENERAL, quest(), [0, 0], [[item(1)], [item(1), item(2)]]), 2);
});

test("the memory is limited, forgets with time, and holds no message", () => {
  const memory = new AnswerMemory(2, 1_000);
  const answer = { reply: "Voici.", sources: [], intent: "question" };
  for (const k of ["a", "b", "c"]) memory.keep(k, answer, GENERAL, quest(), 0);
  assert.equal(memory.get("a", 1), null);
  assert.deepEqual(memory.get("c", 999), answer);
  assert.equal(memory.get("c", 1_000), null);
  const key = memory.key({ requestId: "r", conversationId: "c", clientId: "x", message: "Je m'appelle Karim", history: [] }, [], "2026-12-28");
  assert.match(key!, /^[0-9a-f]{64}$/);
});
