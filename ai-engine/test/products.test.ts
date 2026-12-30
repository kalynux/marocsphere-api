import assert from "node:assert/strict";
import { test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { Boussole } from "../src/boussole.ts";
import type { QuestInput } from "../src/brain/brain.ts";
import { Catalog } from "../src/knowledge/catalog.ts";
import type { MapPlace } from "../src/knowledge/map.ts";
import { desire, item, quest, trip, visit } from "./helpers.ts";

/** The owner's own question of 2026-12-29: "proposer moi des produits artisans" got two artisans and no product. */
const POTTER = item(3, { kind: "ARTISAN", name: "Mustapha Tamegrouti", city: "Zagora", position: { lat: 30.26, lng: -5.68 } });
const piece = (n: number, name: string, city: string) => item(n, { kind: "PRODUCT", name, city, category: "POTTERY_CERAMICS", price: 18_000, description: "made by Mustapha Tamegrouti", madeBy: "id-3" });
const ITEMS = [item(1), POTTER, piece(10, "Bol vert de Tamegroute", "Zagora"), piece(11, "Chandelier vert", "Zagora"), piece(12, "Plateau de zellige", "Marrakech")];
const MALL: MapPlace = { need: "shopping", type: "mall", name: "Galerie Menara", city: "Marrakech", lat: 31.6, lng: -8, known: 0 };

async function ask(q: Parameters<typeof quest>[0], message = "proposer moi des produits artisans", d: Parameters<typeof desire>[0] = {}) {
  let shown: QuestInput | undefined;
  const brain = { name: "says", readDesire: async () => desire({ intent: "recommendation", ...d }), traceQuest: async (input: QuestInput) => { shown = input; return quest(q); } };
  const answer = await new Boussole(brain, { all: async () => ITEMS }, [], undefined, [MALL])
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message, history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  return { ...answer, shown: shown! };
}

test("products are shown to the model from every city, those of the city asked for first", async () => {
  const { shown } = await ask({ reply: "Voici." });
  assert.match(shown.catalog, /M1 \| PRODUCT \| Plateau de zellige \| Marrakech \| POTTERY_CERAMICS \| 180 MAD \| made by Mustapha Tamegrouti/);
  assert.match(shown.catalog, /Bol vert de Tamegroute \| Zagora/);
  assert.doesNotMatch(shown.catalog, /180 MAD per person/);
});

test("the answer gives the products it proposes, and their artisan's point once", async () => {
  const { products, places, sources, reply } = await ask({ reply: "Le Plateau de zellige (M1) à 180 MAD, et le Bol vert de Tamegroute.", used: ["M1"] });
  assert.deepEqual(new Set(products), new Set(["id-12", "id-10"]), "the second is named without its key");
  assert.deepEqual(places?.map((p) => [p.kind, p.name]), [["ARTISAN", "Mustapha Tamegrouti"]]);
  assert.equal(reply, "Le Plateau de zellige à 180 MAD, et le Bol vert de Tamegroute.");
  assert.ok(sources.includes("MarocSphere · Plateau de zellige (Marrakech)"));
});

test("without the wish to buy, no product is shown nor given", async () => {
  const answer = await ask({ reply: "Voici.", used: ["M1"] }, "que voir ce matin ?");
  assert.doesNotMatch(answer.shown.catalog, /PRODUCT/);
  assert.equal("products" in answer, false);
});

test("a product is never a stop of a trip", async () => {
  const days = [{ city: "Marrakech", note: null, stops: [visit("L1"), visit("M1")] }];
  const { itinerary } = await ask({ itinerary: trip({ days }) }, "un jour à Marrakech", { intent: "itinerary", needs: ["products"] });
  assert.deepEqual(itinerary?.days[0]?.stops.map((s) => s.refId), ["id-1"]);
});

test("the shops of the map only stand in when there is nothing to buy on MarocSphere", async () => {
  assert.equal((await ask({ reply: "Voici." }, undefined, { needs: ["products", "shopping"] })).shown.places, "");
  assert.match((await ask({ reply: "Voici." }, "un centre commercial", { needs: ["shopping"] })).shown.places, /Galerie Menara/);
});

test("what is out of stock is not proposed, a workshop is, without a price of sale", async (t) => {
  t.mock.method(globalThis, "fetch", async (url: string) => Response.json({ data: LISTS[new URL(url).pathname.replace("/api/public/", "")], meta: { pages: 1 } }));
  const products = (await new Catalog("http://api", 60_000).all()).filter((i) => i.kind === "PRODUCT");
  assert.deepEqual(products.map((p) => [p.name, p.city, p.price, p.description]), [["Tajine émaillé de Safi", "Safi", 28_000, "made by Fatima Zahra"],
    ["Tapis Ouaouzguit", "Taznakht", null, "made by Artisan Trois, of the cooperative Coopérative Exemple; sustainability level gold, from what the artisan declares"]]);
  assert.deepEqual(products[1]!.workshop, { price: 40_000, minutes: 180, people: 6, city: "Taznakht" });
});

test("the wish to buy is heard in the languages of the travellers", () => {
  const wants = (m: string) => withSaidNeeds(desire({ intent: "question" }), m).needs.includes("products");
  for (const m of ["proposer moi des produits artisans", "Je veux rapporter un tapis", "Where can I buy a rug?", "handmade gifts please", "Quiero comprar una alfombra",
    "Ich möchte einen Teppich kaufen", "vorrei comprare un tappeto", "quero comprar um tapete", "ik wil een tapijt kopen", "أريد منتجات تقليدية"]) assert.equal(wants(m), true, m);
  for (const m of ["Quel temps fait-il ?", "un souvenir inoubliable de Fès", "Où acheter une carte SIM ?", "What is zellige?"]) assert.equal(wants(m), false, m);
});
