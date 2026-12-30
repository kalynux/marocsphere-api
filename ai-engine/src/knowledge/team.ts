import { readFileSync } from "node:fs";
import { z } from "zod";
import { nameKey, townKey } from "../text.ts";

/** What the MarocSphere team says of a site or an outing, in French, prices in MAD. Written by `npm run import:team`. */
const TeamPlace = z.object({
  name: z.string(), city: z.string(), tip: z.string(), page: z.string(), price: z.string(), hours: z.string(), source: z.string().nullable(),
});
export type TeamPlace = z.infer<typeof TeamPlace>;

export const TEAM = "Équipe MarocSphere";
export const TEAM_PLACES: TeamPlace[] = z.array(TeamPlace).parse(JSON.parse(readFileSync(new URL("./team.json", import.meta.url), "utf8")));

/** Words of a name that fit too many places to point at one. */
const COMMON = new Set(["avec", "atlas", "desert", "dans", "pour", "chez", "palais", "musee", "medina", "site", "parc", "national", "nationale", "vallee", "festival", "maroc", "marocains",
  "kasbah", "ville", "visite", "atelier", "cours", "centre", "monde", "international", "musique", "musiques", "guide", "sortie", "traditionnel", "tour",
  "place", "haut", "plage", "grotte", "grottes", "gorges", "mont", "nuit", "soiree", "marche", "jardin", "voir", "balade", "medersa", "mosquee", "cite",
  "antique", "foret", "lagune", "quartier", "diner", "route", "metiers", "arts", "ecole", "domaine", "naturel", "pont", "lac", "oasis", "spectacle", "vol"]);
/** The travellers' word for a French one. */
const SAME: Record<string, string> = {
  balloon: "montgolfiere", ballon: "montgolfiere", globo: "montgolfiere", mongolfiera: "montgolfiere", balao: "montgolfiere", heissluftballon: "montgolfiere", luchtballon: "montgolfiere",
  cooking: "cuisine", cocina: "cuisine", cucina: "cuisine", kochkurs: "cuisine", cozinha: "cuisine", kookles: "cuisine",
  tannery: "tannerie", tanneries: "tannerie", curtidurias: "tannerie", conceria: "tannerie", gerberei: "tannerie",
  camel: "dromadaire", camels: "dromadaire", camello: "dromadaire", cammello: "dromadaire", kamel: "dromadaire", dromadaires: "dromadaire",
  henna: "henne", dolphins: "dauphins", delfines: "dauphins", delfini: "dauphins", saadian: "saadiens", hercules: "dhercule", todgha: "todra", roses: "roses", ski: "ski", quad: "quad",
};

const wordsOf = (text: string) => new Set(text.split(/[^\p{L}\p{N}]+/u).map(nameKey).map((w) => SAME[w] ?? w));
const ENTRIES = TEAM_PLACES.map((p) => {
  const cities = p.city.split(",").map((c) => townKey(c));
  return { p, cities, words: [...wordsOf(p.name)].filter((w) => w.length >= 4 || w === "ski").filter((w) => !COMMON.has(w) && !cities.includes(townKey(w))) };
});

/** The places the message names, then, when they ask what there is to see or to pay, those of the towns they speak of. */
export function teamPlaces(message: string, cities: string[], broad: boolean, max = 8): [text: string, source: string][] {
  const said = wordsOf(message), towns = new Set(cities.map(townKey));
  const inTown = (e: (typeof ENTRIES)[number]) => e.cities.some((c) => towns.has(c));
  const named = ENTRIES.filter((e) => e.words.some((w) => said.has(w))).sort((a, b) => Number(inTown(b)) - Number(inTown(a)));
  const near = broad ? ENTRIES.filter((e) => inTown(e) && !named.includes(e)) : [];
  return [...named, ...near].slice(0, max).map(({ p }) => [
    [`${p.name} (${p.city}): ${p.tip}`, p.page, p.price && `Price in MAD: ${p.price}`, p.hours && `Hours: ${p.hours}`].filter(Boolean).join(" | ").replace(/\.? \| /g, ". "),
    p.source ? `${TEAM} · ${p.source}` : TEAM,
  ]);
}
