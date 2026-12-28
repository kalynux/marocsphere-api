import assert from "node:assert/strict";
import { test } from "node:test";
import { shortlist } from "../src/agents/authentic.ts";
import { Boussole } from "../src/boussole.ts";
import type { QuestInput } from "../src/brain/brain.ts";
import { desire, item, quest } from "./helpers.ts";

const people = Array.from({ length: 40 }, (_, i) => item(i, { kind: "ARTISAN", name: `Artisan Rang${i}x`, rating: { average: 5 - i / 10, count: 40 - i } }));
const names = (seed: string, message = "") => [...shortlist(people, desire(), new Set(), seed, message).values()].map((i) => i.name);

test("people take turns, whatever their rating, and a conversation keeps its own", () => {
  assert.deepEqual(names("a"), names("a"));
  assert.equal(names("a").length, 8);
  assert.equal(new Set(Array.from({ length: 80 }, (_, i) => names(`c${i}`)).flat()).size, 40);
});

test("the one they ask for by name is always there, first", () => {
  for (const seed of ["a", "b", "c"]) assert.equal(names(seed, "je cherche ARTISAN rang39X svp")[0], "Artisan Rang39x");
});

test("the conversation decides the turn, for the catalogue and the map", async () => {
  const seen: QuestInput[] = [];
  const map = Array.from({ length: 40 }, (_, i) => ({ need: "eat" as const, type: "restaurant", name: `Table ${i}`, city: "Marrakech", lat: 31.6, lng: -8, known: 0 }));
  const engine = new Boussole({ name: "says", readDesire: async () => desire({ needs: ["eat"] }), traceQuest: async (i) => { seen.push(i); return quest(); } },
    { all: async () => people }, [], undefined, map);
  for (const conversationId of ["a", "a", "b"]) {
    await engine.answer({ requestId: "r", conversationId, clientId: "x", message: "bonjour", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  }
  const [a, again, b] = seen;
  assert.deepEqual([again!.catalog, again!.places], [a!.catalog, a!.places]);
  assert.notEqual(b!.catalog, a!.catalog);
  assert.notEqual(b!.places, a!.places);
});
