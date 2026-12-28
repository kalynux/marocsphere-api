import { z } from "zod";
import type { LinkedKind } from "../contract.ts";
import { nameKey } from "../text.ts";

/** Something real of the platform an itinerary may point at. Prices are in centimes of MAD. */
export interface Item {
  kind: LinkedKind;
  id: string;
  name: string;
  city: string;
  category: string;
  description: string | null;
  /** Per person: a landmark's entry fee, an experience's price. */
  price: number | null;
  /** A guide's private tour, per hour, for the whole group. */
  hourlyPrice: number | null;
  minutes: number | null;
  position: { lat: number; lng: number } | null;
  rating: { average: number; count: number } | null;
}

const text = z.string().nullish().transform((v) => v ?? null);
const Landmark = z.object({
  id: z.string(), name: z.string(), zone: z.string(), category: z.string(), description: text,
  entryFee: z.number(), latitude: z.number(), longitude: z.number(),
});
const Experience = z.object({
  id: z.string(), title: z.string(), city: z.string(), category: z.string(),
  pricePerPerson: z.number(), durationMinutes: z.number(),
  guide: z.object({ ratingAverage: z.number(), ratingCount: z.number() }),
});
const Person = z.object({
  id: z.string(), firstName: text, lastName: text, city: text, bio: text,
  ratingAverage: z.number(), ratingCount: z.number(),
});
const Artisan = Person.extend({ craftCategory: z.string() });
const Guide = Person.extend({
  specialties: z.array(z.string()),
  privateTour: z.object({ pricePerHour: z.number() }).nullish(),
});
const Page = z.object({ data: z.array(z.unknown()), meta: z.object({ pages: z.number() }) });

const PAGE_SIZE = 100;
/** 1 000 entries a list: far above today's catalogue, and well under the API's 300 calls a minute. */
const MAX_PAGES = 10;
const CALL_TIMEOUT_MS = 8_000;
/** How old a copy may be used when the API does not answer. */
const MAX_STALE_MS = 60 * 60_000;

/**
 * The verified knowledge: only what the platform's public API lists (certified guides, enabled artisans,
 * published experiences, landmarks). Read whole, then kept for a few minutes.
 */
export class Catalog {
  private items: Item[] | null = null;
  private readAt = 0;
  private reading: Promise<Item[]> | null = null;
  private readonly baseUrl: string;
  private readonly ttlMs: number;

  constructor(baseUrl: string, ttlMs: number) {
    this.baseUrl = baseUrl;
    this.ttlMs = ttlMs;
  }

  async all(): Promise<Item[]> {
    if (this.items && Date.now() - this.readAt < this.ttlMs) return this.items;
    this.reading ??= this.read().finally(() => { this.reading = null; });
    try {
      return await this.reading;
    } catch (error) {
      if (this.items && Date.now() - this.readAt < MAX_STALE_MS) {
        console.warn("Catalogue not refreshed, the last copy is used:", String(error));
        return this.items;
      }
      throw error;
    }
  }

  private async read(): Promise<Item[]> {
    const person = (p: z.infer<typeof Person>) => ({
      id: p.id,
      name: [p.firstName, p.lastName].filter(Boolean).join(" "),
      city: p.city ?? "",
      price: null,
      minutes: null,
      position: null,
      rating: { average: p.ratingAverage, count: p.ratingCount },
    });
    const [landmarks, experiences, artisans, guides] = await Promise.all([
      this.list("landmarks", Landmark, (l): Item => ({
        kind: "LANDMARK", id: l.id, name: l.name, city: l.zone, category: l.category, description: l.description,
        price: l.entryFee, hourlyPrice: null, minutes: null,
        position: { lat: l.latitude, lng: l.longitude }, rating: null,
      })),
      this.list("experiences", Experience, (e): Item => ({
        kind: "EXPERIENCE", id: e.id, name: e.title, city: e.city, category: e.category, description: null,
        price: e.pricePerPerson, hourlyPrice: null, minutes: e.durationMinutes, position: null,
        rating: { average: e.guide.ratingAverage, count: e.guide.ratingCount },
      })),
      this.list("artisans", Artisan, (a): Item => ({
        ...person(a), kind: "ARTISAN", category: a.craftCategory, description: a.bio, hourlyPrice: null,
      })),
      this.list("guides", Guide, (g): Item => ({
        ...person(g), kind: "GUIDE", category: g.specialties.join(", "), description: g.bio,
        hourlyPrice: g.privateTour?.pricePerHour ?? null,
      })),
    ]);
    this.items = [...landmarks, ...experiences, ...artisans, ...guides].filter((i) => i.name && nameKey(i.city));
    this.readAt = Date.now();
    return this.items;
  }

  private async list<T>(path: string, schema: z.ZodType<T>, toItem: (entry: T) => Item): Promise<Item[]> {
    const items: Item[] = [];
    for (let page = 1, pages = 1; page <= pages; page++) {
      const res = await fetch(`${this.baseUrl}/api/public/${path}?limit=${PAGE_SIZE}&page=${page}`, {
        headers: { accept: "application/json" },
        signal: AbortSignal.timeout(CALL_TIMEOUT_MS),
      });
      if (!res.ok) throw new Error(`The API answered ${res.status} for ${path}`);
      const body = Page.parse(await res.json());
      for (const entry of body.data) items.push(toItem(schema.parse(entry)));
      if (body.meta.pages > MAX_PAGES && page === 1) {
        console.warn(`Only the first ${MAX_PAGES * PAGE_SIZE} ${path} are read, of ${body.meta.pages} pages`);
      }
      pages = Math.min(body.meta.pages, MAX_PAGES);
    }
    return items;
  }
}
