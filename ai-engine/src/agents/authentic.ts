import type { Desire, Quest } from "../brain/brain.ts";
import { type Item, isPlace } from "../knowledge/catalog.ts";
import { LIMITS } from "../contract.ts";
import { road, townsIn } from "../knowledge/practical.ts";
import { rotated } from "./rotate.ts";
import { cut, nameKey, sentences, townKey } from "../text.ts";

/**
 * A4, guarantee the authentic (R4). The model only sees verified entries, under short keys that mean
 * nothing elsewhere; what it answers with an unknown key or an unknown price does not get through.
 */
export type Shortlist = Map<string, Item>;

const PER_CITY = { LANDMARK: 40, EXPERIENCE: 15, ARTISAN: 8, GUIDE: 8, PRODUCT: 0 } as const;
const ELSEWHERE = { LANDMARK: 60, EXPERIENCE: 25, ARTISAN: 12, GUIDE: 12, PRODUCT: 0 } as const;
const PREFIX = { LANDMARK: "L", EXPERIENCE: "E", ARTISAN: "A", GUIDE: "G", PRODUCT: "M" } as const;
/** Bought on the site, so from any city: those of the cities asked for only come first. */
const PRODUCTS = 30;

/** The entries worth showing the model: those of the trip under discussion, then the cities asked for first, then
 * elsewhere if they may travel. What they name comes first; the rest takes turns, because the API lists people by rating. */
export function shortlist(items: Item[], desire: Desire, inTrip: ReadonlySet<string> = new Set(), seed = "", message = ""): Shortlist {
  const asked = [...new Set(desire.cities.map(townKey))].filter(Boolean);
  // "Aït Ben Haddou" is a place of the catalogue, not its city: the city it stands in is wanted then.
  const wanted = [...new Set(asked.flatMap((name) => (name.length < 5 || items.some((i) => townKey(i.city) === name) ? [name]
    : [name, ...items.filter((i) => i.kind === "LANDMARK" && nameKey(i.name).includes(name)).map((i) => townKey(i.city))])))];
  const chosen = items.filter((i) => inTrip.has(i.id));
  const words = nameKey(message);
  const named = (i: Item) => nameKey(i.name).length > 3 && words.includes(nameKey(i.name));
  const rest = rotated(items.filter((i) => !inTrip.has(i.id)), (i) => i.id, seed);
  const others = [...rest.filter(named), ...rest.filter((i) => !named(i))];
  const take = (from: Item[], limits: Record<Item["kind"], number>) => {
    const taken = { LANDMARK: 0, EXPERIENCE: 0, ARTISAN: 0, GUIDE: 0, PRODUCT: 0 };
    for (const item of from) if (taken[item.kind]++ < limits[item.kind]) chosen.push(item);
  };
  for (const city of wanted) take(others.filter((i) => townKey(i.city) === city), PER_CITY);
  // Nothing in the cities asked for: show the rest, so that the answer can offer it.
  if (desire.openToOtherCities || chosen.length === 0) {
    take(others.filter((i) => !wanted.includes(townKey(i.city))), ELSEWHERE);
  }
  const [buys, makes] = [desire.needs.includes("products"), desire.needs.includes("workshop")];
  if (buys || makes) {
    const products = others.filter((i) => i.kind === "PRODUCT" && ((buys && i.price !== null) || (makes && i.workshop)));
    // A piece is sent home, a workshop is a place to be: its own town counts.
    const here = (i: Item) => named(i) || wanted.includes(townKey(makes && i.workshop ? i.workshop.city : i.city));
    chosen.push(...[...products.filter(here), ...products.filter((i) => !here(i))].slice(0, PRODUCTS));
  }
  const count = { LANDMARK: 0, EXPERIENCE: 0, ARTISAN: 0, GUIDE: 0, PRODUCT: 0 };
  return new Map(chosen.map((item) => [`${PREFIX[item.kind]}${++count[item.kind]}`, item]));
}

/** Text from elsewhere, unable to forge a line, a column or a tag. */
export const oneLine = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();
const mad = (centimes: number) => `${centimes / 100} MAD`;

/** One line per entry: `key | kind | name | city | category | price | rating | description`. */
export function describe(list: Shortlist): string {
  return [...list].map(([key, i]) => {
    const facts = [key, i.kind, oneLine(i.name), oneLine(i.city), oneLine(i.category)];
    if (i.price !== null && !isPlace(i)) facts.push(mad(i.price));
    else if (i.price !== null) facts.push(i.price === 0 ? "free entry" : `${mad(i.price)} per person`);
    if (i.workshop) facts.push(`workshop with the artisan ${mad(i.workshop.price)} per person, ${i.workshop.minutes} minutes, ${i.workshop.people} people at most, in ${oneLine(i.workshop.city)}`);
    if (i.hourlyPrice !== null) facts.push(`private tour ${mad(i.hourlyPrice)} an hour for the group`);
    if (i.minutes !== null) facts.push(`${i.minutes} minutes`);
    if (i.rating && i.rating.count > 0) facts.push(`rated ${i.rating.average}/5 by ${i.rating.count}`);
    if (i.description) facts.push(cut(oneLine(i.description), 240));
    return facts.join(" | ");
  }).join("\n");
}

/** The keys mean nothing to a traveller: "Palais de la Bahia (L3)". */
export function withoutKeys(text: string): string {
  return text.replace(/\s?[([][LEAGTPFMCHDVO]\d{1,3}(?:\s?[,;/]\s?[LEAGTPFMCHDVO]\d{1,3})*[)\]]/g, "");
}

const AMOUNT = /(\d{1,3}(?:[  .,]\d{3})+|\d+(?:[.,]\d{1,2})?)\s*(?:MAD|DHS?|dirhams?|درهم)(?![\p{L}])/giu;
/** The travellers' own money: "45 euros", "€45", "$20". */
const NUMBER = String.raw`\d{1,3}(?:[  .,]\d{3})+|\d+(?:[.,]\d{1,2})?`;
const FOREIGN = new RegExp(`(?<![\\d.,])(${NUMBER})\\s*(?:€|\\$|£|(?:euros?|eur|dollars?|usd|pounds?|gbp|livres sterling|dólares|dollari|dollar|sterline|libras|يورو|دولار)(?!\\p{L}))|(?:€|\\$|£)\\s?(${NUMBER})`, "giu");
/** Dirhams for one euro, dollar or pound: wide, because the rate moves and the figure is rounded. */
const RATE = [8, 15] as const;

function amount(raw: string): number {
  const compact = raw.replace(/[  ]/g, "");
  return Number(/^\d{1,3}([.,]\d{3})+$/.test(compact) ? compact.replace(/[.,]/g, "") : compact.replace(",", "."));
}

/**
 * Removes each sentence that quotes a price, in dirhams or in the traveller's money, found neither in the entries shown nor in the
 * traveller's own words. A missing sentence is better than an invented price.
 */
export function withoutInventedPrices(text: string, list: Shortlist, said: string): string {
  const known = new Set<number>();
  for (const i of list.values()) {
    for (const p of [i.price, i.hourlyPrice, i.workshop?.price ?? null]) if (p !== null) known.add(p / 100);
  }
  // Their budget is often written "2000" or "2000 dh": every number they wrote is theirs.
  for (const m of said.matchAll(/\d{1,3}(?:[  .,]\d{3})+|\d+(?:[.,]\d{1,2})?/g)) known.add(amount(m[0]));
  return sentences(text).filter((sentence) => {
    const dirhams = [...sentence.matchAll(AMOUNT)].map((m) => amount(m[1]!));
    // "450 MAD, about 42 euros" converts a price we know; "the hammam costs 45 euros" makes one up.
    return dirhams.every((n) => known.has(n)) && [...sentence.matchAll(FOREIGN)].map((m) => amount(m[1] ?? m[2]!))
      .every((n) => known.has(n) || dirhams.some((d) => d / n >= RATE[0] && d / n <= RATE[1]));
  }).join("").trim();
}

/** Another guide is no answer: what we have is given, and what we do not have is said. */
export function withoutOtherGuides(text: string, said: string): string {
  const OTHERS = /google|trip ?advisor|booking\.com|airbnb|خرائط/iu;
  return OTHERS.test(said) ? text : sentences(text).filter((s) => !OTHERS.test(s)).join("").trim();
}

/** A model made in China lets a Chinese word slip into a sentence. "other" may be a traveller who writes in one of these scripts. */
export function withoutStrayScripts(text: string, language: Desire["language"]): string {
  return language === "other" ? text : text.replace(/\s*[\p{Script=Han}\p{Script=Hiragana}\p{Script=Katakana}\p{Script=Hangul}\p{Script=Cyrillic}]+/gu, "");
}

const CLOCK_TIME = /(?<!\d)(?:[01]?\d|2[0-3])\s?(?:h(?:\s?[0-5]\d)?(?![\p{L}\d])|:[0-5]\d(?!\d)|(?::[0-5]\d)?\s?[ap]\.?m\b)/giu;

/**
 * Removes each sentence with a clock time the traveller did not write: the platform knows no opening hours,
 * and the itinerary's times come from the optimiser, never from the model. "2 h" of walking goes too.
 */
export function withoutInventedTimes(text: string, said: string): string {
  // "10h", "10:00" and "10 am" are one time: a fact in French is told in every language.
  const compact = (s: string) => {
    const [, hour, minute] = /(\d+)\D*(\d+)?/.exec(s)!;
    return ((Number(hour) % 12) + (/p\.?\s?m/i.test(s) || (Number(hour) >= 12 && !/a\.?\s?m/i.test(s)) ? 12 : 0)) * 60 + Number(minute ?? 0);
  };
  const known = new Set([...said.matchAll(CLOCK_TIME)].map((m) => compact(m[0])));
  return sentences(text).filter((sentence) =>
    [...sentence.matchAll(CLOCK_TIME)].every((m) => known.has(compact(m[0])))).join("").trim();
}

const HOURS = /(\d+)(?:[.,]\d)?\s?(?:h(?!\p{L})|heures?|hours?|hrs?|horas?|stunden?|or[ae]|uur|ساعات|ساعة)(?!\p{L})/giu;
const ON_THE_ROAD = /rout|trajet|voitur|conduit|driv|road|\bcar\b|by bus|train|fahr|stra(?:ß|ss)e|auto|carret|coche|camino|strada|macchin|estrada|carro|viagem|rijden|\bweg\b|سيارة|طريق/iu;

/** "Meknès to Rabat, about 1 hour": a time on the road that was not read is a promise nobody can keep. There and back may be added up. */
export function withoutInventedRoads(text: string, quotable: string, shown: Iterable<Item>): string {
  const known = new Set<number>();
  for (const m of quotable.matchAll(HOURS)) {
    const [hours, half] = [Number(m[1]), /^[ .,]*(?:30|5)/.test(quotable.slice(m.index + m[0].length)) || /[.,]\d/.test(m[0])];
    for (const h of half ? [hours, hours + 1, 2 * hours + 1] : [hours, 2 * hours]) known.add(h);
  }
  for (const i of shown) for (const m of [i.minutes, i.workshop?.minutes]) if (m) known.add(Math.floor(m / 60)).add(Math.ceil(m / 60));
  return sentences(text).filter((s) => !ON_THE_ROAD.test(s) || [...s.matchAll(HOURS)].every((m) => known.has(Number(m[1])))).join("").trim();
}

/**
 * In the reply of a trip: the exact roads are listed below it, so "without a long road, except the last day (3 h 30)" must agree with
 * them. A sentence on a town that is not in the trip stays: it says why the town was left out.
 */
export function withoutWrongLegs(text: string, cities: string[]): string {
  const legs = new Set(cities.flatMap((to, i) => { const r = i > 0 ? road(cities[i - 1]!, to) : null; return r ? [Math.ceil(r.minutes / 30)] : []; }));
  const trip = new Set(cities.map(townKey));
  return sentences(text).filter((s) => !ON_THE_ROAD.test(s) || townsIn(s).some((t) => !trip.has(townKey(t)))
    || [...s.matchAll(HOURS)].every((m) => legs.has(2 * Number(m[1]) + (/^[ .,]*30/.test(s.slice(m.index + m[0].length)) || /[.,]5/.test(m[0]) ? 1 : 0)))).join("").trim();
}

const NIGHTS = /(?:\d+|(?<!\p{L})(?:une?|deux|trois|quatre|cinq|six|sept|one|two|three|four|five|seven|una|dos|tres|cuatro|cinco|eine|zwei|drei|vier|fünf|due|tre|quattro|cinque|uma|duas|três|quatro|een|twee|drie|vijf))\s+(?:nuits?|nights?|noches?|nächte|nacht|nachten|nott[ei]|noites?)(?!\p{L})/iu;

/** "Four nights: two in Chefchaouen, one in Fès": the days written below say where one sleeps, and the model's count did not agree with them. */
export function withoutNightCount(text: string, cities: string[]): string {
  const trip = new Set(cities.map(townKey));
  return sentences(text).filter((s) => !NIGHTS.test(s) || !townsIn(s).some((t) => trip.has(townKey(t)))).join("").trim();
}

/** The entries the answer really relies on, in order, each once. */
export function usedItems(quest: Quest, list: Shortlist): Item[] {
  const keys = [...quest.used, ...(quest.itinerary?.days.flatMap((d) => d.stops.map((s) => s.key ?? "")) ?? [])];
  return [...new Set(keys)].flatMap((k) => list.get(k) ?? []);
}

/** The products the answer speaks of, whether the model listed their key or not. */
export function toldProducts(used: string[], reply: string, list: Shortlist): Item[] {
  const said = nameKey(reply);
  return [...list].filter(([key, i]) => !isPlace(i) && (used.includes(key) || (nameKey(i.name).length > 3 && said.includes(nameKey(i.name)))))
    .map(([, i]) => i).slice(0, LIMITS.products);
}
