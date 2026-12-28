import assert from "node:assert/strict";
import { test } from "node:test";
import { describe as lines, shortlist } from "../src/agents/authentic.ts";
import { Boussole } from "../src/boussole.ts";
import type { AssistantRequest } from "../src/contract.ts";
import type { Item } from "../src/knowledge/catalog.ts";
import { desire, item, quest, says, trip, visit } from "./helpers.ts";

const NOW = () => new Date("2026-12-28T12:00:00Z");
const ask = (q = quest(), { d = desire(), items = [item(1)] as Item[], message = "Bonjour", history = [] as AssistantRequest["history"] } = {}) =>
  new Boussole(says(q, d), { all: async () => items }, [], NOW)
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history }, new AbortController().signal);

test("the reply loses its invented prices and times", async () => {
  assert.equal((await ask(quest({ reply: "Bienvenue. Le thé coûte 15 MAD. Ouvert dès 9h." }))).reply, "Bienvenue.");
});

test("what the assistant said before proves nothing, what the traveller said does", async () => {
  const q = quest({ reply: "D'accord. Comptez 777 MAD." });
  const said = (role: "user" | "assistant") => ask(q, { history: [{ role, content: "777 MAD" }] });
  assert.equal((await said("assistant")).reply, "D'accord.");
  assert.equal((await said("user")).reply, "D'accord. Comptez 777 MAD.");
});

test("a trip with nothing real is said plainly, without the model's promise", async () => {
  const answer = await ask(quest({ reply: "Voici votre voyage !", itinerary: trip({ days: [{ city: "Fès", note: null, stops: [visit("L9")] }] }) }));
  assert.match(answer.reply, /pas pu tracer/);
  assert.equal(answer.itinerary, undefined);
});

test("a reply with nothing left is an error, not an empty message", async () => {
  await assert.rejects(ask(quest({ reply: "Ouvert dès 9h." })), /Nothing was left/);
});

test("a trip's reply says that its times are not certain", async () => {
  assert.match((await ask(quest({ itinerary: trip() }))).reply, /Les heures sont des propositions/);
});

test("the title, the notes and the city of a trip are checked too", async () => {
  const { itinerary } = await ask(quest({ itinerary: trip({
    title: "Tout pour 55 MAD", notes: "Prévoyez de l'eau. Le musée ouvre à 9h.",
    days: [{ city: "Riad Yasmine", note: null, stops: [visit("L1")] }],
  }) }));
  assert.equal(itinerary!.title, "Maroc");
  assert.equal(itinerary!.notes, "Prévoyez de l'eau.");
  assert.equal(itinerary!.days[0]!.city, null);
});

test("a past start date does not reach the trip", async () => {
  const start = async (startDate: string) => (await ask(quest({ itinerary: trip() }), { d: desire({ startDate }) })).itinerary!.startDate;
  assert.equal(await start("2026-01-01"), null);
  assert.equal(await start("2027-01-01"), "2027-01-01");
});

test("days, texts and sources stay within the contract", async () => {
  const items = Array.from({ length: 40 }, (_, i) => item(i + 1));
  const days = items.map((_, i) => ({ city: "Marrakech", note: null, stops: [visit(`L${i + 1}`)] }));
  const answer = await ask(quest({ itinerary: trip({ title: "a".repeat(500), days }) }), { items });
  assert.equal(answer.itinerary!.days.length, 30);
  assert.equal(answer.itinerary!.title.length, 120);
  assert.equal(answer.sources.length, 20);
});

test("the model is shown a limited catalogue, with short descriptions", () => {
  const list = shortlist(Array.from({ length: 500 }, (_, i) => item(i, { description: "d".repeat(2_000) })), desire());
  assert.equal(list.size, 40);
  assert.ok(lines(list).split("\n").every((l) => l.length < 350));
});

test("the reply shows no key, and Latin darija no Arabic letter", async () => {
  assert.equal((await ask(quest({ reply: "Allez au Lieu 1 (L1)." }))).reply, "Allez au Lieu 1.");
  const reply = "Ahlan, mn qرون.";
  assert.equal((await ask(quest({ reply }), { d: desire({ language: "darija" }), message: "bghit nmchi" })).reply, "Ahlan, mn qroun.");
  assert.equal((await ask(quest({ reply }), { d: desire({ language: "darija" }), message: "بغيت نمشي" })).reply, reply);
});
