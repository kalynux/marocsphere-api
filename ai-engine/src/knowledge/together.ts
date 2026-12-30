import { z } from "zod";
import type { Desire } from "../brain/brain.ts";
import { nameKey, townKey } from "../text.ts";

/**
 * What travellers do together on MarocSphere, and the passport of an object (D-217). Read from the public API for each question that
 * needs it: places are taken every hour, so the copy is a minute old at most and an answer that names a departure is never kept.
 */
const text = z.string().nullish().transform((v) => v ?? null);
const DepartureView = z.object({
  id: z.string(), title: z.string(), city: z.string(), startDate: z.string(), startTime: z.string(), endDate: z.string(), decideBy: z.string(),
  status: z.string(), joinable: z.boolean(), minPeople: z.number(), maxPeople: z.number(), peopleCount: z.number(), pricePerPerson: z.number(),
  included: z.array(z.string()), languages: z.array(z.string()), host: z.object({ name: text }), seller: z.object({ name: z.string() }).nullish(),
});
export type Departure = z.infer<typeof DepartureView>;
const TripView = z.object({
  id: z.string(), title: z.string(), city: z.string(), startDate: z.string(), endDate: z.string(), places: z.number(), memberCount: z.number(), languages: z.array(z.string()),
});
export type TravelGroup = z.infer<typeof TripView>;
const PassportView = z.object({
  number: z.number(), name: z.string(), uniquePiece: z.boolean(), words: text,
  facts: z.array(z.object({ kind: z.string(), value: z.string(), declaredOn: z.string(), verifiedOn: text })),
});
export type ObjectPassport = z.infer<typeof PassportView>;

const TTL_MS = 60_000;
const CALL_TIMEOUT_MS = 4_000;
const LISTED = 50;

export interface Together {
  departures(): Promise<Departure[]>;
  travelGroups(): Promise<TravelGroup[]>;
  /** Null when no such passport is on the site. */
  passport(number: number): Promise<ObjectPassport | null>;
}

/** A list that cannot be read is empty: the answer must not fail for it. */
export class PublicTogether implements Together {
  private readonly baseUrl: string;
  private readonly known = new Map<string, { data: unknown; at: number }>();

  constructor(baseUrl: string) {
    this.baseUrl = baseUrl;
  }

  async departures(): Promise<Departure[]> {
    return (await this.read(`departures?limit=${LISTED}`, z.array(DepartureView)) ?? []).filter((d) => d.joinable);
  }

  async travelGroups(): Promise<TravelGroup[]> {
    return (await this.read(`community/trips?limit=${LISTED}`, z.array(TripView)) ?? []).filter((t) => t.memberCount < t.places);
  }

  passport(number: number): Promise<ObjectPassport | null> {
    return this.read(`passports/${number}`, PassportView);
  }

  private async read<T>(path: string, schema: z.ZodType<T>): Promise<T | null> {
    const kept = this.known.get(path);
    if (kept && Date.now() - kept.at < TTL_MS) return kept.data as T | null;
    try {
      const res = await fetch(`${this.baseUrl}/api/public/${path}`, { headers: { accept: "application/json" }, signal: AbortSignal.timeout(CALL_TIMEOUT_MS) });
      if (!res.ok && res.status !== 404) throw new Error(`The API answered ${res.status}`);
      const data = res.ok ? z.object({ data: schema }).parse(await res.json()).data as T : null;
      // The numbers of passports are the traveller's to choose: they must not fill the memory.
      if (this.known.size > 200) this.known.clear();
      this.known.set(path, { data, at: Date.now() });
      return data;
    } catch (error) {
      console.warn(`${path.split("?")[0]} is not read:`, String(error));
      return null;
    }
  }
}

const ASKED = 5;
/** Nobody asked for one: said in passing, never a list. */
const IN_PASSING = 2;
const day = (date: string, plus: number): string => new Date(Date.parse(date) + plus * 86_400_000).toISOString().slice(0, 10);

/** Those of their towns and dates. Asked for and none there: the others, each with its town, so that Fatima says it frankly. */
export function fitting<T extends { city: string; startDate: string; endDate: string }>(all: T[], desire: Desire, asked: boolean): T[] {
  if (!asked && (desire.cities.length === 0 || (desire.intent !== "itinerary" && desire.intent !== "recommendation"))) return [];
  const towns = desire.cities.map(townKey);
  const there = all.filter((d) => towns.length === 0 || towns.includes(townKey(d.city)));
  const from = desire.startDate;
  const to = from ? day(from, Math.max((desire.days ?? 1) - 1, 0)) : null;
  const then = from && to ? there.filter((d) => d.startDate <= to && d.endDate >= from) : there;
  if (!asked) return then.slice(0, IN_PASSING);
  return (then.length > 0 ? then : there.length > 0 ? there : all).slice(0, ASKED);
}

export const keyed = <T>(letter: string, list: T[]): Map<string, T> => new Map(list.map((v, i) => [`${letter}${i + 1}`, v]));
const clean = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();
const when = (d: { startDate: string; endDate: string }) => (d.startDate === d.endDate ? `on ${d.startDate}` : `from ${d.startDate} to ${d.endDate}`);

/** `key | DEPARTURE | …`. What is missing before it leaves is said: an open one may be cancelled. */
export function describeDepartures(departures: Map<string, Departure>): string {
  return [...departures].map(([key, d]) => {
    const missing = Math.max(d.minPeople - d.peopleCount, 0);
    const state = d.status === "CONFIRMED" ? "guaranteed: it leaves" : `not guaranteed yet: ${missing} more people needed before ${d.decideBy}, or it is cancelled`;
    return [key, "DEPARTURE", clean(d.title), clean(d.city), `${when(d)}, at ${d.startTime}`, `${d.pricePerPerson / 100} MAD per person, paid on the spot that day${d.seller ? ` to the agency ${clean(d.seller.name)}` : ""}`,
      state, `${d.maxPeople - d.peopleCount} places left`, `included: ${d.included.map(clean).join("; ")}`, `languages: ${d.languages.join(", ")}`, d.host.name ? `with ${clean(d.host.name)}` : ""].filter(Boolean).join(" | ");
  }).join("\n");
}

/** Never who is in it. */
export const describeTravelGroups = (groups: Map<string, TravelGroup>): string =>
  [...groups].map(([key, g]) => [key, "TRAVEL GROUP", clean(g.title), clean(g.city), when(g), `${g.places - g.memberCount} places left`, ...(g.languages.length > 0 ? [`languages: ${g.languages.join(", ")}`] : [])].join(" | ")).join("\n");

/** The number printed under an object's code. "Passport" alone is the traveller's own papers. */
export function passportAsked(message: string): number | null {
  const found = /(?:passe?ports?|pasaporte|reisepass|passaport[eo]|paspoort|جواز)[^\d\n]{0,40}?(?:n[°ºo.]{1,2}|num[eé]ro|number|n[uú]mero|nummer|رقم|#|objet|object|marocsphere)[^\d\n]{0,15}(\d{1,9})(?!\d)/iu.exec(message)
    ?? /\/passport\/(\d{1,9})(?!\d)/i.exec(message);
  return found ? Number(found[1]) : null;
}

const FACTS: Record<string, string> = { MAKER: "made by", PLACE: "made in", MATERIAL: "material", TECHNIQUE: "technique", WORK_TIME: "working time" };

/** Each fact with who stands behind it: a declared one must never be told as a verified one. */
export function describePassport(p: ObjectPassport | null): string {
  if (!p) return "";
  const facts = p.facts.map((f) => `${FACTS[f.kind] ?? f.kind.toLowerCase()}: ${clean(f.value)} (${f.verifiedOn ? `verified by the team on ${f.verifiedOn}` : `declared by the artisan on ${f.declaredOn}, not verified`})`);
  return [`O1 | PASSPORT number ${p.number} of the object`, clean(p.name), ...(p.uniquePiece ? ["the only one of its kind"] : []), ...facts, ...(p.words ? [`the artisan's words: ${clean(p.words)}`] : [])].join(" | ");
}

/** Those the reply speaks of, whether the model listed their key or not. */
export function told<T extends { title: string }>(shown: Map<string, T>, used: string[], reply: string): T[] {
  const said = nameKey(reply);
  return [...shown].filter(([key, d]) => used.includes(key) || (nameKey(d.title).length > 5 && said.includes(nameKey(d.title)))).map(([, d]) => d);
}
