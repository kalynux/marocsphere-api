import assert from "node:assert/strict";
import { test } from "node:test";
import { Boussole } from "../src/boussole.ts";
import type { Brain, QuestInput } from "../src/brain/brain.ts";
import { describePlaces, eachNeed, findPlaces, type MapPlace, readMap, readOverture } from "../src/knowledge/map.ts";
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
  assert.match(answer.reply, /^- Change 1 : bureau de change\n\n.*OpenStreetMap.*pas encore vérifiés/);
  assert.deepEqual(answer.sources, ["OpenStreetMap · Change 1 (Marrakech)"]);
  assert.match(seen[0]!.places, /^P1 \| bureau de change/);
  assert.match((await ask(answers("Essayez Change 1.", []), [place(1)])).reply, /OpenStreetMap/, "even when the model forgot the key");
  assert.match((await ask(answers("Bonjour !", []), [place(1)])).reply, /^Bonjour !\n- Change 1 .*\n\n.*OpenStreetMap/, "even when the model forgot the place");
});

test("a place that neither the catalogue nor the map shows still leaves the reply", async () => {
  assert.equal((await ask(answers("Bonjour. Allez au Riad Inventé.", []), [place(1, { city: "Fès" })])).reply, "Bonjour.");
});

test("the code writes each place's line, and the model's own words about them leave", async () => {
  const reply = "Voici des adresses :\n- Change 1 : DJ et musique live, ambiance chic.\nLe meilleur est Change 2.\nDites-moi si vous voulez autre chose.";
  const answer = await ask(answers(reply, ["P1", "P2"]), [place(1), place(2)]);
  assert.match(answer.reply, /^Voici des adresses :\n- Change [12] : bureau de change\n- Change [12] : bureau de change\nDites-moi si vous voulez autre chose\.\n\n/);
  assert.match((await ask(answers("Voici une adresse :", ["P1"]), [place(1)])).reply, /^Voici une adresse :\n- Change 1 : bureau de change\n\n/);
});

test("what the catalogue verifies is not shown again as unverified, and sights come from it first", () => {
  const known = [item(1, { name: "Jemaa el-Fna" })];
  const map = [place(1, { need: "sight", name: "Souk X" }), place(2, { name: "Jemaa el-Fna" }), place(3)];
  const found = (needs: MapPlace["need"][], items = known) => [...findPlaces(map, items, desire({ needs }), "").values()].map((p) => p.name);
  assert.deepEqual(found(["sight"]), []);
  assert.deepEqual(found(["sight"], []), ["Souk X"]);
  assert.deepEqual(found(["exchange"]), ["Change 3"]);
});

test("a shop the model names without its key is still said to be unverified", async () => {
  const brain: Brain = { name: "says", readDesire: async () => desire({ intent: "question", needs: ["shopping"] }), traceQuest: async () => quest({ reply: "Essayez Tapis Atlas." }) };
  assert.match((await ask(brain, [place(1, { need: "shopping", type: "carpet", name: "Tapis Atlas" })])).reply, /^- Tapis Atlas : tapis\n\n.*OpenStreetMap/);
});

test("the other towns have beds and meals, never homes, chains nor the cities of the first map", () => {
  const places = readOverture();
  assert.ok(places.length > 3_500);
  for (const city of ["Rabat", "Casablanca", "Tanger", "Agadir", "Essaouira", "Chefchaouen", "Merzouga"]) assert.ok(places.some((p) => p.city === city && p.need === "stay"), city);
  assert.ok(places.every((p) => ["stay", "eat", "cafe"].includes(p.need) && !["Marrakech", "Fès"].includes(p.city)));
  assert.ok(!places.some((p) => /apartment|mc ?donald|pizza ?hut|https?:/i.test(p.name)));
  assert.ok(places.every((p) => p.lat > 20 && p.lat < 36.1 && p.lng > -17.5 && p.lng < -0.9), "in Morocco");
});

test("a place of Overture Maps has its own name and credit, and its answer is given to one person only", async () => {
  let asked = 0;
  const brain: Brain = { name: "says", readDesire: async () => { asked++; return desire({ intent: "question", needs: [], cities: ["Rabat"] }); }, traceQuest: async () => quest({ reply: "Voici.", used: ["P1"] }) };
  const boussole = new Boussole(brain, { all: async () => [item(1)] }, [], undefined, [place(1, { need: "eat", type: "restaurant", name: "Dar Zitoun", city: "Rabat", overture: true })]);
  const say = () => boussole.answer({ requestId: "r", conversationId: "c", clientId: "x", message: "où manger un tajine à Rabat ?", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  const answer = await say();
  assert.match(answer.reply, /- Dar Zitoun : restaurant[\s\S]*\(Overture Maps Foundation, Meta, Microsoft, Foursquare, overturemaps\.org\), pas encore vérifiés/);
  assert.doesNotMatch(answer.reply, /OpenStreetMap|\{credit\}/);
  assert.deepEqual(answer.sources, ["Overture Maps · Dar Zitoun (Rabat)"]);
  await say();
  assert.equal(asked, 2);
});

test("asked for a bed and a table, the traveller gets two of each, whatever the model kept", () => {
  const found = new Map([1, 2, 3].flatMap((i): [string, MapPlace][] => [
    [`S${i}`, place(i, { name: `Riad ${i}`, need: "stay" })], [`E${i}`, place(10 + i, { name: `Table ${i}`, need: "eat" })]]));
  const told = eachNeed(found, [found.get("S1")!, found.get("S3")!, found.get("E2")!]).map((p) => p.name);
  assert.deepEqual(told, ["Riad 1", "Riad 3", "Table 2", "Table 1"]);
  assert.deepEqual(eachNeed(found, []), [], "a reply with no address stays without");
  const beds = new Map([...found].filter(([, p]) => p.need === "stay"));
  assert.equal(eachNeed(beds, [beds.get("S1")!]).length, 1, "one thing asked: the model's choice stays");
});

test("the reply lists a second table when the model kept one", async () => {
  const map = [1, 2, 3].flatMap((i) => [place(i, { name: `Riad Palmier ${i}`, need: "stay" }), place(10 + i, { name: `Table Safran ${i}`, need: "eat" })]);
  const both = desire({ intent: "question", needs: ["stay", "eat"] });
  const brain: Brain = { name: "says", readDesire: async () => both, traceQuest: async () => quest({ reply: "Voici quelques adresses.", used: ["P1", "P4"] }) };
  const { reply } = await ask(brain, map);
  assert.equal(reply.match(/Riad Palmier/g)?.length, 2);
  assert.equal(reply.match(/Table Safran/g)?.length, 2);
});

test("the team's addresses add none that the map already holds, and are neither starred nor put first", async () => {
  const { readEstablishments, readMap, metres } = await import("../src/knowledge/map.ts");
  const { nameKey } = await import("../src/text.ts");
  const team = readEstablishments(), map = [...readMap(), ...readOverture()];
  assert.ok(team.length > 70);
  for (const p of team) {
    assert.ok(!map.some((o) => o.city === p.city && nameKey(o.name) === nameKey(p.name) && metres(o, p) < 500), p.name);
    assert.ok(p.known === 0 && !/étoile|star|luxe|gastro/i.test(p.type), p.name);
    assert.ok(p.lat > 20 && p.lat < 36.1 && p.lng > -17.5 && p.lng < -0.9, p.name);
  }
  assert.ok(team.some((p) => p.need === "sport"));
});
