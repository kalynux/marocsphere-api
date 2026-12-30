import type { Brain, Desire, Quest } from "../src/brain/brain.ts";
import type { Item } from "../src/knowledge/catalog.ts";

export const item = (n: number, extra: Partial<Item> = {}): Item => ({
  kind: "LANDMARK", id: `id-${n}`, name: `Lieu ${n}`, city: "Marrakech", category: "PALACE", description: null,
  price: 10_000, hourlyPrice: null, minutes: null, position: null, rating: null, ...extra,
});
export const desire = (extra: Partial<Desire> = {}): Desire => ({
  restated: "", intent: "itinerary", changesTrip: false, language: "fr", cities: ["Marrakech"], openToOtherCities: false, days: 1, startDate: null,
  pace: "normal", topics: [], needs: [], practical: [], pages: [], danger: "none", underlying: null, ...extra,
});
export type Trip = NonNullable<Quest["itinerary"]>;
export const visit = (key: string) => ({ key, title: null, moment: "morning" as const, note: null });
export const trip = (extra: Partial<Trip> = {}): Trip => ({
  title: "Voyage", notes: null, days: [{ city: "Marrakech", note: null, stops: [visit("L1")] }], ...extra,
});
export const quest = (extra: Partial<Quest> = {}): Quest =>
  ({ reply: "Voici.", used: [], names: [], itinerary: null, ...extra });
/** A model that answers exactly this. */
export const says = (q: Quest, d: Desire = desire()): Brain =>
  ({ name: "says", readDesire: async () => d, traceQuest: async () => q });
