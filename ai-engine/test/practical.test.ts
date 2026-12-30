import assert from "node:assert/strict";
import { test } from "node:test";
import { roadsOf } from "../src/agents/words.ts";
import { createServer } from "node:http";
import type { AddressInfo } from "node:net";
import { withoutInventedRoads, withoutWrongLegs } from "../src/agents/authentic.ts";
import { languageOf } from "../src/agents/language.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { LocalBrain } from "../src/brain/local.ts";
import { QUEST_PROMPT, questContext } from "../src/brain/prompts.ts";
import { believed, protect } from "../src/agents/protection.ts";
import { withoutUnknownNames } from "../src/agents/names.ts";
import { Boussole } from "../src/boussole.ts";
import type { Desire, QuestInput } from "../src/brain/brain.ts";
import { withoutEmptyPromise } from "../src/knowledge/map.ts";
import { practicalFor, road, roadTime, TOPICS } from "../src/knowledge/practical.ts";
import { townKey } from "../src/text.ts";
import { desire, item, quest, trip, visit } from "./helpers.ts";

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

test("the reply of a trip never contradicts the roads listed below it", () => {
  const trip = ["Meknès", "Rabat", "Casablanca", "Marrakech"];
  const wrong = "Les étapes s'enchaînent sans longue route, sauf la dernière vers Marrakech (environ 7 h 30).";
  assert.equal(withoutWrongLegs(`Bon voyage. ${wrong}`, trip), "Bon voyage.");
  const why = "Merzouga est à 9 h de route : je l'ai laissée de côté.";
  assert.equal(withoutWrongLegs(why, trip), why);
  const r = road("Casablanca", "Marrakech")!;
  const right = `La route de Casablanca à Marrakech prend ${roadTime(r.minutes)}.`;
  assert.equal(withoutWrongLegs(right, trip), right);
});

test("a trip's answer is held to its own roads", async () => {
  const free = { key: null, title: "Promenade", moment: "morning" as const, note: null };
  const days = [{ city: "Casablanca", note: null, stops: [free] }, { city: "Marrakech", note: null, stops: [visit("L1")] }];
  const { answer } = await ask("2 jours, 7 h de route au plus", "Bon voyage. La route vers Marrakech prend 7 h. Quatre nuits : deux à Marrakech, deux à Casablanca. Les nuits à Marrakech sont fraîches.", { intent: "itinerary", days: 2, cities: ["Casablanca", "Marrakech"] },
    { itinerary: { title: "Voyage", notes: null, days } });
  assert.match(answer.reply, /^Bon voyage\. Les nuits à Marrakech sont fraîches\.\n\nCasablanca → Marrakech/);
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
  assert.match((await ask("How far is Fes?", "Count 6 h by car.", d, { used: Array.from({ length: 9 }, (_, i) => `F${i + 1}`) })).answer.reply, /6 h/);
  const { answer, shown } = await ask("How far is Fes?", "Good question. Count 3 h by car.", d, { used: Array.from({ length: 9 }, (_, i) => `F${i + 1}`) });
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

test("a short question is not answered in Arabic when it has no Arabic letter", () => {
  assert.equal(languageOf("Agafay o Merzouga?", "ar"), "other");
  assert.equal(languageOf("Dove possiamo dormire a Fes?", "ar"), "it");
  assert.equal(languageOf("أكافاي أم مرزوكة؟", "ar"), "ar");
});

test("a stomach ache gets a pharmacy and the numbers, not the text of an accident", async () => {
  const { answer } = await ask("J'ai mal au ventre, où trouver une pharmacie ?", "Voici de quoi vous soigner.", { danger: "medical", needs: ["health"] });
  assert.match(answer.reply, /soigner[\s\S]*141/);
  assert.doesNotMatch(answer.reply, /accident de la route/);
  assert.match((await ask("Ma femme va très mal", "Rien.", { danger: "medical" })).answer.reply, /secours au 15/);
});

test("no hospital nor station that nobody asked for", () => {
  const needs = (message: string, read: Desire["needs"]) => withSaidNeeds(desire({ intent: "question", needs: read }), message).needs;
  assert.deepEqual(needs("Viaggio da sola a Fès, è sicuro?", ["health", "police"]), []);
  assert.deepEqual(needs("Can a wheelchair visit the medina?", ["transport"]), []);
  assert.deepEqual(needs("Where is the bus station?", ["transport"]), ["transport"]);
  assert.deepEqual(needs("Wo ist ein Krankenhaus?", ["health"]), ["health"]);
});

test("the town is asked for when an address is wanted without one", async () => {
  const d = { cities: [], needs: ["exchange" as const] };
  assert.match((await ask("Where can I change euros?", "Change at a bank.", { ...d, language: "en" })).answer.reply, /Which town are you in\?/);
  assert.doesNotMatch((await ask("Where can I change euros?", "In which city?", { ...d, language: "en" })).answer.reply, /Which town/);
  assert.doesNotMatch((await ask("Où changer ?", "À la banque.", { ...d, cities: ["Rabat"] })).answer.reply, /quelle ville/);
});

test("a time on the road that was not read leaves, in words too", () => {
  const read = "Meknès to Rabat: about 149 km, 2 h by car; Rabat to Fès: about 203 km, 2 h 30 by car";
  assert.equal(withoutInventedRoads("Voilà. Route vers Rabat, environ 1 heure.", read, []), "Voilà.");
  for (const kept of ["Route vers Rabat, environ 2 heures.", "The drive takes 2.5 hours, 5 hours there and back.", "A cooking class of 4 hours."]) assert.equal(withoutInventedRoads(kept, read, []), kept);
  assert.equal(withoutInventedRoads("By car, then 3 hours of walking.", read, [item(1, { minutes: 180 })]), "By car, then 3 hours of walking.");
});

test("a plan knows the roads between the towns it may add, and what is near", () => {
  assert.match(practicalFor([], ["Fès"], ["Meknès", "Rabat"], TODAY, null, true).text, /Rabat to Meknès|Meknès to Rabat/);
  assert.match(practicalFor([], ["Marrakech"], ["Fès"], TODAY, null).text, /Marrakech to Imlil/);
});

test("a mosque read of may be named, and a model that repeats itself is asked again once", async () => {
  assert.match((await ask("Welche Moschee?", "Die Moschee Hassan II ist offen.", { language: "de", practical: ["mosque"] }, { names: ["Moschee Hassan II"] })).answer.reply, /Hassan II/);
  let calls = 0;
  const server = createServer((_, res) => {
    const good = ++calls % 3 === 2;
    res.setHeader("content-type", "application/json");
    res.end(JSON.stringify({ choices: [{ finish_reason: good ? "stop" : "length", message: { content: good ? JSON.stringify(desire()) : "{" } }] }));
  });
  await new Promise<void>((done) => server.listen(0, "127.0.0.1", done));
  const brain = new LocalBrain(`http://127.0.0.1:${(server.address() as AddressInfo).port}`, "m");
  const read = () => brain.readDesire({ message: "x", history: [] }, TODAY, AbortSignal.timeout(5_000));
  assert.equal((await read()).pace, "normal");
  assert.equal(calls, 2);
  await assert.rejects(read(), /no usable answer/);
  assert.equal(calls, 4);
  server.close();
});

test("the darija examples stay in darija answers", () => {
  assert.doesNotMatch(QUEST_PROMPT, /Mafhoum/);
  const context = (language: Desire["language"]) => questContext({ conversation: { message: "salam", history: [] }, desire: desire({ language }), catalog: "", traditions: "", places: "", practical: "", groups: "", together: "", passport: "", platform: "", currentTrip: "", today: TODAY });
  assert.match(context("darija"), /Mafhoum/);
  assert.doesNotMatch(context("fr"), /Mafhoum/);
});

test("an invented road time never reaches the traveller", async () => {
  const { answer } = await ask("How far is Fes?", "It is far. The drive takes 9 hours.", { cities: ["Marrakech", "Fès"], practical: ["road"], language: "en" });
  assert.doesNotMatch(answer.reply, /9 hours/);
});

test("a few words with no darija in them are not answered in darija", () => {
  assert.equal(languageOf("Agafay o Merzouga?", "darija"), "other");
  assert.equal(languageOf("Dove possiamo dormire a Fes?", "darija"), "it");
  for (const said of ["fin nakol f fes", "ch7al taxi l medina", "wach Merzouga b3ida", "salam", "bghit nmchi l Agafay"]) assert.equal(languageOf(said, "darija"), "darija", said);
});

test("a wish for the Atlas brings what we know of the mountains", async () => {
  const { withSaidNeeds } = await import("../src/agents/needs.ts");
  const read = { intent: "recommendation", needs: [], practical: [] } as unknown as Parameters<typeof withSaidNeeds>[0];
  assert.deepEqual(withSaidNeeds(read, "We also want to visit the Atlas Mountains").practical, ["hiking"]);
  assert.deepEqual(withSaidNeeds(read, "A riad in Marrakech").practical, []);
});

test("the taxi fares of Marrakech airport are said, and no other", async () => {
  const text = practicalFor(["taxi"], ["Marrakech"], [], "2026-12-29", null).text;
  assert.match(text, /Marrakech airport.*50 to 70 MAD.*never over 10 euros/);
  const asked = () => ({ cities: ["Marrakech"], practical: ["taxi" as const], language: "en" as const });
  assert.match((await ask("How much is a taxi from the airport?", "Count 50 to 70 MAD, never over 10 euros.", asked())).answer.reply, /50 to 70 MAD, never over 10 euros/);
  assert.doesNotMatch((await ask("How much is a taxi from the airport?", "Take a taxi. It costs 180 MAD.", asked())).answer.reply, /180/);
});

test("the fares of the airport are said even when the model or a check lost them", async () => {
  // The owner's screenshot of 2026-12-29, 02:25: the sentence with the fares was gone.
  const asked = (language: "fr" | "en" = "fr", cities = ["Marrakech"]) => ({ cities, practical: ["taxi" as const], language });
  const lost = (await ask("Combien coûte un taxi depuis l'aéroport de Marrakech ?", "Un chauffeur peut demander plus : jamais au-delà de 10 euros. Convenez du prix avant de monter.", asked())).answer.reply;
  assert.equal(lost, "Entre l'aéroport de Marrakech et la ville : le compteur pour un trajet court, 50 à 70 dirhams si c'est loin, et jamais plus de 10 euros. Convenez du prix avant de monter.");
  const whole = "Depuis l'aéroport Marrakech-Ménara, comptez 50 à 70 dirhams pour Guéliz.";
  assert.equal((await ask("Combien coûte un taxi depuis l'aéroport de Marrakech ?", whole, asked())).answer.reply, whole);
  assert.doesNotMatch((await ask("How much is a taxi from Fès airport?", "Agree on the price first.", asked("en", ["Fès"]))).answer.reply, /50/);
});

test("an area of a city is not taken for a business, a hotel is", async () => {
  const { withoutUnknownNames } = await import("../src/agents/names.ts");
  const text = "Depuis l'aéroport Marrakech-Ménara, allez à Guéliz.";
  assert.equal(withoutUnknownNames(text, ["aéroport Marrakech-Ménara", "Guéliz"], [], ""), text);
  assert.equal(withoutUnknownNames("Dormez à l'Hôtel Palmeraie.", ["Hôtel Palmeraie"], [], ""), "");
});

test("who asks about money learns that euros are often accepted", () => {
  assert.match(practicalFor(["money"], ["Marrakech"], [], "2026-12-29", null).text, /Euros are often accepted/);
});

test("advice on guides and cash machines comes with its official source", () => {
  const guide = practicalFor(["guide"], [], [], TODAY, null), money = practicalFor(["money"], [], [], TODAY, null), hike = practicalFor(["hiking"], [], [], TODAY, null);
  assert.match(guide.text, /posing as official guides/);
  assert.match(money.text, /cover the keypad/);
  assert.match(hike.text, /recommended by the hotel/);
  for (const p of [money, hike]) assert.ok([...p.sources.values()].some((s) => s?.includes("travel.gc.ca")));
});

test("an entry fee asked for brings the ministry's prices, and nothing else does", () => {
  const read = (message: string) => withSaidNeeds(desire({ intent: "question" }), message).practical.includes("tickets");
  for (const m of ["Combien coûte l'entrée du palais Bahia ?", "What is the entrance fee of Volubilis?", "¿Cuánto cuesta la entrada al palacio Bahia?", "Was kostet der Eintritt zum Bahia Palast?", "كم ثمن الدخول إلى قصر الباهية؟"]) assert.ok(read(m), m);
  for (const m of ["Où dormir à Fès ?", "Combien coûte un taxi ?", "How much is a carpet?"]) assert.ok(!read(m), m);
  assert.match(practicalFor(["tickets"], [], [], TODAY, null).text, /100 MAD: Bahia palace.*Volubilis/);
});

test("the French entry rules, the Toubkal guide and the water come with their source", () => {
  const told = (topic: "entry" | "hiking" | "health") => { const p = practicalFor([topic], [], [], TODAY, null); return [p.text, [...p.sources.values()].join()] as const; };
  const [entry, entrySource] = told("entry"), [hike, hikeSource] = told("hiking"), [health, healthSource] = told("health");
  assert.match(entry, /return ticket/); assert.match(entrySource, /diplomatie\.gouv\.fr/);
  assert.match(hike, /compulsory to climb Toubkal/); assert.match(hikeSource, /routard/);
  assert.match(health, /rabies/); assert.match(healthSource, /diplomatie/);
});

test("what the team validated is told of the place asked for, with its price and hours, and an official page wins", async () => {
  const { teamPlaces } = await import("../src/knowledge/team.ts");
  const told = (message: string, cities: string[] = [], broad = false) => teamPlaces(message, cities, broad).map(([t]) => t).join("\n");
  assert.match(told("Combien coûte un vol en montgolfière ?"), /1800-2400 par personne/);
  assert.match(told("How much is a hot air balloon ride?"), /montgolfière/);
  assert.match(told("Les horaires des Atlas Studios ?"), /100 adulte.*8h30-18h30/);
  assert.match(told("Peut-on visiter la citerne d'El Jadida ?"), /Fermée depuis 2021/);
  assert.match(told("Volubilis"), /100 étranger/);
  assert.doesNotMatch(told("musée Dar Jamaï"), /Price in MAD: 60/);
  assert.match(told("Que voir ?", ["Fès"], true), /Bou Inania/);
  assert.equal(told("Où dormir à Fès ?", ["Fès"]), "");
  assert.ok(teamPlaces("Que faire ?", ["Marrakech"], true).length <= 8);
});

test("a time read in French may be told in English, another may not", async () => {
  const { withoutInventedTimes } = await import("../src/agents/authentic.ts");
  assert.equal(withoutInventedTimes("Open from 10:00 to 6 pm.", "Hours: 10h-18h"), "Open from 10:00 to 6 pm.");
  assert.equal(withoutInventedTimes("Open from 9 am.", "Hours: 10h-18h"), "");
});

test("the model is shown what the team says of the place asked for, and may repeat its price", async () => {
  const { answer, shown } = await ask("Combien coûte la visite des Atlas Studios ?", "Comptez 100 MAD par adulte.", { cities: ["Ouarzazate"], language: "fr" }, { used: ["F1", "F2", "F3", "F4", "F5", "F6", "F7"] });
  assert.match(shown!.practical, /Atlas Studios/);
  assert.match(answer.reply, /100 MAD/);
  assert.ok(answer.sources.some((s) => s.startsWith("Équipe MarocSphere")));
});
