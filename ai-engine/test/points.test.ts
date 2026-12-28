import assert from "node:assert/strict";
import { test } from "node:test";
import { Boussole } from "../src/boussole.ts";
import type { MapPlace } from "../src/knowledge/map.ts";
import { desire, item, quest, says, trip, visit } from "./helpers.ts";

const PLACES = [
  item(1, { name: "Palais Bahia", position: { lat: 31.62, lng: -7.98 } }), item(2, { name: "Jardin Majorelle", position: { lat: 31.64, lng: -8 } }),
  item(3, { kind: "ARTISAN", name: "Youssef Benali" }),
];
const MAP: MapPlace[] = [{ need: "exchange", type: "bureau de change", name: "Change 1", city: "Marrakech", lat: 31.625, lng: -7.99, known: 0 }];
const ask = (q: Parameters<typeof quest>[0], d: Parameters<typeof desire>[0] = {}) => new Boussole(says(quest(q), desire(d)), { all: async () => PLACES }, [], undefined, MAP)
  .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "Bonjour", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));

test("a trip gives its points day by day, in the order of its stops", async () => {
  const days = [{ city: "Marrakech", note: null, stops: [visit("L1"), visit("A1")] }, { city: "Marrakech", note: null, stops: [visit("L2")] }];
  const { places, itinerary } = await ask({ itinerary: trip({ days }) }, { days: 2 });
  assert.deepEqual(places?.map((p) => [p.day, p.name, p.verified]), [[1, "Palais Bahia", true], [2, "Jardin Majorelle", true]]);
  assert.equal(itinerary?.days[0]?.stops.some((s) => s.kind === "ARTISAN"), true, "in the trip, but nobody knows where the workshop is");
});

test("a workshop its artisan shows is a stop on the way", async () => {
  const shop = item(3, { kind: "ARTISAN", name: "Youssef Benali", position: { lat: 31.621, lng: -7.981 } });
  const days = [{ city: "Marrakech", note: null, stops: [visit("L1"), visit("L2"), visit("A1")] }];
  const { places } = await new Boussole(says(quest({ itinerary: trip({ days }) }), desire()), { all: async () => [PLACES[0]!, PLACES[1]!, shop] }, [], undefined, MAP)
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "Bonjour", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  assert.deepEqual(places?.map((p) => [p.kind, p.name]), [["LANDMARK", "Palais Bahia"], ["ARTISAN", "Youssef Benali"], ["LANDMARK", "Jardin Majorelle"]]);
});

test("the places of a reply go on the map, the unverified ones said so", async () => {
  const { places } = await ask({ reply: "Voici.", used: ["L1", "P1"] }, { intent: "question", needs: ["exchange"] });
  assert.deepEqual(places, [
    { kind: "LANDMARK", refId: "id-1", name: "Palais Bahia", city: "Marrakech", latitude: 31.62, longitude: -7.98, day: null, verified: true },
    { kind: "MAP", name: "Change 1", city: "Marrakech", latitude: 31.625, longitude: -7.99, day: null, verified: false },
  ]);
  assert.equal("places" in (await ask({ reply: "Bonjour !" }, { intent: "other" })), false);
});
