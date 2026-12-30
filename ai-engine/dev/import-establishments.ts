/**
 * `npm run import:establishments -- <etablissements-retrouves.csv>`: writes `src/knowledge/overture/team.json`, the addresses the team
 * gave that the map did not hold. Found again on Overture Maps or OpenStreetMap, which does not prove that they are open today: they are
 * told as the others, "not verified", each in its turn. The file's stars and categories are no official ranking: they stay out.
 */
import { readFileSync, writeFileSync } from "node:fs";
import { metres, type Need, readMap, readOverture } from "../src/knowledge/map.ts";
import { nameKey, townKey } from "../src/text.ts";

const KINDS: [RegExp, Need, string][] = [
  [/^hôtel/, "stay", "hotel"], [/^(?:riad|maison d'hôtes)/, "stay", "guest house"], [/^auberge/, "stay", "hostel"], [/^(?:restaurant|cuisine de rue)/, "eat", "restaurant"],
  [/^café/, "cafe", "cafe"], [/^spa/, "hammam", "public bath"], [/^sport/, "sport", "sport"], [/^excursion/, "stay", "camp"], [/^spectacle/, "going_out", "theatre"],
];
const SPELT: Record<string, string> = { Fes: "Fès", Meknes: "Meknès" };
const known = [...readMap(), ...readOverture()];
const rows: [Need, string, string, string, number, number][] = [];
let there = 0;
for (const line of readFileSync(process.argv[2]!, "utf8").replace(/^\uFEFF/, "").trim().split(/\r?\n/).slice(1)) {
  const [name, town, category, latitude, longitude, mapped, already] = line.split(";") as [string, string, string, string, string, string, string];
  const kind = KINDS.find(([words]) => words.test(category));
  if (!kind) throw new Error(`Unknown category: ${category}`);
  // The desert camps of Marrakech's list stand in Agafay, an hour away.
  const camp = kind[2] === "camp", city = camp ? "Agafay" : SPELT[town] ?? town;
  const [lat, lng] = [Number(latitude), Number(longitude)];
  const same = [name, mapped].map(nameKey);
  const twin = known.some((p) => townKey(p.city) === townKey(city) && same.includes(nameKey(p.name)) && metres(p, { lat, lng }) < 500)
    || rows.some((r) => r[3] === city && (same.includes(nameKey(r[2])) || (r[4] === lat && r[5] === lng)));
  if (already.trim() === "oui" || twin) { there++; continue; }
  const cinema = /^cinéma/i.test(name), hotel = kind[1] === "eat" && /h[oô]tel/i.test(mapped);
  rows.push([cinema ? "cinema" : hotel ? "stay" : kind[1], cinema ? "cinema" : hotel ? "hotel" : kind[2], name.replace("Royal Golf Anfa Mohammedia", "Royal Golf Anfa").trim(), city, lat, lng]);
}
rows.sort((a, b) => a[3].localeCompare(b[3]) || a[0].localeCompare(b[0]) || a[2].localeCompare(b[2]));
writeFileSync(new URL("../src/knowledge/overture/team.json", import.meta.url),
  `{"copyright":"Overture Maps Foundation, overturemaps.org; © OpenStreetMap contributors","licence":"ODbL 1.0 for what comes from OpenStreetMap","places":[\n${rows.map((r) => JSON.stringify(r)).join(",\n")}\n]}\n`);
console.info(`${rows.length} addresses added, ${there} already there`);
