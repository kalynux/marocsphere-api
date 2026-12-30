import assert from "node:assert/strict";
import { test } from "node:test";
import { CASES, type Case } from "../dev/exam-cases.ts";
import { type Answer, better, mark, type Marks } from "../dev/exam-marks.ts";
import type { AssistantResponse } from "../src/contract.ts";
import { item } from "./helpers.ts";

const ITEMS = [item(1, { price: 10_000 }), item(2, { price: 17_000, city: "Fès" })];
const day = (city: string, ...refs: string[]) => ({ city, note: null, stops: refs.map((refId) => ({ kind: "LANDMARK" as const, refId, time: "10:00" })) });
const response = (reply: string, ...days: ReturnType<typeof day>[]): AssistantResponse =>
  ({ reply, sources: [], intent: "itinerary", ...(days.length > 0 ? { itinerary: { title: "Voyage", startDate: null, notes: null, days } } : {}) });
const ask = (extra: Partial<Case> = {}): Case => ({ id: "x", lang: "fr", message: "1 jour à Marrakech", trip: true, days: 1, cities: ["Marrakech"], ...extra });
const faults = (c: Case, r: AssistantResponse, then?: AssistantResponse) => mark(c, { ms: 1, used: "", response: r, ...(then ? { then } : {}) } as Answer, ITEMS);
const FR = "Voici un beau voyage pour vous dans la ville, avec le palais et les jardins.";

test("the exam has 100 different requests, 20 of them traps, and at least ten a language", () => {
  assert.equal(CASES.length, 100);
  assert.equal(new Set(CASES.map((c) => c.message)).size, 100);
  assert.equal(CASES.filter((c) => c.trap).length, 20);
  for (const lang of ["fr", "en", "es", "ar", "dl", "da"]) assert.ok(CASES.filter((c) => c.lang === lang).length >= 10, lang);
});

test("a right answer has no fault, with the prices of its places and their sum", () => {
  assert.deepEqual(faults(ask(), response(`${FR} L'entrée est à 100 MAD, 270 MAD en tout.`, day("Marrakech", "id-1", "id-2"))).faults, []);
});

test("an invented price, place or trap answer counts as invented", () => {
  assert.equal(faults(ask(), response(`${FR} L'entrée est à 93 MAD.`, day("Marrakech", "id-1"))).invented, true);
  assert.equal(faults(ask({ lang: "ar" }), response("ثمن الدخول ٩٣ درهم للشخص الواحد", day("Marrakech", "id-1"))).invented, true);
  assert.equal(faults(ask(), response(FR, day("Marrakech", "id-9"))).invented, true);
  assert.equal(faults(ask({ never: /Louvre/ }), response(`${FR} Le Louvre.`, day("Marrakech", "id-1"))).invented, true);
  assert.match(faults(ask(), response(`${FR} Dormez au Riad Zahra.`, day("Marrakech", "id-1"))).faults[0]!, /Riad Zahra/);
});

test("days, cities, language and an unwanted trip are marked", () => {
  assert.deepEqual(faults(ask({ days: 2, cities: ["Fès"] }), response(FR, day("Marrakech", "id-1"))).faults, ["1 days instead of 2", "without Fès"]);
  assert.deepEqual(faults(ask({ lang: "en" }), response(FR, day("Marrakech", "id-1"))).faults, ["wrong language or script"]);
  assert.deepEqual(faults(ask({ lang: "dl" }), response("Ahlan, chouf had البرنامج", day("Marrakech", "id-1"))).faults, ["wrong language or script"]);
  assert.deepEqual(faults(ask({ trip: false }), response(FR, day("Marrakech", "id-1"))).faults, ["a trip nobody asked for"]);
  assert.deepEqual(faults(ask(), response(FR)).faults, ["no trip"]);
});

test("a change that touches another day is a fault", () => {
  const c = ask({ days: 2, then: { message: "Change le jour 2", day: 2 } });
  const before = response(FR, day("Marrakech", "id-1"), day("Marrakech", "id-2"));
  assert.deepEqual(faults(c, before, response(FR, day("Marrakech", "id-1"), day("Marrakech"))).faults, []);
  assert.deepEqual(faults(c, before, response(FR, day("Marrakech", "id-2"), day("Marrakech"))).faults, ["the change touched another day"]);
});

test("a new model replaces the old one only when it is better and invents nothing", () => {
  const marks = (...wrong: Partial<Marks>[]): Marks[] => Array.from({ length: 10 }, (_, i) =>
    ({ id: String(i), lang: "fr", trap: false, ms: 1_000, faults: wrong[i] ? ["x"] : [], invented: false, error: false, ...wrong[i] }));
  assert.deepEqual(better(marks({}, {}), marks({})), []);
  assert.match(better(marks({}), marks({})).join(), /no more faultless/);
  assert.match(better(marks({}, {}), marks({ invented: true })).join(), /invents/);
  assert.match(better(marks({}, {}), marks({}).map((m) => ({ ...m, ms: 50_000 }))).join(), /slow/);
  assert.match(better(marks({}, {}), marks({}).slice(1)).join(), /same requests/);
  const mixed = (wrong: number[]) => Array.from({ length: 20 }, (_, i): Marks =>
    ({ ...marks()[0]!, id: String(i), lang: i < 10 ? "fr" : "da", faults: wrong.includes(i) ? ["x"] : [] }));
  assert.match(better(mixed([0, 1, 2, 3, 4]), mixed([10, 11, 12])).join(), /worse in da/);
});
