import { z } from "zod";

/** The draft of an earlier answer, as the API kept it. */
const LastItinerary = z.object({
  title: z.string(),
  startDate: z.string().nullish(),
  notes: z.string().nullish(),
  days: z.array(z.object({
    city: z.string().nullish(),
    note: z.string().nullish(),
    stops: z.array(z.object({
      kind: z.enum(["LANDMARK", "EXPERIENCE", "ARTISAN", "GUIDE", "NOTE"]),
      refId: z.string().nullish(),
      title: z.string().nullish(),
      time: z.string().nullish(),
      note: z.string().nullish(),
    })).nullish(),
  })).nullish(),
});

/** The assistant webhook, as `docs/n8n/N8N-CONTRACT.md` defines it. Change it with that page. */
export const AssistantRequest = z.object({
  requestId: z.string(),
  conversationId: z.string(),
  clientId: z.string(),
  message: z.string().trim().min(1),
  history: z
    .array(z.object({ role: z.enum(["user", "assistant"]), content: z.string(), at: z.string().nullish() }))
    .default([]),
  /** The last trip drafted in the conversation; an API without this field sends none. */
  lastItinerary: LastItinerary.nullish(),
});
export type LastItinerary = z.infer<typeof LastItinerary>;
export type AssistantRequest = z.infer<typeof AssistantRequest>;

export const LIMITS = {
  days: 30, stopsPerDay: 20, title: 120, notes: 2000, city: 80, note: 1000, stopTitle: 150, sources: 20, places: 60, products: 6, links: 8,
} as const;

export type LinkedKind = "LANDMARK" | "EXPERIENCE" | "ARTISAN" | "GUIDE";

export interface Stop {
  kind: LinkedKind | "NOTE";
  /** The real id of the target; absent on a NOTE. */
  refId?: string;
  /** A NOTE's text; the API reads a linked stop's name itself. */
  title?: string;
  time?: string;
  note?: string;
}
export interface Day {
  city: string | null;
  note: string | null;
  stops: Stop[];
}
export interface Itinerary {
  title: string;
  startDate: string | null;
  notes: string | null;
  days: Day[];
}
/** Where a place the answer speaks of stands, for the site's map. */
export interface Point {
  /** MAP: a place of OpenStreetMap or Overture Maps, which has no `refId` and that nobody verified. */
  kind: LinkedKind | "MAP";
  refId?: string;
  name: string;
  city: string;
  latitude: number;
  longitude: number;
  /** The day of the itinerary, from 1; the points of a day come in the order they are followed. */
  day: number | null;
  verified: boolean;
}
/** An interest group of the community, in the three languages of the site. */
export interface GroupItem {
  id: string;
  name: { fr: string; en: string; ar: string };
  description: { fr: string; en: string; ar: string };
}
/** What the site opens from the reply: a page of the platform, by its id. A PAGE's `refId` is its code ("BOOKINGS"), a PASSPORT's its number. */
export interface Link {
  kind: LinkedKind | "COOPERATIVE" | "GROUP" | "DEPARTURE" | "TRAVEL_GROUP" | "PASSPORT" | "PAGE";
  refId: string;
}
export interface AssistantResponse {
  reply: string;
  sources: string[];
  intent: string;
  itinerary?: Itinerary;
  places?: Point[];
  /** Ids of the products the answer proposes; the API shows each as it is now. */
  products?: string[];
  /** What can be opened, booked or joined from the answer; the API names each as it is now. */
  links?: Link[];
}
