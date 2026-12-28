/**
 * The training notebook: `data/training/notebook.jsonl`, git-ignored. It lives in `dev/`, which the engine's image does not hold, so the
 * service cannot write a traveller's message there. Only simulated requests and a person's corrections enter; a traveller's would need
 * their consent first (law 09-08).
 */
import { appendFileSync, existsSync, mkdirSync, readFileSync } from "node:fs";
import { dirname } from "node:path";
import { nameKey } from "../src/text.ts";
import { DIALOGUES } from "./dialogue-cases.ts";
import { CASES } from "./exam-cases.ts";

export interface Entry {
  /** simulated: written by the model, to be read by a person. approved, corrected: a person's word, the only ones to train on. */
  status: "simulated" | "approved" | "corrected";
  say: string;
  reply: string;
  /** What the model was shown and answered, for an example in the engine's own format. */
  desire?: unknown;
  quest?: unknown;
  /** It names places without the catalogue that proves them: good for the style, not to be learnt as facts. */
  styleOnly?: boolean;
}

const PERSONAL = [/[\w.+-]+@[\w-]+\.\w+/, /(?:\+|\b00)\d[\d\s.-]{7,}/, /\b0[5-7](?:[\s.-]?\d){8}\b/, /\b[A-Z]{1,2}\d{5,7}\b/];
const TESTS = new Set([...CASES.flatMap((c) => [c.message, ...(c.then ? [c.then.message] : [])]), ...DIALOGUES.flat().map((t) => t.say)].map(nameKey));

/** Why an entry must stay out, or null. */
export function refused({ say, reply }: Entry): string | null {
  if (PERSONAL.some((p) => p.test(say) || p.test(reply))) return "personal data";
  if (TESTS.has(nameKey(say))) return "a question of the exam or of the dialogues";
  return null;
}

export function readNotebook(file: string): Entry[] {
  return existsSync(file) ? readFileSync(file, "utf8").split("\n").filter(Boolean).map((l) => JSON.parse(l) as Entry) : [];
}

/** Adds what is new and allowed; says what was left out. */
export function record(file: string, entries: Entry[]): { added: number; left: string[] } {
  const known = new Set(readNotebook(file).map((e) => `${nameKey(e.say)} ${nameKey(e.reply)}`));
  const left: string[] = [];
  const fresh = entries.filter((e) => {
    const why = refused(e) ?? (known.has(`${nameKey(e.say)} ${nameKey(e.reply)}`) ? "already there" : null);
    if (why) left.push(why);
    else known.add(`${nameKey(e.say)} ${nameKey(e.reply)}`);
    return !why;
  });
  mkdirSync(dirname(file), { recursive: true });
  if (fresh.length > 0) appendFileSync(file, `${fresh.map((e) => JSON.stringify(e)).join("\n")}\n`);
  return { added: fresh.length, left };
}
