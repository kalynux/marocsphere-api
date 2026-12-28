import { readFileSync } from "node:fs";
import { z } from "zod";
import { rotated } from "../agents/rotate.ts";
import type { Desire } from "../brain/brain.ts";
import { nameKey, townKey } from "../text.ts";
import type { Item } from "./catalog.ts";

/**
 * Useful places of OpenStreetMap: where to eat, sleep, change money, go out. Nobody at MarocSphere verified them, so they never
 * enter an itinerary's stops and the code itself says so below the reply. `osm/map.json` is under the ODbL, apart from
 * everything else: © OpenStreetMap contributors. Written by `npm run import:map`.
 */
export const NEEDS = ["eat", "cafe", "stay", "exchange", "going_out", "cinema", "shopping", "hammam", "health", "police", "transport", "sight"] as const;
export type Need = (typeof NEEDS)[number];
export interface MapPlace {
  need: Need;
  /** "hotel", "pharmacy": OpenStreetMap's own word, with the cuisine for a restaurant. */
  type: string;
  name: string;
  city: string;
  lat: number;
  lng: number;
  /** How much the map knows of it, 0 to 5. That is fame, not quality: only `npm run exposure` reads it, never a ranking. */
  known: number;
}
const Row = z.tuple([z.enum(NEEDS), z.string(), z.string().min(1), z.string(), z.number(), z.number(), z.number()]);

export function readMap(file: string | URL = new URL("./osm/map.json", import.meta.url)): MapPlace[] {
  return z.object({ places: z.array(Row) }).parse(JSON.parse(readFileSync(file, "utf8"))).places
    .map(([need, type, name, city, lat, lng, known]) => ({ need, type, name, city, lat, lng, known }));
}

type Point = { lat: number; lng: number };
const metres = (a: Point, b: Point) =>
  Math.hypot((a.lat - b.lat) * 111_320, (a.lng - b.lng) * 111_320 * Math.cos((a.lat * Math.PI) / 180));

const MAX_SHOWN = 10;
const NEARBY = 500;

/** Where the traveller stands or speaks of: the longest name of the catalogue or the map found in their words. */
function anchor(all: MapPlace[], items: Item[], cities: string[], said: string): Point | null {
  const words = nameKey(said);
  let best: { key: string; at: Point } | null = null;
  const seen = (name: string, city: string, at: Point | null) => {
    const key = nameKey(name);
    if (at && key.length > (best?.key.length ?? 5) && cities.includes(townKey(city)) && words.includes(key)) best = { key, at };
  };
  for (const i of items) seen(i.name, i.city, i.position);
  for (const p of all) seen(p.name, p.city, p);
  return (best as { at: Point } | null)?.at ?? null;
}

/** A few places for what they need, in the cities asked for: the nearest to a place they named, else each in its turn. */
export function findPlaces(all: MapPlace[], items: Item[], desire: Desire, said: string, seed = ""): Map<string, MapPlace> {
  const cities = desire.cities.map(townKey);
  const wanted = all.filter((p) => desire.needs.includes(p.need) && cities.includes(townKey(p.city)));
  if (wanted.length === 0) return new Map();
  const at = anchor(all, items, cities, said);
  const found = at ? wanted.sort((a, b) => metres(a, at) - metres(b, at)) : rotated(wanted, (p) => `${p.name} ${p.lat} ${p.lng}`, seed);
  // Each need gets its share: "a restaurant and an exchange office".
  const share = Math.ceil(MAX_SHOWN / desire.needs.length);
  return new Map(desire.needs.flatMap((n) => found.filter((p) => p.need === n).slice(0, share)).slice(0, MAX_SHOWN).map((p, i) => [`P${i + 1}`, p]));
}

/** `key | type | name | city | near ...`: the landmark is the catalogue's, so the model has no distance to guess. */
export function describePlaces(found: Map<string, MapPlace>, items: Item[]): string {
  const clean = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();
  const marks = items.flatMap((i) => (i.kind === "LANDMARK" && i.position ? [{ name: i.name, at: i.position }] : []));
  return [...found].map(([key, p]) => {
    const near = marks.map((m) => ({ ...m, d: metres(m.at, p) })).filter((m) => m.d <= NEARBY).sort((a, b) => a.d - b.d)[0];
    return [key, clean(p.type), clean(p.name), clean(p.city), ...(near ? [`near ${clean(near.name)}`] : [])].join(" | ");
  }).join("\n");
}

/** The ones the reply speaks of, whether the model listed their key or not. */
export function toldPlaces(found: Map<string, MapPlace>, used: string[], reply: string): MapPlace[] {
  const text = nameKey(reply);
  return [...found].filter(([key, p]) => used.includes(key) || (nameKey(p.name).length > 3 && text.includes(nameKey(p.name)))).map(([, p]) => p);
}
