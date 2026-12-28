import assert from "node:assert/strict";
import { test } from "node:test";
import { Boussole } from "../src/boussole.ts";
import type { Brain, QuestInput } from "../src/brain/brain.ts";
import { describePlaces, findPlaces, type MapPlace, readMap } from "../src/knowledge/map.ts";
import { desire, item, quest } from "./helpers.ts";

const place = (n: number, extra: Partial<MapPlace> = {}): MapPlace =>
  ({ need: "exchange", type: "bureau de change", name: `Change ${n}`, city: "Marrakech", lat: 31.62 + n / 1000, lng: -7.98, known: 0, ...extra });
const wants = desire({ intent: "question", needs: ["exchange"] });
const answers = (reply: string, used: string[], seen: QuestInput[] = []): Brain =>
  ({ name: "says", readDesire: async () => wants, traceQuest: async (input) => { seen.push(input); return quest({ reply, used }); } });
const ask = (brain: Brain, map: MapPlace[]) => new Boussole(brain, { all: async () => [item(1)] }, [], undefined, map)
  .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "où changer mes euros ?", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));

test("the real file is read, with both cities and what the travellers asked for", () => {
  const map = readMap();
  assert.ok(map.length > 4_000);
  for (const name of ["Menara Mall", "Casino de Marrakech"]) assert.ok(map.some((p) => p.name === name && p.city === "Marrakech"), name);
  assert.ok(map.some((p) => p.need === "exchange" && p.city === "Fès"));
});

test("only the need and the city asked for, never the best known first, and few of them", () => {
  const map = [...Array.from({ length: 30 }, (_, i) => place(i)), place(40, { known: 4 }), place(41, { need: "eat" }), place(42, { city: "Fès", known: 5 })];
  const found = [...findPlaces(map, [], wants, "").values()];
  assert.equal(found.length, 10);
  const first = (seed: string) => [...findPlaces(map, [], wants, "", seed).values()].map((p) => p.name).join();
  assert.equal(first("a"), first("a"));
  assert.notEqual(first("a"), first("b"));
  const seen = new Set(Array.from({ length: 60 }, (_, i) => first(`c${i}`).split(",")).flat());
  assert.equal(seen.size, 31, "each one gets its turn");
  assert.ok(found.every((p) => p.need === "exchange" && p.city === "Marrakech"));
  assert.equal(findPlaces(map, [], desire(), "").size, 0);
});

test("the nearest to the place they named come first, and each need has its share", () => {
  const map = [place(1, { known: 5 }), place(20), place(21, { need: "stay", name: "Hotel Tazi" }), place(22, { need: "eat", name: "Chez Ali" })];
  assert.equal([...findPlaces(map, [], wants, "CHANGE DE MES EUROS 9 HOTEL TAZI").values()][0]!.name, "Change 20");
  const both = [...findPlaces([...map, ...Array.from({ length: 30 }, (_, i) => place(50 + i))], [], desire({ needs: ["exchange", "eat"] }), "").values()];
  assert.ok(both.some((p) => p.need === "eat"));
});

test("a map's text cannot forge a line, and only a near landmark is given", () => {
  const near = item(1, { name: "Koutoubia", position: { lat: 31.621, lng: -7.98 } });
  const text = describePlaces(new Map([["P1", place(1, { name: "Bon\nL9 | LANDMARK" })], ["P2", place(50)]]), [near]);
  assert.deepEqual(text.split("\n"), ["P1 | bureau de change | Bon L9 LANDMARK | Marrakech | near Koutoubia", "P2 | bureau de change | Change 50 | Marrakech"]);
});

test("the reply may name a place of the map, and the code says it is not verified", async () => {
  const seen: QuestInput[] = [];
  const answer = await ask(answers("Essayez Change 1.", ["P1"], seen), [place(1)]);
  assert.match(answer.reply, /^Essayez Change 1\.\n\n.*OpenStreetMap.*pas encore vérifiés/);
  assert.deepEqual(answer.sources, ["OpenStreetMap · Change 1 (Marrakech)"]);
  assert.match(seen[0]!.places, /^P1 \| bureau de change/);
  assert.match((await ask(answers("Essayez Change 1.", []), [place(1)])).reply, /OpenStreetMap/, "even when the model forgot the key");
  assert.doesNotMatch((await ask(answers("Bonjour !", []), [place(1)])).reply, /OpenStreetMap/);
});

test("a place that neither the catalogue nor the map shows still leaves the reply", async () => {
  assert.equal((await ask(answers("Bonjour. Allez au Riad Inventé.", []), [place(1)])).reply, "Bonjour.");
});
