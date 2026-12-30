import { type AssistantResponse, type GroupItem, LIMITS, type Link } from "../contract.ts";
import { type Item, isPlace } from "../knowledge/catalog.ts";
import type { Page } from "../knowledge/platform.ts";

const MAX_PLACES = 5;
const MAX_COOPERATIVES = 2;

/**
 * What the site opens from the answer (D-210): the pages asked for, the groups, then the entries it speaks of. Of a trip, only what is
 * booked: its landmarks are already in the days. A product has its own card. Of an artisan or a product, the cooperative that has a page (D-211).
 */
export function linksOf(used: Item[], isTrip: boolean, groups: GroupItem[], pages: Page[]): Pick<AssistantResponse, "links"> {
  const places = used.filter(isPlace).filter((i) => !isTrip || i.kind !== "LANDMARK").slice(0, MAX_PLACES);
  const cooperatives = [...new Set(used.flatMap((i) => i.cooperative ?? []))].slice(0, MAX_COOPERATIVES);
  const links: Link[] = [
    ...pages.map((p): Link => ({ kind: "PAGE", refId: p })),
    ...groups.map((g): Link => ({ kind: "GROUP", refId: g.id })),
    ...cooperatives.map((id): Link => ({ kind: "COOPERATIVE", refId: id })),
    ...places.map((i): Link => ({ kind: i.kind, refId: i.id })),
  ];
  return links.length > 0 ? { links: links.slice(0, LIMITS.links) } : {};
}
