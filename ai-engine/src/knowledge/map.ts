import { readFileSync } from "node:fs";
import { z } from "zod";
import { rotated } from "../agents/rotate.ts";
import type { Desire } from "../brain/brain.ts";
import { nameKey, sentences, townKey } from "../text.ts";
import type { Item } from "./catalog.ts";

/**
 * Useful places of public maps: where to eat, sleep, change money, go out. Nobody at MarocSphere verified them, so they never
 * enter an itinerary's stops and the code itself says so below the reply. `osm/map.json` is under the ODbL, apart from
 * everything else: © OpenStreetMap contributors. Written by `npm run import:map`. `overture/places.json`, of other towns, comes from
 * Overture Maps under its own licences, in its own file: written by `npm run import:overture`.
 */
export const NEEDS = ["eat", "cafe", "stay", "exchange", "going_out", "cinema", "shopping", "hammam", "health", "police", "transport", "sight", "sport"] as const;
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
  /** Overture Maps instead of OpenStreetMap: each has its own credit. */
  overture?: true;
  /** Given by the team, its point found on one or the other: both are credited. */
  either?: true;
}
export const mapName = (p: MapPlace) => (p.either ? "Overture Maps, OpenStreetMap" : p.overture ? "Overture Maps" : "OpenStreetMap");
/** The credit each licence asks for, of the places told only. */
export const creditOf = (told: MapPlace[]): string => [
  ...(told.some((p) => p.either || !p.overture) ? ["© OpenStreetMap"] : []),
  ...(told.some((p) => p.overture) ? ["Overture Maps Foundation, Meta, Microsoft, Foursquare, overturemaps.org"] : []),
].join(" ; ");
const Row = z.tuple([z.enum(NEEDS), z.string(), z.string().min(1), z.string(), z.number(), z.number(), z.number()]);

export function readMap(file: string | URL = new URL("./osm/map.json", import.meta.url)): MapPlace[] {
  return z.object({ places: z.array(Row) }).parse(JSON.parse(readFileSync(file, "utf8"))).places
    .map(([need, type, name, city, lat, lng, known]) => ({ need, type, name, city, lat, lng, known }));
}

const OvertureRow = z.tuple([z.enum(NEEDS), z.string(), z.string().min(1), z.string().min(1), z.number(), z.number()]);
export function readOverture(file: string | URL = new URL("./overture/places.json", import.meta.url)): MapPlace[] {
  return z.object({ places: z.array(OvertureRow) }).parse(JSON.parse(readFileSync(file, "utf8"))).places
    .map(([need, type, name, city, lat, lng]) => ({ need, type, name, city, lat, lng, known: 0, overture: true }));
}
/** Every place the engine may tell of beside the verified catalogue. */
/** The addresses the team gave: no fame, no rank, each in its turn like the others. */
export const readEstablishments = (): MapPlace[] => readOverture(new URL("./overture/team.json", import.meta.url)).map((p) => ({ ...p, either: true }));
export const readPlaces = (): MapPlace[] => [...readMap(), ...readOverture(), ...readEstablishments()];

type Point = { lat: number; lng: number };
export const metres = (a: Point, b: Point) =>
  Math.hypot((a.lat - b.lat) * 111_320, (a.lng - b.lng) * 111_320 * Math.cos((a.lat * Math.PI) / 180));

const MAX_SHOWN = 10;
const NEARBY = 500;

/** "7da jemaa el fna" speaks of "Place Jemaa el-Fna". */
export const KIND_BEFORE = /^(?:place|mosquée|jardins?|palais|médersa|musée|tour|site|souks?|kasbah) (?:de la |de |du |des |d['’]|la |le )?/i;
/** Its many spellings, in the city's most asked place. */
const JEMAA = /(?<!\p{L})(?:j|dj)[ae]?m(?:a{1,2}|3|e3|aa3)[ -]*(?:e?l|al)?[ -]*fe?na(?!\p{L})|جامع الفنا/iu;

/** Where the traveller stands or speaks of: the longest name of the catalogue or the map found in their words. */
function anchor(all: MapPlace[], items: Item[], cities: string[], said: string): Point | null {
  const words = nameKey(said.replace(JEMAA, "jemaa el fna"));
  let best: { key: string; at: Point } | null = null;
  const seen = (name: string, city: string, at: Point | null) => {
    const key = nameKey(name.replace(KIND_BEFORE, ""));
    if (at && key.length > (best?.key.length ?? 5) && cities.includes(townKey(city)) && words.includes(key)) best = { key, at };
  };
  for (const i of items) seen(i.name, i.city, i.position);
  for (const p of all) seen(p.name, p.city, p);
  return (best as { at: Point } | null)?.at ?? null;
}

/** A few places for what they need, in the cities asked for: the nearest to a place they named, else each in its turn. */
export function findPlaces(all: MapPlace[], items: Item[], desire: Desire, said: string, seed = ""): Map<string, MapPlace> {
  const cities = desire.cities.map(townKey);
  const here = items.filter((i) => i.kind === "LANDMARK" && cities.includes(townKey(i.city)));
  // What to see, and what to buy, comes from the verified catalogue as long as it has something.
  const covered = new Set([...(here.length > 0 ? ["sight"] : []), ...(desire.needs.includes("products") && items.some((i) => i.kind === "PRODUCT" && i.price !== null) ? ["shopping"] : [])]);
  const needs = desire.needs.filter((n): n is Need => n !== "products" && n !== "workshop" && n !== "community" && !covered.has(n));
  const verified = new Set(here.map((i) => nameKey(i.name)));
  const wanted = all.filter((p) => needs.includes(p.need) && cities.includes(townKey(p.city)) && !verified.has(nameKey(p.name)));
  if (wanted.length === 0) return new Map();
  const at = anchor(all, items, cities, said);
  const found = at ? wanted.sort((a, b) => metres(a, at) - metres(b, at)) : rotated(wanted, (p) => `${p.name} ${p.lat} ${p.lng}`, seed);
  // Each need gets its share: "a restaurant and an exchange office".
  const share = Math.ceil(MAX_SHOWN / needs.length);
  return new Map(needs.flatMap((n) => found.filter((p) => p.need === n).slice(0, share)).slice(0, MAX_SHOWN).map((p, i) => [`P${i + 1}`, p]));
}

/** `key | type | name | city | near ...`: the landmark is the catalogue's, so the model has no distance to guess. */
export function describePlaces(found: Map<string, MapPlace>, items: Item[]): string {
  const clean = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();
  return [...found].map(([key, p]) => {
    const near = landmarkNear(p, items);
    return [key, clean(p.type), clean(p.name), clean(p.city), ...(near ? [`near ${clean(near)}`] : [])].join(" | ");
  }).join("\n");
}

function landmarkNear(p: MapPlace, items: Item[]): string | null {
  const marks = items.flatMap((i) => (i.kind === "LANDMARK" && i.position ? [{ name: i.name, d: metres(i.position, p) }] : []));
  return marks.filter((m) => m.d <= NEARBY).sort((a, b) => a.d - b.d)[0]?.name ?? null;
}

const names = (text: string, p: MapPlace) => nameKey(p.name).length > 3 && nameKey(text).includes(nameKey(p.name));
export const MAX_LISTED = 6;

/**
 * The code itself writes the line of each place: name, kind, landmark nearby. A model adds "live music" or "traditional cooking" from
 * nowhere, so its own sentences about them leave.
 */
export function withMapList(reply: string, told: MapPlace[], items: Item[], words: { near: (name: string) => string; kinds: Record<string, string> }): string {
  if (told.length === 0) return reply;
  const list = told.slice(0, MAX_LISTED).map((p) => {
    const near = landmarkNear(p, items);
    const kind = words.kinds[p.type.split(",")[0]!];
    const facts = [kind, near && words.near(near)].filter(Boolean).join(", ");
    return `- ${p.name.replace(/\s+/g, " ")}${facts && ` : ${facts}`}`;
  }).join("\n");
  const said = sentences(reply);
  const first = said.findIndex((s) => told.some((p) => names(s, p)));
  const kept = (part: string[]) => part.filter((s) => !told.some((p) => names(s, p))).join("").trim();
  return (first < 0 ? [reply, list] : [kept(said.slice(0, first)), list, kept(said.slice(first))]).filter(Boolean).join("\n");
}

/** Asked for in so many words, and nothing but the map can answer: the code gives them even when the model forgot to. */
const PRACTICAL: ReadonlySet<Need> = new Set(["eat", "cafe", "stay", "exchange", "going_out", "cinema", "hammam", "health", "police", "transport", "sport"]);
export const forgotten = (found: Map<string, MapPlace>, answered = false): MapPlace[] =>
  [...found.values()].filter((p) => PRACTICAL.has(p.need) && !(answered && p.need === "transport")).slice(0, 3);

/** "Where to sleep and eat": two of each, one after the other, when the model gave three beds and one table. */
export function eachNeed(found: Map<string, MapPlace>, told: MapPlace[]): MapPlace[] {
  const needs = [...new Set([...found.values()].map((p) => p.need))];
  if (told.length === 0 || needs.length < 2 || needs.some((n) => !PRACTICAL.has(n))) return told;
  return needs.slice(0, MAX_LISTED / 2).flatMap((n) => {
    const chosen = told.filter((p) => p.need === n);
    const others = [...found.values()].filter((p) => p.need === n && !told.includes(p));
    return [...chosen, ...others.slice(0, Math.max(0, 2 - chosen.length))].slice(0, Math.floor(MAX_LISTED / Math.min(needs.length, MAX_LISTED / 2)));
  });
}

const ADDRESSES = /(?<!\p{L})(?:adresses?|addresses|direcciones|adressen|indirizzi|endereços|moradas|adresat|عناوين|places? (?:below|here)|here are (?:a few|some))(?!\p{L})/iu;
/** "Here are a few addresses", and none below: the promise leaves with them. */
export const withoutEmptyPromise = (reply: string, told: MapPlace[]): string =>
  (told.length > 0 ? reply : sentences(reply).filter((s) => !ADDRESSES.test(s)).join("").trim() || reply);

/** A restaurant, a bed or an exchange office, but in which town? Asked when the model forgot to. */
export const withTown = (reply: string, desire: Desire, question: string): string =>
  (desire.cities.length > 0 || desire.intent === "itinerary" || /[?؟]/.test(reply) || !desire.needs.some((n) => n === "eat" || n === "stay" || n === "exchange" || n === "health")
    ? reply : `${reply} ${question}`);

/** The ones the reply speaks of, whether the model listed their key or not. */
export function toldPlaces(found: Map<string, MapPlace>, used: string[], reply: string): MapPlace[] {
  return [...found].filter(([key, p]) => used.includes(key) || names(reply, p)).map(([, p]) => p);
}
