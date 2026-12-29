import type { Item } from "../knowledge/catalog.ts";
import { TOWNS } from "../knowledge/places.ts";
import { nameKey, sentences } from "../text.ts";

/**
 * A4 for the model's free text: a palace, a riad or a restaurant named there must be in the catalogue shown,
 * or in the traveller's own words. Two nets, because neither is enough alone: the names the model declares
 * (any script, any kind), and the ones that look like a place's name whether it declared them or not.
 */
const KIND = "riads?|h[oô]tels?|hostels?|auberges?|maisons? d['’]h[oô]tes?|restaurants?|restaurantes?|caf[eé]s?|bars?|rooftops?|spas?"
  + "|hammams?|boutiques?|galeries?|coop[eé]ratives?|kasbahs?|ksars?|palais|palacios?|mus[eé]es?|museos?|jardins?|jard[ií]n(?:es)?"
  + "|mosqu[eé]es?|mezquitas?|m[eé]dersas?|madrasas?|souks?|zocos?|museums?|musei|museus?|palazz[oi]|pal[aá]cios?|paleis|palast|giardin[oi]|g[aä]rten|tuin(?:en)?|moschee[në]?|dar|chez|tombeaux?|fondouks?";
const KIND_AFTER = "Riad|Hotel|Hostel|Restaurant|Caf[eé]|Bar|Rooftop|Spa|Hammam|Palace|Museum|Gardens?|Mosque|Madrasa|Kasbah|Souk|Tombs?|Gallery|Shop";
const LINK = "(?:(?:de|du|des|la|le|les|el|al|of|the|del|los|las|van|de[nr]|het|von|do|da|dos|das|di|della|dei)\\s+|l['’]|d['’])*";
const PROPER = "\\p{Lu}[\\p{L}\\p{M}'’-]*";
const anyCase = (words: string) => words.replace(/(^|\|)([a-z])/g, (_, bar: string, c: string) => `${bar}[${c}${c.toUpperCase()}]`);

/** "le Riad Yasmine", "musée Yves Saint Laurent". */
const KIND_FIRST = new RegExp(`(?<![\\p{L}])(?:${anyCase(KIND)})\\s+${LINK}${PROPER}(?:[\\s-]+${LINK}${PROPER})*`, "gu");
/** "Nomad Restaurant", "Bahia Palace". */
const KIND_LAST = new RegExp(`(?<![\\p{L}])${PROPER}(?:\\s+${LINK}${PROPER})*\\s+(?:${KIND_AFTER})(?![\\p{L}])`, "gu");

/** Words that name nothing by themselves. */
const EMPTY = new Set(["de", "du", "des", "la", "le", "les", "l", "d", "el", "al", "of", "the", "del", "los", "las", "et", "and", "y", "van", "den", "der", "het", "von", "do", "da", "dos", "das", "di", "della", "dei",
  "a", "au", "aux", "un", "une", "in", "at", "en", "maison", "maisons", "hotes", "hote"]);
const KIND_WORD = new RegExp(`^(?:${KIND}|${KIND_AFTER}|m[eé]dina|place|square|universit[eé]|university|site|tour|tower)$`, "iu");

function tokens(name: string): string[] {
  return name.split(/[^\p{L}\p{M}\p{N}]+/u).filter((w) => w && !KIND_WORD.test(w)).map(nameKey).filter((w) => w && !EMPTY.has(w));
}

/** Parts of a city and its airport are no business: "l'aéroport Marrakech-Ménara", "Guéliz". With a hotel's or a restaurant's word, the name is checked. */
const AREAS = new Set(["gueliz", "hivernage", "menara", "palmeraie", "medina", "aeroport", "airport", "aeropuerto", "flughafen", "aeroporto", "luchthaven", "مطار"]);
const isArea = (name: string, towns: ReadonlySet<string>) =>
  name.split(/[^\p{L}\p{M}\p{N}]+/u).map(nameKey).every((w) => !w || AREAS.has(w) || towns.has(w) || EMPTY.has(w));

/** Removes each sentence that names a place or a business nobody verified. */
export function withoutUnknownNames(text: string, declared: string[], shown: Iterable<Item>, said: string,
    traditions: Iterable<{ name: string }> = []): string {
  const towns = new Set(TOWNS.flatMap(tokens));
  const sources: Set<string>[] = [new Set(tokens(said))];
  for (const i of shown) {
    sources.push(new Set(tokens(`${i.name} ${i.description ?? ""}`)));
    for (const t of tokens(i.city)) towns.add(t);
  }
  // Its name only: a restaurant that its text mentions is not verified.
  for (const t of traditions) sources.push(new Set(tokens(t.name)));
  // Every word of the name from one same source: two entries put together make no third one.
  const known = (words: string[]) => sources.some((s) => words.every((w) => s.has(w) || towns.has(w)));
  const unknown = declared.filter((n) => !known(tokens(n)) && !isArea(n, towns)).map(nameKey).filter(Boolean);
  return sentences(text).filter((sentence) => {
    const key = nameKey(sentence);
    if (unknown.some((n) => key.includes(n))) return false;
    if ([...sentence.matchAll(KIND_FIRST)].some((m) => !known(tokens(m[0])))) return false;
    return [...sentence.matchAll(KIND_LAST)].every((m) => {
      const words = tokens(m[0]);
      // "Visit Bahia Palace": the first word of a sentence has a capital without being part of the name.
      return known(words) || (words.length > 1 && sentence.slice(0, m.index).trim() === "" && known(words.slice(1)));
    });
  }).join("").trim();
}
