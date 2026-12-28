/**
 * `npm run import:map`: writes `src/knowledge/osm/map.json` from OpenStreetMap (ODbL). Names, types and positions only: no phone
 * number and no address, since some of these places are people's homes.
 */
import { mkdirSync, writeFileSync } from "node:fs";
import type { Need } from "../src/knowledge/map.ts";
import { nameKey } from "../src/text.ts";

/** South, west, north, east. */
const CITIES: Record<string, string> = { Marrakech: "31.57,-8.08,31.70,-7.92", "Fès": "33.98,-5.06,34.09,-4.93" };
/** The first key a place has decides. */
const TYPES: [tag: string, values: Record<string, Need>][] = [
  ["amenity", { restaurant: "eat", cafe: "cafe", bureau_de_change: "exchange", cinema: "cinema", theatre: "going_out", nightclub: "going_out", casino: "going_out",
    bar: "going_out", pharmacy: "health", hospital: "health", police: "police", bus_station: "transport", marketplace: "shopping", public_bath: "hammam" }],
  ["tourism", { hotel: "stay", guest_house: "stay", hostel: "stay", attraction: "sight", museum: "sight", gallery: "sight", viewpoint: "sight", theme_park: "sight", zoo: "sight" }],
  ["shop", { mall: "shopping", craft: "shopping", carpet: "shopping", leather: "shopping", pottery: "shopping" }],
  ["leisure", { park: "sight", garden: "sight", water_park: "sight" }],
  ["railway", { station: "transport" }],
  ["historic", { city_gate: "sight", monument: "sight", castle: "sight", fort: "sight", ruins: "sight", tomb: "sight" }],
];
/** In Fès, shops of every kind are tagged as exchange offices. */
const MONEY = /change|exchange|صرف|wafa ?ca|cash ?plus|western union|money ?gram|damane|barid ?cash|chaabi cash/i;
const CLOSED = /ferm[ée]|closed|construction|مغلق/i;
const GENERIC = new Set(["cafe", "restaurant", "hotel", "riad", "pharmacie", "bureaudechange", "cafeteria", "snack", "bar", "parc", "jardin", "hopital", "police", "مقهى", "مطعم", "صيدلية"]);
/** A gate or a tomb without a picture nor an article is a name on a wall. */
const HAS_MORE = ["wikidata", "wikipedia", "website", "contact:website", "opening_hours", "stars", "image", "wikimedia_commons"];

type Row = [Need, string, string, string, number, number, number];
interface Element { lat?: number; lon?: number; center?: { lat: number; lon: number }; tags: Record<string, string> }

const rows: Row[] = [];
const left = { type: 0, name: 0, money: 0, twice: 0 };
for (const [city, box] of Object.entries(CITIES)) {
  const query = `[out:json][timeout:50];(${TYPES.map(([tag, v]) => `nwr["${tag}"~"^(${Object.keys(v).join("|")})$"]["name"](${box});`).join("")});out center tags;`;
  const res = await fetch("https://overpass-api.de/api/interpreter", {
    method: "POST", headers: { "user-agent": "osm-import/1.0", accept: "application/json" }, body: new URLSearchParams({ data: query }),
  });
  if (!res.ok) throw new Error(`OpenStreetMap answered ${res.status} for ${city}`);
  const { elements } = await res.json() as { elements: Element[] };
  const kept: Row[] = [];
  for (const { tags, center, ...e } of elements) {
    const [tag, values] = TYPES.find(([t, v]) => tags[t] !== undefined && v[tags[t]!] !== undefined) ?? [];
    if (!tag || !values) { left.type++; continue; }
    const type = tags[tag]!;
    const name = (tags["name:fr"] ?? tags.name!).replace(/\s+/g, " ").trim();
    const key = nameKey(name);
    if (key.length < 3 || name.length > 60 || GENERIC.has(key) || CLOSED.test(name) || tags.disused || tags.abandoned) { left.name++; continue; }
    if (type === "bureau_de_change" && !MONEY.test(name)) { left.money++; continue; }
    const lat = Number((e.lat ?? center!.lat).toFixed(5)), lng = Number((e.lon ?? center!.lon).toFixed(5));
    const twin = kept.find((k) => nameKey(k[2]) === key && Math.abs(k[4] - lat) < 0.002 && Math.abs(k[5] - lng) < 0.002);
    const known = Math.min(5, HAS_MORE.filter((t) => tags[t]).length + (tags.wikidata ? 1 : 0));
    if (twin) { left.twice++; twin[6] = Math.max(twin[6], known); continue; }
    kept.push([values[type]!, [type.replaceAll("_", " "), tags.cuisine?.split(";").slice(0, 2).join(", ").replaceAll("_", " ")].filter(Boolean).join(", "), name, city, lat, lng, known]);
  }
  console.info(`${city}: ${kept.length} of ${elements.length}`);
  rows.push(...kept);
}
rows.sort((a, b) => a[3].localeCompare(b[3]) || a[0].localeCompare(b[0]) || a[2].localeCompare(b[2]));
mkdirSync(new URL("../src/knowledge/osm/", import.meta.url), { recursive: true });
writeFileSync(new URL("../src/knowledge/osm/map.json", import.meta.url),
  `{"copyright":"© OpenStreetMap contributors","licence":"ODbL 1.0, https://opendatacommons.org/licenses/odbl/1-0/","places":[\n${rows.map((r) => JSON.stringify(r)).join(",\n")}\n]}\n`);
console.info(`${rows.length} places kept; left out: ${JSON.stringify(left)}`);
