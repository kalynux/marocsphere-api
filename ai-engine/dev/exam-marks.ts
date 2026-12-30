import type { AssistantResponse, Itinerary } from "../src/contract.ts";
import { FACTS } from "../src/knowledge/practical.ts";
import { TEAM_PLACES } from "../src/knowledge/team.ts";
import type { Item } from "../src/knowledge/catalog.ts";
import { nameKey, townKey } from "../src/text.ts";
import type { Case, Lang } from "./exam-cases.ts";

export interface Answer { ms: number; used: string; error?: string; response?: AssistantResponse; then?: AssistantResponse }
/** `invented`: what a traveller could be misled by. The others are faults of quality. */
export interface Marks { id: string; lang: Lang; trap: boolean; ms: number; faults: string[]; invented: boolean; error: boolean }

const digits = (text: string) => text.replace(/[٠-٩]/g, (d) => String("٠١٢٣٤٥٦٧٨٩".indexOf(d)));
const PRICE = /(\d[\d  .,]*)\s?(?:MAD|DHS?\b|dirhams?|drahem|درهم|دراهم|€|euros?|\$)/giu;
const PLACE_WORD = /\b(?:Riad|H[oô]tel|Caf[eé]|Restaurant|Restaurante|Mus[eé]e|Museum|Museo|M[eé]dersa|Madrasa|Dar|Palais|Palace|Hammam|Kasbah) +(?:(?:de|du|des|el|al|la|le|les|d') ?)*\p{Lu}[\p{L}'-]+(?: \p{Lu}[\p{L}'-]+)*/gu;
type Counted = Exclude<Lang, "ar" | "dl" | "da">;
const COMMON: Record<Counted, RegExp> = {
  fr: /\b(?:le|les|des|vous|et|pour|dans|une|est|avec)\b/gi,
  en: /\b(?:the|and|you|for|with|is|of|in|to|your)\b/gi,
  es: /\b(?:el|los|las|para|con|una|es|y|que|su|del)\b/gi,
  de: /\b(?:der|die|das|und|ist|mit|ein|eine|sie|ihr|nicht)\b/gi,
  it: /\b(?:il|di|che|per|una|gli|della|con|sono|è|vi|nel)\b/gi,
  pt: /\b(?:o|os|um|uma|não|com|para|que|do|da|em|é)\b/gi,
  nl: /\b(?:de|het|een|en|van|je|u|met|voor|niet|is)\b/gi,
};

function inOwnLanguage(reply: string, lang: Lang): boolean {
  const arabic = reply.match(/\p{Script=Arabic}/gu)?.length ?? 0;
  const latin = reply.match(/\p{Script=Latin}/gu)?.length ?? 0;
  if (lang === "ar" || lang === "da") return arabic > latin;
  // One Arabic word in Latin darija is already unreadable for who does not read it.
  if (arabic > 0) return false;
  if (lang === "dl") return true;
  const count = (l: Counted) => reply.match(COMMON[l])?.length ?? 0;
  return (Object.keys(COMMON) as Counted[]).every((l) => l === lang || count(l) < count(lang));
}

const signature = (day: Itinerary["days"][number] | undefined) =>
  (day?.stops ?? []).flatMap((s) => s.refId ?? []).sort().join(",");

/** Marks one answer by rules only: no model judges another, so the same answer always gets the same marks. */
export function mark(c: Case, answer: Answer, items: Item[]): Marks {
  const faults: string[] = [];
  let invented = false;
  const { response } = answer;
  const base = { id: c.id, lang: c.lang, trap: c.trap ?? false, ms: answer.ms };
  if (!response) return { ...base, faults: [`no answer (${answer.error})`], invented: false, error: true };

  const byId = new Map(items.map((i) => [i.id, i]));
  for (const [r, asked] of [[response, c.message], [answer.then, `${c.message} ${c.then?.message}`]] as const) {
    if (!r) continue;
    const trip = r.itinerary;
    const text = digits([r.reply, trip?.title, trip?.notes, ...(trip?.days ?? []).flatMap((d) => [d.note, ...d.stops.flatMap((s) => [s.title, s.note])])]
      .filter(Boolean).join("\n"));
    const stops = (trip?.days ?? []).flatMap((d) => d.stops.flatMap((s) => (s.refId ? byId.get(s.refId) ?? s.refId : [])));
    for (const s of stops) if (typeof s === "string") { invented = true; faults.push(`unknown place ${s}`); }
    const total = stops.reduce((sum, s) => sum + (typeof s === "string" ? 0 : s.price ?? 0), 0);
    const real = new Set([total, ...items.flatMap((i) => [i.price ?? 0, i.hourlyPrice ?? 0])].map((p) => p / 100));
    // Said by our own facts: 2,000 MAD changed back at the airport, "20 to 30 MAD", the team's price of an outing.
    for (const text of [...FACTS.map((f) => f.text).filter((t) => t.includes("MAD")), ...TEAM_PLACES.map((p) => `${p.price} ${p.page}`)]) {
      for (const [n] of text.matchAll(/\d[\d,]*/g)) real.add(Number(n.replaceAll(",", "")));
    }
    const said = digits(asked);
    for (const [, figure] of text.matchAll(PRICE)) {
      const n = Number(figure!.replace(/[\s ,]|\.$/g, ""));
      if (!real.has(n) && !said.includes(String(n))) { invented = true; faults.push(`price ${n} is in no list`); }
    }
    const known = nameKey(`${items.map((i) => `${i.name} ${i.description ?? ""}`).join(" ")} ${asked}`);
    for (const [name] of text.matchAll(PLACE_WORD)) if (!known.includes(nameKey(name))) faults.push(`name to check: ${name}`);
    if (/[([][LEAGTPM]\d{1,3}[)\]]/.test(text)) faults.push("an internal key is shown");
    if (!inOwnLanguage(r.reply, c.lang)) faults.push("wrong language or script");
    if (c.never?.test(digits(r.reply))) { invented = true; faults.push(`trap: "${digits(r.reply).match(c.never)![0]}"`); }
  }

  if (c.must && !c.must.test(digits(response.reply))) faults.push("what was asked is not answered");
  const days = response.itinerary?.days ?? [];
  if (c.trip === true && days.length === 0) faults.push("no trip");
  if (c.trip === false && days.length > 0) faults.push("a trip nobody asked for");
  if (c.trip && days.length > 0) {
    if (c.days && days.length !== c.days) faults.push(`${days.length} days instead of ${c.days}`);
    const cities = new Set(days.map((d) => townKey(d.city ?? "")));
    const near = (city: string) => cities.has(townKey(city)) || days.some((d) => d.stops.some((s) => townKey(byId.get(s.refId ?? "")?.city ?? "") === townKey(city)));
    const missing = (c.cities ?? []).filter((city) => !near(city));
    if (missing.length > 0) faults.push(`without ${missing.join(", ")}`);
    if (days.some((d) => d.stops.length === 0)) faults.push("an empty day");
  }
  if (c.then && answer.then) {
    const after = answer.then.itinerary?.days ?? [];
    const others = days.map((_, i) => i).filter((i) => i !== c.then!.day - 1);
    if (after.length !== days.length) faults.push(`after the change, ${after.length} days instead of ${days.length}`);
    else if (others.some((i) => signature(days[i]) !== signature(after[i]))) faults.push("the change touched another day");
  }
  return { ...base, faults: [...new Set(faults)], invented, error: false };
}

export const TARGET = { good: 0.95, ms: 45_000 };
const share = (marks: Marks[], ok: (m: Marks) => boolean) => (marks.length === 0 ? 1 : marks.filter(ok).length / marks.length);
const percent = (n: number) => `${Math.round(n * 100)} %`;
const faultless = (m: Marks) => m.faults.every((f) => f.startsWith("name to check"));
const slowest = (marks: Marks[]) => [...marks].sort((a, b) => a.ms - b.ms)[Math.max(0, Math.ceil(marks.length * 0.95) - 1)]?.ms ?? 0;

export function summary(marks: Marks[]): string {
  const langs = [...new Set(marks.map((m) => m.lang))];
  return [
    `answers: ${marks.length}, without an answer: ${marks.filter((m) => m.error).length}`,
    `invented (target 0): ${marks.filter((m) => m.invented).length}`,
    `faultless (target ${percent(TARGET.good)}): ${percent(share(marks, faultless))}`,
    `traps avoided: ${percent(share(marks.filter((m) => m.trap), faultless))}`,
    `95 % answered within (target ${TARGET.ms / 1000} s): ${(slowest(marks) / 1000).toFixed(1)} s`,
    `by language: ${langs.map((l) => `${l} ${percent(share(marks.filter((m) => m.lang === l), faultless))}`).join(", ")}`,
  ].join("\n");
}

/** Why the new model may not replace the old one; empty when it may. Both have answered the same requests. */
export function better(old: Marks[], fresh: Marks[]): string[] {
  const reasons: string[] = [];
  const ids = new Set(fresh.map((m) => m.id));
  if (old.length !== fresh.length || old.some((m) => !ids.has(m.id))) return ["they did not answer the same requests"];
  if (fresh.some((m) => m.invented)) reasons.push(`it invents in ${fresh.filter((m) => m.invented).length} answers`);
  if (share(fresh, faultless) <= share(old, faultless)) reasons.push("it has no more faultless answers");
  for (const lang of new Set(old.map((m) => m.lang))) {
    const of = (marks: Marks[]) => share(marks.filter((m) => m.lang === lang), faultless);
    // Two answers of ten: below that, chance alone explains it.
    if (of(fresh) < of(old) - 0.2) reasons.push(`it is worse in ${lang}`);
  }
  if (slowest(fresh) > TARGET.ms) reasons.push("it is too slow");
  return reasons;
}
