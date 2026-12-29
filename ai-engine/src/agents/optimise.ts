import { type Desire, MOMENTS, type Quest } from "../brain/brain.ts";
import { type Itinerary, LIMITS, type Stop } from "../contract.ts";
import { type Item, isPlace, type Place } from "../knowledge/catalog.ts";
import { blankToNull, cut } from "../text.ts";
import type { Shortlist } from "./authentic.ts";

type QuestStop = NonNullable<Quest["itinerary"]>["days"][number]["stops"][number];
interface Planned { stop: QuestStop; item: Place | null }
type Position = NonNullable<Item["position"]>;

const PACE = {
  slow: { start: 10 * 60, stops: 4, pause: 30 },
  normal: { start: 9 * 60 + 30, stops: 6, pause: 15 },
  full: { start: 8 * 60 + 30, stops: 8, pause: 5 },
} as const;
/** No stop of a moment starts before this. */
const MOMENT_START = { morning: 0, midday: 12 * 60 + 30, afternoon: 14 * 60 + 30, evening: 18 * 60 + 30 } as const;
const LAST_START = 21 * 60 + 30;
/** Further than this from the stop before, a place does not belong to the same day. */
const SAME_DAY_KM = 150;

const VISIT_MINUTES: Record<string, number> = {
  MUSEUM: 90, PALACE: 75, MEDINA: 120, SOUK: 90, ARCHAEOLOGICAL_SITE: 120, NATURAL_SITE: 120, BEACH: 120,
  GARDEN: 60, KASBAH: 75, SQUARE: 45,
};

export function kilometres(a: Position, b: Position): number {
  const rad = Math.PI / 180;
  const h = Math.sin(((b.lat - a.lat) * rad) / 2) ** 2
    + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(((b.lng - a.lng) * rad) / 2) ** 2;
  return 12_742 * Math.asin(Math.sqrt(h));
}

/** Estimate: on foot up to 2.5 km with a third added for the lanes, else by road. */
export function travelMinutes(km: number): number {
  return Math.ceil(km <= 2.5 ? (km * 1.33 * 60) / 4 : 10 + (km * 1.3 * 60) / (km > 30 ? 65 : 25));
}

function minutesAt({ item }: Planned): number {
  if (!item) return 60;
  return item.minutes ?? (item.kind === "GUIDE" ? 120 : VISIT_MINUTES[item.category] ?? 60);
}

/** Within each moment, the nearest place next. Stops without a position keep their rank. */
function nearestFirst(stops: Planned[]): Planned[] {
  const out: Planned[] = [];
  let here: Position | null = null;
  for (const moment of MOMENTS) {
    const group = stops.filter((s) => s.stop.moment === moment);
    const placed = group.filter((s) => s.item?.position);
    for (const next of group) {
      let chosen = next;
      if (next.item?.position) {
        const from: Position | null = here;
        const best = from === null ? 0 : placed.reduce((b, p, i) =>
          kilometres(from, p.item!.position!) < kilometres(from, placed[b]!.item!.position!) ? i : b, 0);
        chosen = placed.splice(best, 1)[0]!;
        here = chosen.item!.position;
      }
      out.push(chosen);
    }
  }
  return out;
}

/** Too many stops for the pace: free moments go first, then the last places. */
function trimmed(stops: Planned[], max: number): Planned[] {
  const out = [...stops];
  while (out.length > max) {
    const free = out.findLastIndex((s) => !s.item);
    out.splice(free >= 0 ? free : out.length - 1, 1);
  }
  return out;
}

const clock = (minutes: number) =>
  `${String(Math.floor(minutes / 60)).padStart(2, "0")}:${String(minutes % 60).padStart(2, "0")}`;

/** A real calendar date, today or later. */
export function validDate(date: string | null, today: string): string | null {
  if (!date || !/^\d{4}-\d{2}-\d{2}$/.test(date) || date < today) return null;
  const parsed = new Date(`${date}T00:00:00Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().startsWith(date) ? date : null;
}

/** A place the model put on a day where the trip does not have it: the reply may still promise it. `keptOn`: the day it is on, or null. */
export interface Unplaced { item: Item; keptOn: number | null }

/**
 * A3, optimise (R5 reversed): the model chooses what belongs to a day, this code makes the day feasible.
 * Every place once and real, near ones together, times with visits, ways and pauses, nothing too far or too late.
 */
export function optimise(quest: Quest, list: Shortlist, desire: Desire, today: string,
    checkedText: (text: string) => string): { itinerary: Itinerary; items: Item[]; unplaced: Unplaced[] } | null {
  if (!quest.itinerary) return null;
  const prose = (text: string | null, max: number) => {
    const t = blankToNull(text && checkedText(text));
    return t && cut(t, max);
  };
  const pace = PACE[desire.pace];
  const seen = new Set<string>();
  const items: Item[] = [];
  const keptOn = new Map<string, number>();
  const wanted: { item: Item; day: number }[] = [];
  const days = quest.itinerary.days.slice(0, LIMITS.days).map((day, index) => {
    const planned: Planned[] = [];
    for (const stop of day.stops) {
      if (stop.key === null) {
        const title = prose(stop.title, LIMITS.stopTitle);
        if (title) planned.push({ stop: { ...stop, title }, item: null });
        continue;
      }
      const item = list.get(stop.key);
      if (!item || !isPlace(item)) continue;
      wanted.push({ item, day: index + 1 });
      if (seen.has(item.id)) continue;
      seen.add(item.id);
      planned.push({ stop, item });
    }
    const stops: Stop[] = [];
    let free = pace.start;
    let here: Position | null = null;
    for (const p of nearestFirst(trimmed(planned, pace.stops))) {
      const position = p.item?.position ?? null;
      const km: number = here && position ? kilometres(here, position) : 0;
      // On the quarter: a computed 10:07 would look more exact than it is.
      const at = Math.ceil(Math.max(free + travelMinutes(km), MOMENT_START[p.stop.moment]) / 15) * 15;
      if (km > SAME_DAY_KM || at > LAST_START) continue;
      const note = prose(p.stop.note, LIMITS.note);
      stops.push({
        kind: p.item?.kind ?? "NOTE",
        ...(p.item ? { refId: p.item.id, title: p.item.name.slice(0, LIMITS.stopTitle) } : { title: p.stop.title! }),
        time: clock(at),
        ...(note ? { note } : {}),
      });
      if (p.item) {
        items.push(p.item);
        keptOn.set(p.item.id, index + 1);
      }
      here = position ?? here;
      free = at + minutesAt(p) + pace.pause;
    }
    return { city: prose(day.city, LIMITS.city), note: prose(day.note, LIMITS.note), stops };
  });
  if (days.every((d) => d.stops.length === 0)) return null;
  const unplaced = new Map(wanted.filter((w) => keptOn.get(w.item.id) !== w.day)
    .map((w) => [w.item.id, { item: w.item, keptOn: keptOn.get(w.item.id) ?? null }]));
  return {
    itinerary: {
      title: prose(quest.itinerary.title, LIMITS.title) ?? "Maroc",
      startDate: validDate(desire.startDate, today),
      notes: prose(quest.itinerary.notes, LIMITS.notes),
      days,
    },
    items,
    unplaced: [...unplaced.values()],
  };
}
