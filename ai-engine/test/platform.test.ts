import assert from "node:assert/strict";
import { test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { Boussole } from "../src/boussole.ts";
import type { QuestInput } from "../src/brain/brain.ts";
import { questContext } from "../src/brain/prompts.ts";
import type { GroupItem } from "../src/contract.ts";
import { Community, pagesFor } from "../src/knowledge/platform.ts";
import type { MapPlace } from "../src/knowledge/map.ts";
import { desire, item, quest, trip, visit } from "./helpers.ts";

/** D-210: Fatima knows the whole site, and opens its pages. */
const GUIDE = item(2, { kind: "GUIDE", name: "Hassan Idrissi", price: null, hourlyPrice: 25_000 });
const WORKSHOP = item(3, { kind: "PRODUCT", name: "Tapis Ouaouzguit", city: "Rabat", price: null, workshop: { price: 40_000, minutes: 180, people: 6, city: "Taznakht" } });
const SOLD = item(4, { kind: "PRODUCT", name: "Bol vert", city: "Taznakht", price: 18_000 });
const SOLD_TOO = item(5, { kind: "PRODUCT", name: "Plat bleu", city: "Marrakech", price: 9_000, workshop: { price: 15_000, minutes: 60, people: 4, city: "Safi" } });
const GROUPS: GroupItem[] = [
  { id: "g1", name: { fr: "Randonnée et montagne", en: "Hiking and mountains", ar: "المشي والجبال" }, description: { fr: "Atlas |\n<b>", en: "Atlas", ar: "الأطلس" } },
  { id: "g2", name: { fr: "Cuisine marocaine", en: "Moroccan food", ar: "المطبخ المغربي" }, description: { fr: "Plats", en: "Dishes", ar: "أطباق" } },
];
const MALL: MapPlace = { need: "shopping", type: "mall", name: "Galerie Menara", city: "Marrakech", lat: 31.6, lng: -8, known: 0 };

async function ask(q: Parameters<typeof quest>[0], message: string, d: Parameters<typeof desire>[0] = {}, items = [item(1), GUIDE, WORKSHOP, SOLD, SOLD_TOO]) {
  let shown: QuestInput | undefined;
  let read = 0;
  const brain = { name: "says", readDesire: async () => desire({ intent: "question", ...d }), traceQuest: async (input: QuestInput) => { shown = input; return quest(q); } };
  const answer = await new Boussole(brain, { all: async () => items }, [], undefined, [MALL], { groups: async () => { read++; return GROUPS; } })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  return { ...answer, shown: shown!, read };
}

test("their bookings: how it works is told, and the page opens", async () => {
  const { shown, links, reply } = await ask({ reply: "Remboursement complet jusqu'à 48 heures avant. Votre page le montre.", used: ["H1"] }, "Comment annuler ma réservation ?");
  assert.match(shown.platform, /^H1 \| .*Full refund until 48 hours/);
  assert.match(questContext(shown), /<platform>\nH1/);
  assert.match(reply, /48 heures/);
  assert.deepEqual(links, [{ kind: "PAGE", refId: "BOOKINGS" }]);
});

test("the pages are heard in the travellers' languages, and not in a question on Morocco", () => {
  for (const [m, page] of [["Where is my parcel?", "ORDERS"], ["¿Dónde está mi pedido?", "ORDERS"], ["Wo ist meine Buchung?", "BOOKINGS"], ["je veux contacter le support", "SUPPORT"], ["mes favoris", "FAVORITES"], ["أين حجزي؟", "BOOKINGS"]] as const)
    assert.deepEqual(pagesFor(desire(), m), [page], m);
  assert.deepEqual(pagesFor(desire(), "Faut-il réserver pour le jardin Majorelle ?"), []);
  assert.deepEqual(pagesFor(desire({ pages: ["PROFILE", "CART", "POSTS", "MESSAGES"] }), "?").length, 3);
});

test("whoever does not want to travel alone is shown the groups, and can open the one named", async () => {
  const { shown, links, reply } = await ask({ reply: "Le groupe Randonnée et montagne vous ira bien (C1).", used: [], names: ["Randonnée et montagne"] }, "Comment rencontrer d'autres voyageurs ?");
  assert.equal(shown.groups.split("\n")[0], "C1 | GROUP | Randonnée et montagne | Atlas b");
  assert.equal(reply, "Le groupe Randonnée et montagne vous ira bien.");
  assert.deepEqual(links, [{ kind: "PAGE", refId: "COMMUNITY" }, { kind: "GROUP", refId: "g1" }]);
  const other = await ask({ reply: "Voici." }, "Que voir ?");
  assert.deepEqual([other.read, other.shown.groups], [0, ""]);
});

test("the guide and the place of the answer can be opened; of a trip, only what is booked; a product has its card", async () => {
  assert.deepEqual((await ask({ reply: "Lieu 1 avec Hassan Idrissi.", used: ["L1", "G1"] }, "Que voir ?")).links, [{ kind: "LANDMARK", refId: "id-1" }, { kind: "GUIDE", refId: "id-2" }]);
  const days = [{ city: "Marrakech", note: null, stops: [visit("L1"), visit("G1")] }];
  assert.deepEqual((await ask({ itinerary: trip({ days }) }, "un jour", { intent: "itinerary" })).links, [{ kind: "GUIDE", refId: "id-2" }]);
  const bought = await ask({ reply: "Le Bol vert.", used: ["M1"] }, "offrir un cadeau", { needs: ["products"] }, [SOLD]);
  assert.deepEqual([bought.products, bought.links], [["id-4"], undefined]);
  const made = await ask({ reply: "Le Bol vert.", used: ["M1"] }, "offrir un cadeau", { needs: ["products"] }, [{ ...SOLD, cooperative: "c-1" }]);
  assert.deepEqual(made.links, [{ kind: "COOPERATIVE", refId: "c-1" }]);
  const three = [1, 2, 3].map((n) => item(20 + n, { cooperative: `c-${n}` }));
  assert.deepEqual((await ask({ reply: "Voici.", used: ["L1", "L2", "L3"] }, "Que voir ?", {}, three)).links?.filter((l) => l.kind === "COOPERATIVE").length, 2);
  const many = Array.from({ length: 12 }, (_, i) => item(10 + i));
  assert.equal((await ask({ reply: "Voici.", used: many.map((_, i) => `L${i + 1}`) }, "Que voir ?", {}, many)).links?.length, 5);
});

test("a workshop is proposed to whoever wants to make, in its own town, and is not for sale", async () => {
  const made = await ask({ reply: "Le Tapis Ouaouzguit : 400 MAD par personne.", used: [] }, "un atelier de tissage", { cities: ["Taznakht"] });
  assert.match(made.shown.catalog, /M1 \| PRODUCT \| Tapis Ouaouzguit \| Rabat \| PALACE \| workshop with the artisan 400 MAD per person, 180 minutes, 6 people at most, in Taznakht/);
  assert.doesNotMatch(made.shown.catalog, /Bol vert/);
  assert.match(made.reply, /400 MAD/);
  assert.deepEqual(made.products, ["id-3"]);
  assert.doesNotMatch((await ask({ reply: "Voici." }, "acheter un tapis")).shown.catalog, /Ouaouzguit/);
  const both = [WORKSHOP, ...Array.from({ length: 12 }, (_, i) => item(20 + i, { kind: "PRODUCT", city: "Taznakht", price: null, workshop: { price: 5_000, minutes: 60, people: 2, city: "Safi" } }))];
  assert.match((await ask({ reply: "Voici." }, "un atelier", { cities: ["Taznakht"] }, both)).shown.catalog, /^M1 \| PRODUCT \| Tapis Ouaouzguit/m);
});

test("with only workshops, the shops of the map still answer", async () => {
  assert.match((await ask({ reply: "Voici." }, "un centre commercial", { intent: "recommendation", needs: ["products", "shopping"] }, [item(1), WORKSHOP])).shown.places, /Galerie Menara/);
});

test("the wish to make and the wish for company are heard", () => {
  const needs = (m: string) => withSaidNeeds(desire({ intent: "question" }), m).needs;
  for (const m of ["un atelier de poterie", "a pottery class", "taller de cerámica"]) assert.ok(needs(m).includes("workshop"), m);
  for (const m of ["I want to meet other travellers", "voyager avec d'autres voyageurs"]) assert.ok(needs(m).includes("community"), m);
  assert.deepEqual(needs("Quel temps fait-il à Fès ?"), []);
  assert.deepEqual(withSaidNeeds(desire(), "3 jours avec d'autres voyageurs, un restaurant et un atelier de cuir").needs, ["workshop", "community"]);
});

test("the groups are read from the API once, and none when the community is off", async (t) => {
  let calls = 0;
  let off = false;
  t.mock.method(globalThis, "fetch", async () => { calls++; return off ? Response.json({ success: false }, { status: 503 }) : Response.json({ data: LISTS["community/groups"] }); });
  const community = new Community("http://api");
  assert.equal((await community.groups())[0]?.name.en, "Hiking and mountains");
  await community.groups();
  assert.equal(calls, 1);
  t.mock.method(console, "warn", () => {});
  off = true;
  assert.deepEqual(await new Community("http://api").groups(), []);
});
