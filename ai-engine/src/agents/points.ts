import { type AssistantResponse, type Itinerary, LIMITS, type Point } from "../contract.ts";
import { type Item, isPlace } from "../knowledge/catalog.ts";
import { MAX_LISTED, type MapPlace } from "../knowledge/map.ts";

const pointOf = (i: Item, day: number | null): Point[] => (i.position && isPlace(i)
  ? [{ kind: i.kind, refId: i.id, name: i.name, city: i.city, latitude: i.position.lat, longitude: i.position.lng, day, verified: true }] : []);

/**
 * The points of an answer for the site's map: a trip's stops in the order they are followed, each with its day, otherwise the places the
 * reply speaks of. What has no position is left out, never placed by guess: a guide or an artisan
 * who shows no point, and every experience, which only has a city today.
 */
export function pointsOf(itinerary: Itinerary | null, used: Item[], told: MapPlace[], items: Item[]): Pick<AssistantResponse, "places"> {
  const byId = new Map(items.map((i) => [`${i.kind} ${i.id}`, i]));
  const stops = itinerary?.days.flatMap((day, n) => day.stops.flatMap((s) => {
    const item = byId.get(`${s.kind} ${s.refId}`);
    return item ? pointOf(item, n + 1) : [];
  }));
  // A product stands where its artisan receives.
  const where = [...new Set(used.flatMap((i) => (isPlace(i) ? i : byId.get(`ARTISAN ${i.madeBy}`) ?? [])))];
  const places = [...(stops ?? where.flatMap((i) => pointOf(i, null))), ...told.slice(0, MAX_LISTED).map((p): Point =>
    ({ kind: "MAP", name: p.name, city: p.city, latitude: p.lat, longitude: p.lng, day: null, verified: false }))];
  return places.length > 0 ? { places: places.slice(0, LIMITS.places) } : {};
}
