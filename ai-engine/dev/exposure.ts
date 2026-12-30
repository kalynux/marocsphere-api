/**
 * `npm run exposure`: which places the engine shows over many simulated requests, without any model. It measures what is SHOWN to the
 * model, not what travellers do. The goals were written on 2026-12-28, before the first run: change the engine to meet them, never them.
 * The map is real; the large catalogue is synthetic, because the real one is still too small to be cut.
 */
import { shortlist } from "../src/agents/authentic.ts";
import type { Desire } from "../src/brain/brain.ts";
import type { Item } from "../src/knowledge/catalog.ts";
import { findPlaces, type MapPlace, type Need, readMap } from "../src/knowledge/map.ts";

const REQUESTS = 600;
const desire = (city: string, needs: Need[]): Desire => ({
  restated: "", intent: "question", changesTrip: false, language: "fr", cities: [city], openToOtherCities: false, days: 1, startDate: null,
  pace: "normal", topics: [], needs, practical: [], pages: [], danger: "none", underlying: null,
});
const goals: [what: string, value: number, met: (v: number) => boolean, goal: string][] = [];
const percent = (n: number, of: number) => Math.round((1000 * n) / of) / 10;

// The map
const map = readMap();
const wishes: [string, Need][] = ["Marrakech", "Fès"].flatMap((c) => (["eat", "stay", "exchange", "going_out", "shopping"] as Need[]).map((n): [string, Need] => [c, n]));
const eligible = wishes.map(([c, n]) => map.filter((p) => p.city === c && p.need === n));
/** Of each wish, the tenth the map knows best: what a ranking by fame would serve. */
const famous = new Set(eligible.flatMap((all) => [...all].sort((a, b) => b.known - a.known).slice(0, Math.ceil(all.length / 10))));
const seen = new Map<MapPlace, number>();
let shown = 0, right = 0, stable = 0, near = 0, asked = 0, documented = 0;
const anchors = map.filter((p) => p.need === "stay" && p.name.length > 9);
for (let r = 0; r < REQUESTS; r++) {
  const [city, need] = wishes[r % wishes.length]!;
  const wish = desire(city, [need]);
  const list = [...findPlaces(map, [], wish, "où aller ?", `conversation-${r}`).values()];
  if (JSON.stringify(list) === JSON.stringify([...findPlaces(map, [], wish, "où aller ?", `conversation-${r}`).values()])) stable++;
  for (const p of list) {
    shown++;
    seen.set(p, (seen.get(p) ?? 0) + 1);
    if (p.city === city && p.need === need) right++;
    if (p.known > 0) documented++;
  }
  const from = anchors[(r * 7) % anchors.length]!;
  if (from.city !== city) continue;
  asked++;
  const first = [...findPlaces(map, [], wish, `près de ${from.name}`, `conversation-${r}`).values()][0]!;
  const d = (p: MapPlace) => Math.hypot((p.lat - from.lat) * 111, (p.lng - from.lng) * 111 * Math.cos((from.lat * Math.PI) / 180));
  // The same name can stand at two addresses: within 300 m of the best is near.
  const best = Math.min(...eligible[r % wishes.length]!.map(d));
  if (d(first) <= best + 0.3) near++;
}
const possible = eligible.reduce((n, all) => n + all.length, 0);
goals.push(["map: different places shown, % of the eligible ones", percent(seen.size, possible), (v) => v >= 60, ">= 60"],
  ["map: what goes to the tenth best known, %", percent([...seen].reduce((n, [p, c]) => n + (famous.has(p) ? c : 0), 0), shown), (v) => v <= 25, "<= 25"],
  ["map: right city and right need, %", percent(right, shown), (v) => v === 100, "100"],
  ["map: the nearest first when a place is named, %", percent(near, asked), (v) => v >= 95, ">= 95"],
  ["map: same conversation, same places, %", percent(stable, REQUESTS), (v) => v === 100, "100"]);

// A catalogue ten times today's, sorted by rating as the API gives it
const people = (kind: Item["kind"], n: number): Item[] => Array.from({ length: n }, (_, i) => ({
  kind, id: `${kind}-${i}`, name: `${kind} numéro ${i} fin`, city: "Marrakech", category: "Tissage", description: null, price: null, hourlyPrice: null,
  minutes: null, position: null, rating: { average: Math.round(50 - (30 * i) / n) / 10, count: n - i },
}));
const catalogue = [...people("ARTISAN", 80), ...people("GUIDE", 80)];
const counts = new Map<string, number>();
let named = 0, entries = 0;
for (let r = 0; r < REQUESTS; r++) {
  const wish = desire("Marrakech", []);
  for (const i of shortlist(catalogue, wish, new Set(), `conversation-${r}`, "un artisan ?").values()) { entries++; counts.set(i.id, (counts.get(i.id) ?? 0) + 1); }
  const target = catalogue[(r * 13) % catalogue.length]!;
  if ([...shortlist(catalogue, wish, new Set(), `conversation-${r}`, `je veux voir ${target.name}`).values()].includes(target)) named++;
}
const top = catalogue.filter((i) => Number(i.id.split("-")[1]) < 8).reduce((n, i) => n + (counts.get(i.id) ?? 0), 0);
goals.push(["catalogue: artisans and guides shown at least once, %", percent(counts.size, catalogue.length), (v) => v === 100, "100"],
  ["catalogue: what goes to the tenth best rated, %", percent(top, entries), (v) => v <= 25, "<= 25"],
  ["catalogue: the one asked by name is shown, %", percent(named, REQUESTS), (v) => v === 100, "100"]);

for (const [what, value, met, goal] of goals) console.info(`${met(value) ? "ok     " : "NOT MET"} ${what}: ${value} (goal ${goal})`);
console.info(`for information, map places with a site, hours or an article, %: ${percent(documented, shown)}`);
if (goals.some(([, v, met]) => !met(v))) process.exitCode = 1;
