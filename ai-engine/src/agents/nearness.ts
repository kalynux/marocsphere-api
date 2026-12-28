import type { Item } from "../knowledge/catalog.ts";
import { KIND_BEFORE, metres } from "../knowledge/map.ts";
import { nameKey, sentences, townKey } from "../text.ts";

/** About ten minutes on foot. Further than that, "next to" sends someone the wrong way. */
const NEXT_TO = 800;

/** Written without accents, as `plain` gives the text. The first group is set when what it is next to follows: "a cote de", "7da". */
const NEAR = new RegExp([
  String.raw`(?:juste |tout )?a cote(?: (d(?:e|u|es)\b|d['’]))?`, String.raw`(?:tout |tres )?(?:pres|proche)(?: (d(?:e|u|es)\b|d['’]))?`,
  String.raw`a (?:deux|quelques|2) pas(?: (d(?:e|u|es)\b|d['’]))?`, String.raw`a proximite(?: (d(?:e|u|es)\b|d['’]))?`,
  String.raw`(?:right |just )?next (?:to|door to) (?!(?:it|them)\b)()`, String.raw`(?:right )?next (?:to it|to them|door)`, String.raw`(?:very )?(?:close|near)(?: (to|by)\b(?! it\b))?`,
  String.raw`(?:a few|two) steps(?: (from)\b(?! it\b))?`, String.raw`(?:justo )?al lado(?: (del?)\b)?`, String.raw`(?:muy )?cerca(?: (del?)\b)?`, String.raw`junto (al?)\b`,
  String.raw`(?:direkt |gleich )?(neben)\b`, String.raw`(?:ganz )?in der nahe(?: (von|des|der)\b)?`, String.raw`(?:direkt |gleich )?nebenan`,
  String.raw`(?:proprio |molto )?(?:accanto|vicino)(?: (a|al|alla|allo|ai|alle|all['’])(?![\p{L}]))?`, String.raw`a due passi(?: (da|dal|dalla)\b)?`,
  String.raw`(?:muito |mesmo )?perto(?: (d[aeo]s?)\b)?`, String.raw`ao lado(?: (d[aeo]s?)\b)?`, String.raw`(?:vlak )?(naast)\b`, String.raw`(?:vlak )?(?:dichtbij|in de buurt)(?: (van)\b)?`,
  String.raw`7da(?:h|ha|hom|hum)\b`, String.raw`(7da)\b`, String.raw`9rib[a]?(?: (l|men|mn)\b)?`,
].map((p) => `(?<![\\p{L}\\p{N}])(?:${p})(?![\\p{L}\\p{N}])`).join("|"), "giu");
const NOT = /(?<![\p{L}\p{N}])(?:pas|not|isn't|nicht|non|nao|niet|machi|no esta|no queda|ni)\s+(?:\p{L}+\s+)?$/iu;

const plain = (text: string) => text.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase();

/** "Médersa Ben Youssef" is also "Ben Youssef"; "Souks de la médina" is not "la médina". */
function pattern(i: Item): RegExp {
  const short = i.name.replace(KIND_BEFORE, "");
  const key = nameKey(short);
  const name = key.length < 5 || key === "medina" || key === townKey(i.city) ? i.name : short;
  const words = plain(name).split(/[^\p{L}\p{N}]+/u).filter(Boolean);
  return new RegExp(`(?<![\\p{L}\\p{N}])${words.join("[^\\p{L}\\p{N}]+")}(?![\\p{L}\\p{N}])`, "gu");
}

interface Mention { at: number; end: number; item: Item }
function mentions(text: string, items: Item[]): Mention[] {
  return items.flatMap((item) => [...text.matchAll(pattern(item))].map((m) => ({ at: m.index, end: m.index + m[0].length, item }))).sort((a, b) => a.at - b.at);
}

/**
 * Removes each sentence that puts next to each other two places of the catalogue that are not: "Médersa Ben Youssef 7daha", said of the
 * Koutoubia, is 1.2 km away. Nothing is said of what has no position.
 */
export function withoutFalseNearness(text: string, items: Item[], said = ""): string {
  const placed = items.filter((i) => i.kind === "LANDMARK" && i.position);
  const before = `${plain(said)}\n`;
  const parts = sentences(text);
  const all = mentions(before + parts.map(plain).join(""), placed);
  let start = before.length;
  return parts.filter((part) => {
    const sentence = plain(part);
    const [from, to] = [start, start += sentence.length];
    return [...sentence.matchAll(NEAR)].every((m) => {
      if (NOT.test(sentence.slice(0, m.index))) return true;
      const at = from + m.index;
      const earlier = all.filter((x) => x.end <= at);
      const after = all.find((x) => x.at >= at + m[0].length && x.at < to);
      const gap = after ? sentence.slice(m.index + m[0].length, after.at - from) : "";
      const followed = m.slice(1).some((g) => g !== undefined) || (after && gap.length <= 16 && !/(?<!\p{L})(?:ou|et|or|and|wla|w|y|o)(?!\p{L})|[;:.]/u.test(gap));
      // "Next to X, Y awaits you": Y comes last.
      const last = followed && after && !earlier.some((x) => x.at >= from) ? all.find((x) => x.at >= after.end && x.at < to) : undefined;
      const subject = last ?? earlier.at(-1);
      // "X, next to Y" and "X and, close by, Y" speak of X and Y; "Y is next to it" speaks of the one named before Y.
      const other = followed || !subject || subject.at < from ? after : earlier.findLast((x) => x.item.id !== subject.item.id);
      if (!subject || !other || subject.item.id === other.item.id || townKey(subject.item.city) !== townKey(other.item.city)) return true;
      return metres(subject.item.position!, other.item.position!) <= NEXT_TO;
    });
  }).join("").trim();
}
