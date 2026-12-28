import type { Desire } from "../brain/brain.ts";
import type { LastItinerary } from "../contract.ts";
import { oneLine, type Shortlist } from "./authentic.ts";

const momentOf = (time: string | null | undefined) =>
  !time ? "any" : time < "12:30" ? "morning" : time < "14:30" ? "midday" : time < "18:30" ? "afternoon" : "evening";

/** "Change day 2" names neither the cities nor the date: they stay those of the trip. */
export function continued(desire: Desire, last: LastItinerary | null): Desire {
  if (!last || !desire.changesTrip) return desire;
  const cities = (last.days ?? []).flatMap((d) => d.city ?? []);
  return {
    ...desire,
    cities: [...new Set([...desire.cities, ...cities])],
    days: desire.days ?? last.days?.length ?? null,
    startDate: desire.startDate ?? last.startDate ?? null,
  };
}

export const placesOf = (last: LastItinerary | null): Set<string> =>
  new Set((last?.days ?? []).flatMap((d) => (d.stops ?? []).flatMap((s) => s.refId ?? [])));

/** The trip as the model may write it again: catalogue keys and moments. A place that has left the catalogue is left out. */
export function describeTrip(last: LastItinerary | null, list: Shortlist): string {
  if (!last) return "";
  const keys = new Map([...list].map(([key, item]) => [item.id, key]));
  const line = (...parts: (string | null | undefined)[]) => parts.flatMap((p) => (p ? oneLine(p) : [])).join(" | ");
  return [
    line(last.title, last.notes),
    ...(last.days ?? []).flatMap((day, i) => [
      line(`Day ${i + 1}`, day.city, day.note),
      ...(day.stops ?? []).flatMap((s) => {
        const what = s.refId ? keys.get(s.refId) : s.title && `free moment: ${s.title}`;
        return what ? [`- ${line(what, momentOf(s.time), s.note)}`] : [];
      }),
    ]),
  ].join("\n");
}
