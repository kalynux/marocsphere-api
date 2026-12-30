import { z } from "zod";
import type { LinkedKind } from "../contract.ts";
import { nameKey, townKey } from "../text.ts";
import { metres } from "./map.ts";

/** Something real of the platform: what an itinerary may point at, or a product on sale. Prices are in centimes of MAD. */
export interface Item {
  kind: LinkedKind | "PRODUCT";
  id: string;
  name: string;
  city: string;
  category: string;
  description: string | null;
  /** Per person for a landmark's entry fee or an experience; the piece itself for a product. */
  price: number | null;
  /** A guide's private tour, per hour, for the whole group. */
  hourlyPrice: number | null;
  minutes: number | null;
  position: { lat: number; lng: number } | null;
  rating: { average: number; count: number } | null;
  /** A product's artisan. */
  madeBy?: string;
  /** The id of the cooperative it comes from, when that one has a page. */
  cooperative?: string;
  /** Made with the artisan, by the traveller: per person. A product may be sold, made in a workshop, or both. */
  workshop?: { price: number; minutes: number; people: number; city: string };
}
/** Somewhere to go: a product is bought, never visited. */
export type Place = Item & { kind: LinkedKind };
export const isPlace = (i: Item): i is Place => i.kind !== "PRODUCT";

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
  /** Only when the person agreed to show it; absent from an older API. */
  visitPoint: z.object({ latitude: z.number(), longitude: z.number() }).nullish(),
});
/** A code ("MUSICAL_INSTRUMENTS") told as words. */
const words = (code: string): string => code.toLowerCase().replaceAll("_", " ");
const Artisan = Person.extend({ craftCategory: z.string(), cooperative: z.object({ id: z.string().optional(), name: z.string(), hasPage: z.boolean().optional() }).nullish() });
const Guide = Person.extend({
  specialties: z.array(z.string()),
  privateTour: z.object({ pricePerHour: z.number() }).nullish(),
});
const Product = z.object({
  id: z.string(), name: z.string(), category: z.string(),
  /** Null when the artisan only offers a workshop around it. */
  sale: z.object({ price: z.number(), inStock: z.boolean() }).nullish(),
  workshop: z.object({ pricePerPerson: z.number(), durationMinutes: z.number(), maxParticipants: z.number(), city: text }).nullish(),
  sustainabilityBadge: text,
  artisan: z.object({ id: z.string(), firstName: text, lastName: text, city: text, cooperativeName: text }),
});
const Page = z.object({ data: z.array(z.unknown()), meta: z.object({ pages: z.number() }) });

const PAGE_SIZE = 100;
/** 1 000 entries a list: far above today's catalogue, and well under the API's 300 calls a minute. */
const MAX_PAGES = 10;
const CALL_TIMEOUT_MS = 8_000;
/** How old a copy may be used when the API does not answer. */
const MAX_STALE_MS = 60 * 60_000;

/** A partner's point further than this from every place of their own city is a slip of the hand. */
const OWN_CITY_KM = 60;

/** A pin dropped in another city would send travellers there: the workshop stays in the trip, without a point. */
function misplaced(person: Item, landmarks: Item[]): boolean {
  const town = landmarks.filter((l) => townKey(l.city) === townKey(person.city));
  return person.position !== null && town.length > 0
    && town.every((l) => metres(l.position!, person.position!) > OWN_CITY_KM * 1000);
}

/**
 * The verified knowledge: only what the platform's public API lists (certified guides, enabled artisans,
 * published experiences and products, landmarks). Read whole, then kept for a few minutes.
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
      position: p.visitPoint ? { lat: p.visitPoint.latitude, lng: p.visitPoint.longitude } : null,
      rating: { average: p.ratingAverage, count: p.ratingCount },
    });
    const [landmarks, experiences, artisans, guides, products] = await Promise.all([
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
        ...person(a), kind: "ARTISAN", category: words(a.craftCategory), hourlyPrice: null,
        description: [a.cooperative && `member of the cooperative ${a.cooperative.name}`, a.bio].filter(Boolean).join(". ") || null,
        ...(a.cooperative?.hasPage && a.cooperative.id ? { cooperative: a.cooperative.id } : {}),
      })),
      this.list("guides", Guide, (g): Item => ({
        ...person(g), kind: "GUIDE", category: g.specialties.join(", "), description: g.bio,
        hourlyPrice: g.privateTour?.pricePerHour ?? null,
      })),
      // What can be neither bought today nor made in a workshop is not proposed.
      this.list("products", Product, (p): Item | null => (p.sale?.inStock || p.workshop ? {
        kind: "PRODUCT", id: p.id, name: p.name, city: p.artisan.city ?? "", category: p.category,
        description: `made by ${[p.artisan.firstName, p.artisan.lastName].filter(Boolean).join(" ")}`
          + (p.artisan.cooperativeName ? `, of the cooperative ${p.artisan.cooperativeName}` : "")
          + (p.sustainabilityBadge && p.sustainabilityBadge !== "NONE" ? `; sustainability level ${words(p.sustainabilityBadge)}, from what the artisan declares` : ""),
        price: p.sale?.inStock ? p.sale.price : null, hourlyPrice: null, minutes: null, position: null, rating: null, madeBy: p.artisan.id,
        ...(p.workshop ? { workshop: { price: p.workshop.pricePerPerson, minutes: p.workshop.durationMinutes, people: p.workshop.maxParticipants, city: p.workshop.city ?? p.artisan.city ?? "" } } : {}),
      } : null)),
    ]);
    const people = [...artisans, ...guides].map((i) => (misplaced(i, landmarks) ? { ...i, position: null } : i));
    // A product is shown with the cooperative of who made it.
    const cooperatives = new Map(artisans.map((a) => [a.id, a.cooperative]));
    for (const p of products) {
      const cooperative = cooperatives.get(p.madeBy ?? "");
      if (cooperative) p.cooperative = cooperative;
    }
    this.items = [...landmarks, ...experiences, ...people, ...products].filter((i) => i.name && nameKey(i.city));
    this.readAt = Date.now();
    return this.items;
  }

  private async list<T>(path: string, schema: z.ZodType<T>, toItem: (entry: T) => Item | null): Promise<Item[]> {
    const items: Item[] = [];
    for (let page = 1, pages = 1; page <= pages; page++) {
      const res = await fetch(`${this.baseUrl}/api/public/${path}?limit=${PAGE_SIZE}&page=${page}`, {
        headers: { accept: "application/json" },
        signal: AbortSignal.timeout(CALL_TIMEOUT_MS),
      });
      if (!res.ok) throw new Error(`The API answered ${res.status} for ${path}`);
      const body = Page.parse(await res.json());
      for (const entry of body.data) {
        const item = toItem(schema.parse(entry));
        if (item) items.push(item);
      }
      if (body.meta.pages > MAX_PAGES && page === 1) {
        console.warn(`Only the first ${MAX_PAGES * PAGE_SIZE} ${path} are read, of ${body.meta.pages} pages`);
      }
      pages = Math.min(body.meta.pages, MAX_PAGES);
    }
    return items;
  }
}
