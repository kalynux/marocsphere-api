import assert from "node:assert/strict";
import { test } from "node:test";
import { withoutStrayScripts } from "../src/agents/authentic.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { Boussole } from "../src/boussole.ts";
import type { Desire } from "../src/brain/brain.ts";
import { findPlaces, type MapPlace } from "../src/knowledge/map.ts";
import { desire, item, quest } from "./helpers.ts";

/** The real failures of 2026-12-28, 15:50: "search on Google Maps" for an exchange office and a dinner, and a Chinese word. */
const place = (name: string, need: MapPlace["need"], city: string, lat: number): MapPlace => ({ need, type: need === "eat" ? "restaurant" : "bureau de change", name, city, lat, lng: -7.98, known: 0 });
const MAP = [place("Change Loin", "exchange", "Marrakech", 31.9), place("Change Place", "exchange", "Marrakech", 31.6259), place("Table Fassie", "eat", "Fès", 34)];
const SQUARE = item(1, { name: "Place Jemaa el-Fna", position: { lat: 31.6258, lng: -7.98 } });
const talk = (message: string, reply: string, d: Partial<Desire>) =>
  new Boussole({ name: "says", readDesire: async () => desire({ intent: "question", language: "darija", ...d }), traceQuest: async () => quest({ reply }) },
    { all: async () => [SQUARE] }, [], undefined, MAP)
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history: [], lastItinerary: null }, AbortSignal.timeout(5_000));

test("the map answers when the model sent them to Google Maps, the nearest first", async () => {
  const { reply } = await talk("fin nsref lflous 7da jemaa el fna", "7da Jemaa el-Fna, kayn les bureaux de change. Dir recherche 3la Google Maps.", {});
  assert.match(reply, /^7da Jemaa el-Fna, kayn les bureaux de change\.\n- Change Place : bureau de change, à côté de : Place Jemaa el-Fna\n- Change Loin/);
  assert.doesNotMatch(reply, /Google/);
  assert.match((await talk("bghit nakol chi 7aja f fes had l3chia", "Fikra zwina !", { cities: ["Fès"] })).reply, /- Table Fassie : restaurant/);
});

test("a plan, or a question about something else, gets no list it did not ask for", () => {
  assert.deepEqual(withSaidNeeds(desire(), "2 jours, où manger ?").needs, []);
  const needs = (m: string) => withSaidNeeds(desire({ intent: "question" }), m).needs;
  for (const m of ["chno howa zellige ?", "Que porter en hiver ?", "j'ai changé d'avis", "Quelle est la cuisine de Fès ?"]) assert.deepEqual(needs(m), [], m);
  assert.deepEqual(needs("Où changer mes euros et où manger ?"), ["exchange", "eat"]);
  assert.deepEqual(needs("فين نصرف الفلوس"), ["exchange"]);
});

test("the square is found under its many spellings", () => {
  const first = (said: string) => [...findPlaces(MAP, [SQUARE], desire({ needs: ["exchange"] }), said, "seed").values()][0]!.name;
  for (const said of ["7da jemaa el fna", "7da jam3 lfna", "près de Djemaa el-Fna", "JAMAA EL FNA", "حدا جامع الفنا"]) assert.equal(first(said), "Change Place", said);
});

test("a Chinese word leaves the sentence, unless the traveller may write that way", async () => {
  assert.match((await talk("salam", "Ila bghiti chi haja文化 w historique.", {})).reply, /^Ila bghiti chi haja w historique\.$/);
  assert.equal(withoutStrayScripts("你好", "other"), "你好");
});
