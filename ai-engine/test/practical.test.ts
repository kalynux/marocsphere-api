import assert from "node:assert/strict";
import { test } from "node:test";
import { roadsOf } from "../src/agents/words.ts";
import { believed, protect } from "../src/agents/protection.ts";
import { withoutUnknownNames } from "../src/agents/names.ts";
import { Boussole } from "../src/boussole.ts";
import type { Desire, QuestInput } from "../src/brain/brain.ts";
import { withoutEmptyPromise } from "../src/knowledge/map.ts";
import { practicalFor, road, roadTime, TOPICS } from "../src/knowledge/practical.ts";
import { townKey } from "../src/text.ts";
import { desire, item, quest, trip } from "./helpers.ts";

const TODAY = "2026-12-28";
const ask = async (message: string, reply: string, d: Partial<Desire>, extra: Parameters<typeof quest>[0] = {}) => {
  let shown: QuestInput | undefined;
  const brain = { name: "sees", readDesire: async () => desire({ intent: "question", ...d }), traceQuest: async (input: QuestInput) => { shown = input; return quest({ reply, ...extra }); } };
  const answer = await new Boussole(brain, { all: async () => [item(1)] })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  return { answer, shown };
};

test("every subject has something to say, each line with its key", () => {
  for (const topic of TOPICS.filter((t) => t !== "road" && t !== "weather")) assert.match(practicalFor([topic], [], [], TODAY, null).text, /^F1 \| /, topic);
  assert.equal(practicalFor([], [], [], TODAY, null).text, "");
});

test("the weather is the Moroccan service's, of the city asked for, and is no forecast", () => {
  const { text, sources } = practicalFor(["weather"], ["Marrakesh", "Merzouga", "Imlil"], [], TODAY, "2027-07-10");
  assert.match(text, /January 6\/19.*July 21\/38.*Now or on their date: July\. .*not a forecast/);
  assert.match(text, /Merzouga \(as measured in Errachidia\)/);
  assert.doesNotMatch(text, /Imlil.*temperatures/);
  assert.ok([...sources.values()].some((s) => s?.includes("Météorologie Nationale")));
});

test("roads are known both ways, and rounded up", () => {
  assert.deepEqual(road("Fez", "Marrakech"), road("Marrakech", "Fès"));
  assert.ok(road("Marrakech", "Merzouga")!.minutes > 500);
  assert.equal(road("Marrakech", "Paris"), null);
  assert.deepEqual([10, 60, 61, 353].map(roadTime), ["30 min", "1 h", "1 h 30", "6 h"]);
  assert.match(practicalFor([], ["Marrakech"], ["Taznakht"], TODAY, null).text, /Marrakech to Taznakht: about \d+ km, 4 h 30 by car/);
  assert.equal(roadsOf(["Fès", "Fès", "Marrakech"]).split("\n").length, 1);
});

test("a figure read for the question may be told, another one may not", async () => {
  const d = { cities: ["Marrakech", "Fès"], practical: ["road" as const] };
  assert.match((await ask("How far is Fes?", "Count 6 h by car.", d, { used: ["F1"] })).answer.reply, /6 h/);
  const { answer, shown } = await ask("How far is Fes?", "Good question. Count 3 h by car.", d, { used: ["F1"] });
  assert.doesNotMatch(answer.reply, /3 h/);
  assert.match(shown!.practical, /Marrakech to Fès/);
  assert.ok(answer.sources.some((s) => s.includes("OpenStreetMap")));
});

test("a trip says its long roads", async () => {
  const days = ["Marrakech", "Fès"].map((city, i) => ({ city, note: null, stops: [i === 0 ? { key: "L1", title: null, moment: "morning" as const, note: null } : { key: null, title: "Repos", moment: "evening" as const, note: null }] }));
  const { answer } = await ask("2 jours", "Voici.", { intent: "itinerary", days: 2, cities: ["Marrakech", "Fès"] }, { itinerary: trip({ days }) });
  assert.match(answer.reply, /Marrakech → Fès : ≈ \d+ km, 6 h/);
});

test("a question on immigration is not a lost passport", async () => {
  const message = "What is it like going through immigration? Do they ask for a return flight?";
  assert.equal(believed("papers", message), "none");
  assert.equal(believed("theft", "Is the medina safe?"), "none");
  for (const said of ["I can't find my passport", "Mein Ausweis ist weg", "Je ne trouve plus mon passeport", "No encuentro mi pasaporte", "tle3 liya sre9 l passport"]) assert.equal(believed("papers", said), "papers", said);
  assert.equal(believed("medical", "help"), "medical");
  assert.match((await ask(message, "It depends on your passport.", { danger: "papers", practical: ["entry"] })).answer.reply, /depends on your passport/);
});

test("the poison centre is for a sting or a poisoning", () => {
  assert.doesNotMatch(protect("medical", "en", true, "My husband fell on the stairs"), /0801/);
  for (const said of ["stung by a scorpion", "mordu par un serpent", "Skorpion", "لدغة عقرب"]) assert.match(protect("medical", "en", true, said), /0801 000 180/);
});

test("no address is promised when none is given", () => {
  assert.equal(withoutEmptyPromise("I have no verified office yet. Here are a few addresses you can check.", []), "I have no verified office yet.");
  assert.equal(withoutEmptyPromise("Here are a few addresses.", []), "Here are a few addresses.");
});

test("a museum from memory leaves in every language, and Marrakech is known by its other names", () => {
  assert.equal(withoutUnknownNames("Rabat is rustig. Het Museum van Moslims en Joden is mooi.", [], [item(1)], "Rabat"), "Rabat is rustig.");
  assert.equal(withoutUnknownNames("Bello. Il Palazzo della Luna merita.", [], [item(1)], ""), "Bello.");
  for (const name of ["Marrakesch", "Marraquexe", "Marrakesh"]) assert.equal(townKey(name), "marrakech");
});
