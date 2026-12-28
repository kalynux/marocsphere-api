/**
 * `npm run import:traditions -- "<folder of the morocco_data*.csv files>"`: writes `data/traditions.json`, git-ignored
 * because the texts come from other sites and this repository is public.
 * Left out on purpose: prices, UNESCO and heritage statuses, restaurants and addresses. Nobody verified them.
 */
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { Tradition } from "../src/knowledge/traditions.ts";

const folder = process.argv[2];
if (!folder) throw new Error("Give the folder of the morocco_data*.csv files");

/** The files were saved in the old DOS code page 850: Fès reads as FŠs otherwise. */
const HIGH = "ÇüéâäàåçêëèïîìÄÅÉæÆôöòûùÿÖÜø£Ø×ƒáíóúñÑªº¿®¬½¼¡«»░▒▓│┤ÁÂÀ©╣║╗╝¢¥┐└┴┬├─┼ãÃ╚╔╩╦╠═╬¤ðÐÊËÈıÍÎÏ┘┌█▄¦Ì▀ÓßÔÒõÕµþÞÚÛÙýÝ¯´\u00ad±‗¾¶§÷¸°¨·¹³²■\u00a0";
const decode = (bytes: Buffer) => [...bytes].map((b) => (b < 128 ? String.fromCharCode(b) : HIGH[b - 128])).join("");

function rows(file: string): Record<string, string>[] {
  const text = decode(readFileSync(join(folder!, file)));
  const table: string[][] = [[""]];
  let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i]!;
    const row = table.at(-1)!;
    if (quoted && c === '"' && text[i + 1] === '"') { row[row.length - 1] += c; i++; }
    else if (c === '"') quoted = !quoted;
    else if (!quoted && c === ";") row.push("");
    else if (!quoted && c === "\n") table.push([""]);
    else if (c !== "\r") row[row.length - 1] += c;
  }
  const [head, ...lines] = table;
  return lines.filter((l) => l.length === head!.length).map((l) => Object.fromEntries(head!.map((h, i) => [h.trim(), tidy(l[i]!)])));
}
/** "?" stands where a dash or Arabic letters were lost. */
const tidy = (s: string) => s.replace(/([\w)])\?(?=\w)/g, "$1-").replace(/ \? /g, " - ").replace(/\s*\?{2,}[\s?]*/g, " ").trim();
const join2 = (...parts: (string | undefined)[]) => parts.filter(Boolean).join(". ").replace(/\.\. /g, ". ");
const source = (r: Record<string, string>) => (/^https?:\/\//.test(r.source_url ?? "") ? r.source_url! : null);

const found: Tradition[] = [
  ...rows("morocco_data8.csv").map((r) => ({ name: r.name!, kind: "HERITAGE" as const, region: r.region!,
    text: join2(r.description, r.origin_period && `Origin: ${r.origin_period}`, r.key_elements), source: source(r) })),
  ...rows("morocco_data9.csv").map((r) => ({ name: r.dish_name!, kind: "DISH" as const, region: r.city_of_origin!,
    text: join2(r.key_ingredients, r.preparation_summary, r.cultural_occasion), source: source(r) })),
  ...rows("morocco_data5.csv").map((r) => ({ name: r.name!, kind: "CRAFT" as const, region: r.origin_location!,
    text: join2(r.description, r.natural_dyes_used && `Dyes: ${r.natural_dyes_used}`), source: source(r) })),
  ...rows("morocco_data10.csv").map((r) => ({ name: r.name!, kind: "SYMBOL" as const, region: r.regional_specificity!,
    text: join2(r.geometric_form_or_colour, r.meaning, r.found_in && `Found in: ${r.found_in}`), source: source(r) })),
].map((t) => Tradition.parse(t));

const out = join(import.meta.dirname, "..", "data");
mkdirSync(out, { recursive: true });
writeFileSync(join(out, "traditions.json"), JSON.stringify(found, null, 1));
const count = (kind: string) => found.filter((t) => t.kind === kind).length;
console.info(`${found.length} traditions: ${["HERITAGE", "DISH", "CRAFT", "SYMBOL"].map((k) => `${count(k)} ${k}`).join(", ")}; ${found.filter((t) => !t.source).length} without a source`);
