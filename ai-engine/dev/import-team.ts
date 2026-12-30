/**
 * `npm run import:team -- "<sites-et-activites-corriges.csv>"`: writes `src/knowledge/team.json`, what the MarocSphere team says of each
 * site and outing: a tip, a price, hours. Where an official page says otherwise, the page is kept (`PAGE`, `PRICE`) until the team decides.
 */
import { readFileSync, writeFileSync } from "node:fs";
import type { TeamPlace } from "../src/knowledge/team.ts";

/** Rows whose finding is told though the row has no page of its own standing: a closing, a repair, a health warning. */
const TOLD = new Set(["18", "23", "32", "80", "83"]);
/** The team's price as it must be read, where its cell mixes two sources or two visitors. */
const PRICE: Record<string, string> = {
  3: "165", 4: "135", 13: "1800-2400 par personne", 32: "60 étranger, 20 Marocain", 58: "musée 60 étranger, 20 Marocain", 69: "130 par adulte étranger",
  // The museum's own page says 30.
  74: "", 80: "50 étranger, 20 Marocain",
};

function rows(text: string): Record<string, string>[] {
  const table: string[][] = [[""]];
  let quoted = false;
  for (const c of text.replace(/^\uFEFF/, "")) {
    const row = table.at(-1)!;
    if (c === '"') quoted = !quoted;
    else if (!quoted && c === ";") row.push("");
    else if (!quoted && c === "\n") table.push([""]);
    else if (c !== "\r") row[row.length - 1] += c;
  }
  const [head, ...lines] = table;
  return lines.filter((l) => l.length === head!.length).map((l) => Object.fromEntries(head!.map((h, i) => [h, l[i]!.trim()])));
}

const places: TeamPlace[] = rows(readFileSync(process.argv[2]!, "utf8")).map((r) => {
  const n = r["N°"]!, checked = r.Statut!.includes("source trouvée");
  return {
    name: r.Nom!, city: r["Ville ou lieu"]!, tip: r["Ce que Fatima peut dire"]!,
    page: checked || TOLD.has(n) ? r["Fait trouvé (prix en MAD, horaires, dates)"]! : "",
    price: PRICE[n] ?? r["Votre prix validé (MAD)"]!, hours: r["Vos horaires validés"]!,
    source: checked && r.Source ? new URL(r.Source).hostname.replace(/^www\./, "") : null,
  };
});
writeFileSync(new URL("../src/knowledge/team.json", import.meta.url), `[\n${places.map((p) => JSON.stringify(p)).join(",\n")}\n]\n`);
console.log(`${places.length} places, ${places.filter((p) => p.price).length} with a price, ${places.filter((p) => p.hours).length} with hours`);
