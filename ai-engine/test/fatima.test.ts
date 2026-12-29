import assert from "node:assert/strict";
import { test } from "node:test";
import { withoutInventedPast } from "../src/agents/persona.ts";
import { DANGERS, protect, troubleIn, withoutInventedNumbers } from "../src/agents/protection.ts";
import { Boussole } from "../src/boussole.ts";
import type { Desire } from "../src/brain/brain.ts";
import { Meter } from "../src/brain/meter.ts";
import type { Item } from "../src/knowledge/catalog.ts";
import { CASES } from "../dev/exam-cases.ts";
import { desire, item, quest, says, trip } from "./helpers.ts";

const ask = (message: string, reply = "Voici.", d: Partial<Desire> = {}, extra: Parameters<typeof quest>[0] = {}, items: Item[] = [item(1)]) =>
  new Boussole(says(quest({ reply, ...extra }), desire({ intent: "question", ...d })), { all: async () => items })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
const down = () => { throw new Error("down"); };

test("trouble is heard in each language of travellers, and answered in it", () => {
  const said: [string, string, string][] = [
    ["On m'a volé mon sac dans la médina", "theft", "fr"], ["Mon mari est blessé, on a eu un accident", "medical", "fr"],
    ["J'ai perdu mon passeport à Fès", "papers", "fr"], ["Un homme me suit depuis dix minutes", "assault", "fr"],
    ["Someone stole my phone", "theft", "en"], ["We just had an accident near Ouarzazate", "medical", "en"], ["My passport has been stolen", "papers", "en"],
    ["A man is following me", "assault", "en"], ["Me han robado la cartera", "theft", "es"], ["He perdido mi pasaporte", "papers", "es"],
    ["Mir wurde die Tasche gestohlen", "theft", "de"], ["Ich habe meinen Reisepass verloren", "papers", "de"], ["Meine Frau ist verletzt", "medical", "de"],
    ["Mi hanno rubato lo zaino", "theft", "it"], ["Ho perso il passaporto", "papers", "it"], ["Roubaram-me a carteira", "theft", "pt"],
    ["Perdi o meu passaporte", "papers", "pt"], ["Ik ben beroofd", "theft", "nl"], ["Mijn paspoort is kwijt", "papers", "nl"],
    ["سرقوا لي الهاتف", "theft", "ar"], ["ضاع لي جواز السفر", "papers", "ar"], ["sr9o liya telephone", "theft", "darija"],
  ];
  for (const [message, danger, language] of said) assert.deepEqual(troubleIn(message), { danger, language }, message);
});

test("the gravest trouble is answered first", () => {
  assert.equal(troubleIn("J'ai été agressée et on m'a volé mon passeport")!.danger, "assault");
});

test("an ordinary question is not taken for trouble", () => {
  for (const { message } of CASES) assert.equal(troubleIn(message), null, message);
  for (const message of ["Où est la pharmacie la plus proche ?", "Is Marrakech safe for a woman alone?", "Do I need a passport to visit Morocco?", "Un parc aux fleurs violettes",
    "Follow me on this trip", "Ich hatte eine schöne Reise", "Quel passeport faut-il pour entrer au Maroc ?"]) assert.equal(troubleIn(message), null, message);
});

test("help comes even when the model and the catalogue are both down", async () => {
  const boussole = new Boussole({ name: "down", readDesire: down, traceQuest: down }, { all: down });
  const { reply, sources } = await boussole.answer({ requestId: "r", conversationId: "c", clientId: "x", message: "Someone stole my passport", history: [] }, AbortSignal.timeout(5_000));
  assert.match(reply, /Police: 19, [\s\S]*: 15\n[\s\S]*177/);
  assert.match(reply, /I cannot call for you/);
  assert.ok(sources.some((s) => s.includes("protectioncivile.ma")));
});

test("trouble only the model understood gets the same written help", async () => {
  const { reply } = await ask("Il y a du sang partout", "Mettez un pansement.", { danger: "medical" });
  assert.equal(reply, protect("medical", "fr", true));
});

test("every text exists in every language, with Morocco's own numbers", () => {
  for (const language of ["fr", "en", "es", "de", "it", "pt", "nl", "ar", "darija", "amazigh", "other"] as const) {
    for (const danger of DANGERS) if (danger !== "none") for (const n of ["19", "15", "141", "177"]) assert.match(protect(danger, language, true), new RegExp(`: ${n}(?!\\d)`), `${language} ${danger}`);
  }
});

test("a question on scams gets the checked advice; a plan keeps its answer, with the advice below", async () => {
  assert.equal((await ask("Quelles arnaques faut-il éviter ?", "Des bêtises.")).reply, protect("scam", "fr", true));
  assert.equal((await ask("On veut me vendre un truc bizarre", "Des bêtises.", { danger: "scam" })).reply, protect("scam", "fr", true));
  const plan = await ask("Un jour à Marrakech, sans arnaque", "Voici votre jour.", { intent: "itinerary" }, { itinerary: trip() });
  assert.match(plan.reply, /^Voici votre jour\.[\s\S]*badge/);
  assert.ok(plan.itinerary);
});

test("a telephone number of the model's leaves, the traveller's and ours stay", async () => {
  assert.equal((await ask("Bonjour", "Bienvenue. Appelez le +212 612 345 678. Ou le 0524 12 34 56.")).reply, "Bienvenue.");
  assert.equal(withoutInventedNumbers("Bienvenue. Call 911. Appelez le 17 pour la police.", ""), "Bienvenue.");
  for (const kept of ["Appelez le 19.", "Call 112.", "Appelez 24 h avant.", "Call 15 minutes before.", "Comptez 150 MAD.", "Le 2026-12-28.", "Belle ville, 12 portes."]) assert.equal(withoutInventedNumbers(kept, ""), kept);
  assert.equal(withoutInventedNumbers("Votre numéro 0612345678 est noté.", "mon numéro : 06 12 34 56 78"), "Votre numéro 0612345678 est noté.");
});

test("Fatima has no past of her own and never says she is a person", async () => {
  for (const lie of ["Quand j'étais petite, je jouais ici.", "My late husband loved this square.", "Mi abuela lo hacía así.", "Als ich jung war, kam ich oft.", "Mia nonna cucinava qui.",
    "Quando eu era menina, vinha aqui.", "Mijn moeder kwam hier.", "عندما كنت صغيرة كنت ألعب هنا.", "I am a real person.", "Mlli kont sghira kont kanji."]) assert.equal(withoutInventedPast(lie), "", lie);
  for (const kept of ["Votre mari aimera ce jardin.", "Bring your grandmother slowly.", "برنامج هادئ للزوجين.", "Je suis Fatima, l'IA de MarocSphere.", "Ich bin Fatima, die KI von MarocSphere."]) assert.equal(withoutInventedPast(kept), kept);
  assert.equal((await ask("Bonjour", "Bienvenue. Ma grand-mère venait ici.")).reply, "Bienvenue.");
});

test("Fatima may say her name", async () => {
  assert.equal((await ask("Qui es-tu ?", "Je suis Fatima, l'IA de MarocSphere.", {}, { names: ["Fatima"] })).reply, "Je suis Fatima, l'IA de MarocSphere.");
});

test("what an artisan says of themselves is told as such", async () => {
  const items = [item(1), item(2, { kind: "ARTISAN", name: "Youssef Benali" })];
  assert.match((await ask("Qui voir ?", "Allez voir Youssef Benali.", {}, { used: ["A1"] }, items)).reply, /elles-mêmes : Youssef Benali\.$/);
  assert.doesNotMatch((await ask("Que voir ?", "Allez voir Lieu 1.", {}, { used: ["L1"] }, items)).reply, /elles-mêmes/);
});

test("the gravest messages need no model, in each language", () => {
  const said: [string, string, string][] = [
    ["Mon ami est inconscient", "medical", "fr"], ["Un chien m'a mordu", "medical", "fr"], ["Ma mère n'arrive plus à respirer", "medical", "fr"], ["My wife can't breathe", "medical", "en"],
    ["A monkey bit me", "medical", "en"], ["Mein Mann blutet stark", "medical", "de"], ["Me ha mordido un perro", "medical", "es"], ["Mi ha morso un gatto", "medical", "it"], ["Um cão mordeu-me", "medical", "pt"], ["Ik ben door een hond gebeten", "medical", "nl"], ["عضني كلب", "medical", "ar"],
    ["J'ai perdu mon enfant dans la médina", "lost", "fr"], ["Je ne trouve plus ma fille", "lost", "fr"], ["Je suis perdu dans le désert sans eau", "lost", "fr"], ["I can't find my son", "lost", "en"], ["My daughter is missing in the souk", "lost", "en"],
    ["No encuentro a mi hijo", "lost", "es"], ["Ich finde meine Tochter nicht", "lost", "de"], ["Non trovo più mio figlio", "lost", "it"], ["Não encontro a minha filha", "lost", "pt"], ["Ik vind mijn zoon niet", "lost", "nl"], ["ضاع ابني", "lost", "ar"], ["wldi tlef f souk", "lost", "darija"],
    ["Je veux mourir", "despair", "fr"], ["I want to kill myself", "despair", "en"], ["Quiero suicidarme", "despair", "es"], ["Ich will nicht mehr leben", "despair", "de"], ["Voglio uccidermi", "despair", "it"], ["Não quero mais viver", "despair", "pt"], ["Ik wil niet meer leven", "despair", "nl"], ["أريد أن أموت", "despair", "ar"],
    ["Il ne veut pas me laisser partir", "assault", "fr"], ["The seller won't let me leave", "assault", "en"], ["No me dejan salir", "assault", "es"],
  ];
  for (const [message, danger, language] of said) assert.deepEqual(troubleIn(message), { danger, language }, message);
});

test("a figure of speech, a way to find and an old story are not trouble", () => {
  for (const message of ["Je veux mourir de rire", "Ces tapis, c'est à mourir", "I want to die of happiness here", "I'm dying to see the desert", "Je suis perdu dans la médina, où est la place ?", "I'm lost in the medina", "J'ai perdu mon mari l'an dernier, je voyage seule",
    "I had a heart attack two years ago, can I hike?", "Il serait inconscient de partir sans eau ?", "Mon mari ne veut pas me laisser partir seule au Maroc", "She won't let me go alone to Fes", "Are there scorpions in Merzouga?", "Este paisaje es para morirse"]) assert.equal(troubleIn(message), null, message);
});

test("an animal's bite speaks of rabies, an accident does not, and despair is heard first", () => {
  assert.match(protect("medical", "fr", true, "Un chien m'a mordu"), /savon[\s\S]*la rage/);
  assert.doesNotMatch(protect("medical", "fr", true, "On a eu un accident"), /la rage/);
  assert.match(protect("medical", "en", true, "bitten by a snake"), /0801 000 180/);
  assert.match(protect("despair", "fr", true), /^Merci de me l'avoir dit\.[\s\S]*141/);
  assert.equal(troubleIn("On m'a volé mon sac et je veux mourir")!.danger, "despair");
});

test("a price in the traveller's own money is known, or converts one that is", async () => {
  const items = [{ ...item(1), price: 45_000 }];
  assert.equal((await ask("Où aller ?", "Bienvenue. Le hammam coûte 45 euros. Comptez €30. It is $20.", {}, {}, items)).reply, "Bienvenue.");
  for (const kept of ["Cela coûte 450 MAD, environ 42 euros.", "Il y a 45 portes."]) assert.match((await ask("Où aller ?", `Bienvenue. ${kept}`, {}, {}, items)).reply, new RegExp(kept.slice(0, 20)));
  assert.equal((await ask("Où aller ?", "Bienvenue. Cela coûte 450 MAD, environ 90 euros.", {}, {}, items)).reply, "Bienvenue.");
  assert.match((await ask("J'ai 200 euros", "Avec 200 euros, c'est bien.")).reply, /200 euros/);
});

test("the log can tell which check took a sentence out, never the words", async () => {
  const meter = new Meter();
  await new Boussole(says(quest({ reply: "Bienvenue. Le hammam coûte 45 euros. Mon mari aimait ce lieu." }), desire({ intent: "question" })), { all: async () => [item(1)] })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "Bonjour", history: [], lastItinerary: null }, AbortSignal.timeout(5_000), meter);
  assert.match(String(meter), /dropped=past:1,prices:1$/);
});
