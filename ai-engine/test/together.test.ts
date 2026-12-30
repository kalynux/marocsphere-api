import assert from "node:assert/strict";
import { test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { Boussole } from "../src/boussole.ts";
import type { QuestInput } from "../src/brain/brain.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { questContext } from "../src/brain/prompts.ts";
import { pagesFor } from "../src/knowledge/platform.ts";
import { type Departure, fitting, passportAsked, PublicTogether, type Together, type TravelGroup } from "../src/knowledge/together.ts";
import { desire, item, quest, trip, visit } from "./helpers.ts";

/** D-217: Fatima knows what can be joined, and what is behind an object's code. */
const OPEN = LISTS.departures!.slice(0, 2) as Departure[];
const [MARRAKECH, SAFI] = OPEN as [Departure, Departure];
const TRIPS = LISTS["community/trips"]!.slice(0, 1) as TravelGroup[];
const JAR = { number: 7, name: "Jarre de Safi", uniquePiece: true, words: null, facts: [
  { kind: "MAKER", value: "Fatima Zahra", declaredOn: "2026-12-01", verifiedOn: "2026-12-05" }, { kind: "WORK_TIME", value: "6 heures", declaredOn: "2026-12-01", verifiedOn: null }] };

async function ask(q: Parameters<typeof quest>[0], message: string, d: Parameters<typeof desire>[0] = {}, all = OPEN) {
  let shown: QuestInput | undefined;
  const together: Together = { departures: async () => all, travelGroups: async () => TRIPS, passport: async (n) => (n === 7 ? JAR : null) };
  const boussole = new Boussole({ name: "says", readDesire: async () => desire({ intent: "question", cities: [], ...d }), traceQuest: async (input) => { shown = input; return quest(q); } },
    { all: async () => [item(1)] }, [], undefined, [], null, together);
  const answer = await boussole.answer({ requestId: "r", conversationId: "c", clientId: "k", message, history: [] }, new AbortController().signal);
  return { ...answer, shown: shown! };
}

test("the departures are told with their price, what is missing and who is paid, and open", async () => {
  const { shown, reply, links } = await ask({ reply: "Une journée chez les potiers de Safi part le 14 février à 10h, garanti, pour 350 MAD par personne (D2).", used: ["D2"], names: ["Une journée chez les potiers de Safi"] }, "Quels départs cette semaine ?");
  assert.match(shown.together, /^D1 \| DEPARTURE \| Deux jours .* \| Marrakech \| from 2027-02-08 to 2027-02-09, at 09:00 \| 600 MAD per person, paid on the spot that day \| not guaranteed yet: 2 more people needed before 2027-02-01, or it is cancelled \| 6 places left/m);
  assert.match(shown.together, /^D2 .*to the agency Agence fictive \| guaranteed: it leaves/m);
  assert.match(questContext(shown), /<together>\nD1/);
  assert.equal(reply, "Une journée chez les potiers de Safi part le 14 février à 10h, garanti, pour 350 MAD par personne.");
  assert.deepEqual(links, [{ kind: "PAGE", refId: "DEPARTURES" }, { kind: "DEPARTURE", refId: SAFI.id }]);
  assert.doesNotMatch((await ask({ reply: "Voici. Il coûte 999 MAD." }, "Quels départs cette semaine ?")).reply, /999/);
});

test("their town and dates come first; the others only when they ask and nothing is there", () => {
  const asked = desire({ intent: "question", cities: ["Safi"], needs: ["departures"] });
  assert.deepEqual(fitting(OPEN, asked, true), [SAFI]);
  assert.deepEqual(fitting(OPEN, { ...asked, cities: ["Rabat"] }, true), OPEN);
  assert.deepEqual(fitting(OPEN, { ...asked, cities: [], startDate: "2027-02-09", days: 1 }, true), [MARRAKECH]);
  assert.deepEqual(fitting(OPEN, desire({ cities: ["Rabat"] }), false), []);
  assert.deepEqual(fitting(OPEN, desire({ cities: ["Marrakech"], startDate: "2027-02-05", days: 3 }), false), []);
  assert.deepEqual(fitting(OPEN, desire({ cities: ["Marrakech"], startDate: "2027-02-07", days: 3 }), false), [MARRAKECH]);
  assert.deepEqual(fitting(OPEN, desire({ intent: "question" }), false), []);
});

test("a plan may speak of a departure, never hold one", async () => {
  const days = [{ city: "Marrakech", note: null, stops: [visit("L1"), visit("D1")] }];
  const { itinerary, links } = await ask({ reply: "Voici. Deux jours dans les ateliers de Marrakech vous irait aussi.", itinerary: trip({ days }) }, "deux jours à Marrakech", { intent: "itinerary", cities: ["Marrakech"], startDate: "2027-02-08", days: 2 });
  assert.equal(itinerary?.days[0]?.stops.length, 1);
  assert.deepEqual(links, [{ kind: "DEPARTURE", refId: MARRAKECH.id }]);
});

test("whoever wants company is shown the travel groups too", async () => {
  const { shown, links } = await ask({ reply: "Le groupe Désert et étoiles cherche du monde.", used: [] }, "Je ne veux pas voyager seule", { needs: ["community"] });
  assert.match(shown.together, /^V1 \| TRAVEL GROUP \| Désert et étoiles \| Merzouga \| from 2027-03-14 to 2027-03-18 \| 4 places left/m);
  assert.ok(links?.some((l) => l.kind === "TRAVEL_GROUP" && l.refId === TRIPS[0]!.id));
});

test("the passport of an object: declared is never told as verified, and a traveller's own papers are not one", async () => {
  const { shown, links } = await ask({ reply: "Cette jarre a été faite par Fatima Zahra.", used: ["O1"], names: ["Fatima Zahra"] }, "Que dit le passeport n° 7 ?");
  assert.match(shown.passport, /made by: Fatima Zahra \(verified by the team on 2026-12-05\) \| working time: 6 heures \(declared by the artisan on 2026-12-01, not verified\)/);
  assert.deepEqual(links, [{ kind: "PASSPORT", refId: "7" }]);
  assert.match((await ask({ reply: "Je ne le trouve pas." }, "passeport numéro 99")).shown.passport, /No object has the passport number 99/);
  for (const m of ["Mon passeport expire dans 6 mois", "J'ai perdu mon passeport il y a 2 jours", "passport valid 3 months"]) assert.equal(passportAsked(m), null, m);
  for (const m of ["passport number 12", "https://marocsphere.com/passport/12", "le passeport de l'objet 12"]) assert.equal(passportAsked(m), 12, m);
});

test("the wish for an outing with others and the new pages are heard", () => {
  for (const m of ["Quels départs garantis ?", "Any group tours?", "une sortie en groupe à Safi", "salidas en grupo"]) assert.ok(withSaidNeeds(desire({ intent: "question" }), m).needs.includes("departures"), m);
  assert.deepEqual(withSaidNeeds(desire({ intent: "question" }), "Le départ du train pour Fès ?").needs, []);
  for (const [m, page] of [["mes départs", "MY_DEPARTURES"], ["un compagnon de voyage", "TRAVEL_GROUPS"], ["Comment devenir partenaire ?", "PARTNERS"], ["mon riad veut rejoindre MarocSphere", "PARTNERS"]] as const) assert.ok(pagesFor(desire(), m).includes(page), m);
});

test("read from the API for a minute, only what can be joined, and nothing when it is down", async (t) => {
  let calls = 0;
  // Mocked once: a second mock would restore the first one, and leave it to the other tests.
  let down = false;
  t.mock.method(globalThis, "fetch", async (url: string) => {
    if (down) throw new Error("down");
    calls++;
    const list = LISTS[new URL(url).pathname.replace("/api/public/", "")];
    return list ? Response.json({ data: list }) : Response.json({}, { status: url.includes("passports") ? 404 : 503 });
  });
  const api = new PublicTogether("http://api");
  assert.deepEqual((await api.departures()).map((d) => d.id), OPEN.map((d) => d.id));
  assert.equal((await api.departures())[0]?.id, MARRAKECH.id);
  assert.equal(calls, 1);
  assert.equal((await api.travelGroups()).length, 1);
  assert.equal(await api.passport(3), null);
  down = true;
  t.mock.method(console, "warn", () => {});
  assert.deepEqual(await new PublicTogether("http://api").departures(), []);
});
