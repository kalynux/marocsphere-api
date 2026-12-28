import { readFileSync } from "node:fs";
import { z } from "zod";
import { cut, nameKey } from "../text.ts";

/**
 * Morocco's traditions (music, dishes, crafts, symbols), to tell a trip better. Collected on the web, so not verified
 * by the platform: background for the story, with its source, never a place to recommend, a price or a status.
 */
export const Tradition = z.object({
  name: z.string().min(1),
  kind: z.enum(["HERITAGE", "DISH", "CRAFT", "SYMBOL"]),
  region: z.string(),
  text: z.string().min(1),
  source: z.string().nullable(),
});
export type Tradition = z.infer<typeof Tradition>;

/** Written by `npm run import:traditions`. */
export function readTraditions(file: string | null): Tradition[] {
  return file ? z.array(Tradition).parse(JSON.parse(readFileSync(file, "utf8"))) : [];
}

const MAX_SHOWN = 4;
const COMMON = new Set(["the", "and", "for", "with", "moroccan", "morocco", "maroc", "marocain", "marocaine", "traditional", "tradition",
  "les", "des", "une", "dans", "pour", "avec", "jours", "days", "trip", "voyage", "food", "art", "culture"]);
const wordsOf = (text: string) => new Set(text.split(/[^\p{L}\p{M}\p{N}]+/u).map(nameKey).filter((w) => w.length > 2 && !COMMON.has(w)));

/** The few entries that share the rarest words with the wish. None is a good answer: nothing is forced in. */
export function findTraditions(all: Tradition[], wish: string): Map<string, Tradition> {
  const asked = [...wordsOf(wish)];
  const entries = all.map((t) => ({ t, name: wordsOf(t.name), text: wordsOf(`${t.region} ${t.text}`) }));
  const weight = new Map(asked.map((w) => {
    const found = entries.filter((e) => e.name.has(w) || e.text.has(w)).length;
    return [w, found === 0 ? 0 : Math.log(1 + all.length / found)];
  }));
  return new Map(entries
    .map(({ t, name, text }) => ({ t, named: asked.some((w) => name.has(w)),
      score: asked.reduce((sum, w) => sum + weight.get(w)! * (name.has(w) ? 3 : text.has(w) ? 1 : 0), 0) }))
    // Its name, or two rare words of its text: one passing word is a coincidence.
    .filter((e) => e.named || e.score >= 5)
    .sort((a, b) => b.score - a.score)
    .slice(0, MAX_SHOWN)
    .map(({ t }, i) => [`T${i + 1}`, t]));
}

export function describeTraditions(found: Map<string, Tradition>): string {
  const clean = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();
  return [...found].map(([key, t]) => [key, t.kind, clean(t.name), clean(t.region), cut(clean(t.text), 500)].join(" | ")).join("\n");
}
