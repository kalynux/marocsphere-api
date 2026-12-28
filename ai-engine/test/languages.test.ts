import assert from "node:assert/strict";
import { test } from "node:test";
import { languageOf } from "../src/agents/language.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { tripFooter, words } from "../src/agents/words.ts";
import { Boussole } from "../src/boussole.ts";
import { type Brain, Desire } from "../src/brain/brain.ts";
import { questContext } from "../src/brain/prompts.ts";
import type { MapPlace } from "../src/knowledge/map.ts";
import { desire, item, quest } from "./helpers.ts";

const TRAVELLERS = ["fr", "en", "es", "de", "it", "pt", "nl"] as const;

test("what the program writes itself is in the traveller's own language", () => {
  for (const pick of [(l: Desire["language"]) => words(l).fromMap, (l: Desire["language"]) => words(l).near("X"), (l: Desire["language"]) => tripFooter([item(1, { kind: "GUIDE" })], [], l)]) {
    assert.equal(new Set(TRAVELLERS.map(pick)).size, TRAVELLERS.length);
  }
  const kinds = Object.keys(words("en").kinds).sort();
  for (const l of Desire.shape.language.options) assert.deepEqual(Object.keys(words(l).kinds).sort(), kinds, l);
});

test("a need said in words is heard in each of them", () => {
  const needs = (m: string) => withSaidNeeds(desire({ intent: "question" }), m).needs;
  for (const m of ["Où changer des euros ?", "Where can I change money near the square?", "¿Dónde cambiar dinero?", "Wo kann ich Geld wechseln?", "Dove posso cambiare soldi?", "Onde posso trocar dinheiro?", "Waar kan ik geld wisselen?"]) assert.deepEqual(needs(m), ["exchange"], m);
  for (const m of ["Où manger ce soir ?", "Where can we eat tonight?", "¿Dónde podemos cenar?", "Wo können wir heute Abend essen?", "Cerco un ristorante", "Onde jantar?", "Waar kunnen we vanavond eten?"]) assert.deepEqual(needs(m), ["eat"], m);
  for (const m of ["What is Fassi cuisine?", "Wie ist das Wetter?", "Che tempo fa?", "Is Morocco safe?"]) assert.deepEqual(needs(m), [], m);
});

test("the real failure: an Italian request read as French is answered in Italian", async () => {
  let told = "";
  const brain: Brain = { name: "says", readDesire: async () => desire({ intent: "question", language: "fr", needs: ["eat"] }), traceQuest: async (input) => { told = questContext(input); return quest({ reply: "Ecco." }); } };
  const map: MapPlace[] = [{ need: "eat", type: "restaurant", name: "Table", city: "Marrakech", lat: 31.6, lng: -8, known: 0 }];
  const { reply } = await new Boussole(brain, { all: async () => [] }, [], undefined, map)
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "2 giorni a Fes all'insegna dell'artigianato", history: [{ role: "user", content: "Où manger ?" }], lastItinerary: null }, AbortSignal.timeout(5_000));
  assert.match(told, /write everything in Italian/);
  assert.match(reply, /ristorante\n\nLuoghi trovati/);
});

test("the language is put right only when the message leaves no doubt", () => {
  const right: [string, Desire["language"]][] = [
    ["Where can I exchange money near Jemaa el-Fna?", "en"], ["Dónde cenar esta noche en Fez", "es"], ["Die Koutoubia besichtigen, ohne Muslim zu sein", "de"],
    ["Preparami 2 giorni a Fès, amiamo l'artigianato", "it"], ["Onde jantar hoje perto da medina?", "pt"], ["Waar kunnen we vanavond eten in Fez?", "nl"], ["Que faire pour deux jours dans le désert ?", "fr"],
  ];
  for (const [message, lang] of right) {
    assert.equal(languageOf(message, lang), lang, message);
    assert.equal(languageOf(message, lang === "fr" ? "en" : "fr"), lang, `${message} misread`);
  }
  for (const [message, read] of [["Marrakech en hiver", "fr"], ["Riad Marrakech", "en"], ["bghit nakol f fes", "darija"], ["Hotel Fes 2 nuits", "fr"], ["フェズ", "other"]] as const) assert.equal(languageOf(message, read), read, message);
});
