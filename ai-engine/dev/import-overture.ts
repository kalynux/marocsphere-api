/**
 * `npm run import:overture -- <file.csv>`: writes `src/knowledge/overture/places.json` from an extract of Overture Maps (theme
 * Places). Beds, meals and cafés of the towns that `osm/map.json` does not hold. Names, types and positions only; the private
 * lodgings stay out, since they are people's homes.
 */
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import type { Need } from "../src/knowledge/map.ts";
import { nameKey } from "../src/text.ts";

const COPYRIGHT = "Overture Maps Foundation, Meta, Microsoft, Foursquare and others, overturemaps.org";
const NEEDS: readonly string[] = ["stay", "eat", "cafe"];
const IN_OSM = ["Marrakech", "Fès"];
/** The probability that the place exists, not its quality: it only leaves out what may be gone. */
const EXISTS = 0.8;
/** Overture's types in the words of `osm/map.json`. */
const TYPES: Record<string, string> = { hotel: "hotel", resort: "hotel", lodge: "guest house", bed_and_breakfast: "guest house", hostel: "hostel",
  cafe: "cafe", coffee_shop: "cafe", restaurant: "restaurant", fast_food_restaurant: "restaurant" };
const GENERIC = new Set(["cafe", "restaurant", "hotel", "riad", "cafeteria", "snack", "hostel", "maison", "auberge", "pizzeria", "مقهى", "مطعم", "فندق"]);
const PRIVATE = /appart|apartment|studio|villa|chambres? chez|à louer|a louer|location|for rent|rental|airbnb|booking|duplex/iu;
/** Known everywhere, and none of Morocco's own. */
const CHAIN = /mc ?donald|pizza ?hut|\bkfc\b|burger king|starbucks|domino|subway|\bquick\b|paul\b.*(?:boulangerie|restaurant)|yoka sushi|^quartier /iu;
const CLOSED = /ferm[ée]|closed|construction|مغلق/iu;
/** An address, a telephone, a link or a slogan is no name. */
const NOT_A_NAME = /https?:|www\.|@|\d{6}|[|#*•]|\p{Extended_Pictographic}/u;

function cells(line: string): string[] {
  return [...line.matchAll(/(?:^|,)(?:"((?:[^"]|"")*)"|([^,]*))/g)].map((m) => m[1]?.replaceAll('""', '"') ?? m[2] ?? "");
}

const [head, ...lines] = readFileSync(process.argv[2]!, "utf8").replace(/^\uFEFF/, "").trim().split(/\r?\n/);
const column = Object.fromEntries(cells(head!).map((name, i) => [name, i]));
const rows: [Need, string, string, string, number, number][] = [];
const left = { need: 0, town: 0, doubt: 0, type: 0, name: 0, twice: 0 };
const kept = new Map<string, [number, number][]>();
for (const line of lines) {
  const row = cells(line);
  const get = (name: string) => row[column[name]!] ?? "";
  const [need, city, name] = [get("besoin"), get("ville"), get("nom").replace(/\s+/g, " ").trim()];
  if (!NEEDS.includes(need)) { left.need++; continue; }
  if (!city || IN_OSM.includes(city)) { left.town++; continue; }
  if (!(Number(get("confiance")) >= EXISTS)) { left.doubt++; continue; }
  const cuisine = /^(.+)_restaurant$/.exec(get("type"))?.[1];
  const type = TYPES[get("type")] ?? (cuisine ? `restaurant, ${cuisine.replaceAll("_", " ")}` : null);
  if (!type) { left.type++; continue; }
  const key = nameKey(name);
  if (key.length < 4 || name.length > 45 || GENERIC.has(key) || key === nameKey(city) || CLOSED.test(name) || PRIVATE.test(name) || CHAIN.test(name) || NOT_A_NAME.test(name)) { left.name++; continue; }
  const [lat, lng] = [Number(Number(get("lat")).toFixed(5)), Number(Number(get("lng")).toFixed(5))];
  const twins = kept.get(`${city} ${key}`) ?? [];
  if (twins.some(([a, b]) => Math.abs(a - lat) < 0.002 && Math.abs(b - lng) < 0.002)) { left.twice++; continue; }
  kept.set(`${city} ${key}`, [...twins, [lat, lng]]);
  rows.push([need as Need, type, name, city, lat, lng]);
}
rows.sort((a, b) => a[3].localeCompare(b[3]) || a[0].localeCompare(b[0]) || a[2].localeCompare(b[2]));
mkdirSync(new URL("../src/knowledge/overture/", import.meta.url), { recursive: true });
writeFileSync(new URL("../src/knowledge/overture/places.json", import.meta.url),
  `{"copyright":${JSON.stringify(COPYRIGHT)},"licence":"CDLA-Permissive-2.0 (Meta, Microsoft and others), Apache-2.0 (Foursquare), CC0-1.0 (AllThePlaces)","places":[\n${rows.map((r) => JSON.stringify(r)).join(",\n")}\n]}\n`);
console.info(`${rows.length} places kept; left out: ${JSON.stringify(left)}`);
