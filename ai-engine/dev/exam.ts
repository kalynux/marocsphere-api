/**
 * `npm run exam`: asks the model of `.env` the requests of `exam-cases.ts`, and marks the answers.
 * `npm run exam -- 20` stops at 20 requests spread over the languages; the next run asks only what is missing.
 * `npm run exam -- compare a b` says whether model b may replace model a.
 * `npm run exam -- fatima` asks those of `FATIMA_CASES` and the real questions of `data/training/real-cases.json`, with the map, and
 * prints the answers to be read by a person; `npm run exam -- all` adds every family of questions a traveller may ask;
 * ids after it ask only those. `EXAM_API` takes a real catalogue, of the preview for instance, instead of the invented one.
 * The answers are kept in `data/exam/<model>.json`, out of git, so that a new rule marks them again without paying twice.
 */
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import type { AddressInfo } from "node:net";
import { Boussole } from "../src/boussole.ts";
import { brainOf } from "../src/brain/choose.ts";
import { Meter } from "../src/brain/meter.ts";
import { readConfig } from "../src/config.ts";
import type { AssistantResponse } from "../src/contract.ts";
import { Catalog, type Item } from "../src/knowledge/catalog.ts";
import { readPlaces } from "../src/knowledge/map.ts";
import { readTraditions } from "../src/knowledge/traditions.ts";
import { ALL_CASES, CASES, type Case, FATIMA_CASES } from "./exam-cases.ts";
import { type Answer, better, type Marks, mark, summary } from "./exam-marks.ts";
import { createMockApi } from "./mock-api.ts";

const DIR = `${import.meta.dirname}/../data/exam`;
const fileOf = (name: string) => `${DIR}/${name.replace(/[^\w.-]/g, "_")}.json`;
const read = (name: string): Record<string, Answer> => (existsSync(fileOf(name)) ? JSON.parse(readFileSync(fileOf(name), "utf8")) : {});

const api = createMockApi();
await new Promise<void>((done) => api.listen(0, "127.0.0.1", done));
const base = process.env.EXAM_API || `http://127.0.0.1:${(api.address() as AddressInfo).port}`;
const catalog = new Catalog(base, 3_600_000);
const items: Item[] = await catalog.all();
const REAL = `${import.meta.dirname}/../data/training/real-cases.json`;
const fatimaCases: Case[] = [...(process.argv[2] === "all" ? ALL_CASES : []), ...FATIMA_CASES, ...(existsSync(REAL) ? JSON.parse(readFileSync(REAL, "utf8")) as Case[] : [])];
const marksOf = (answers: Record<string, Answer>): Marks[] =>
  [...CASES, ...fatimaCases].flatMap((c) => (answers[c.id] ? mark(c, answers[c.id]!, items) : []));

const [first, ...rest] = process.argv.slice(2);
if (first === "compare") {
  const [a, b] = rest.map((name) => marksOf(read(name)));
  if (!a?.length || !b?.length) throw new Error("Usage: npm run exam -- compare <model a> <model b>, both already examined");
  const verdict = better(a, b);
  console.info(`${rest[0]}\n${summary(a)}\n\n${rest[1]}\n${summary(b)}\n\n${verdict.length === 0 ? `${rest[1]} may replace ${rest[0]}` : `${rest[0]} stays:\n- ${verdict.join("\n- ")}`}`);
} else {
  const config = readConfig({ ...process.env, API_BASE_URL: base, AI_WEBHOOK_SECRET: "x".repeat(32) });
  const traditions = `${import.meta.dirname}/../data/traditions.json`;
  const fatima = first === "fatima" || first === "all";
  const boussole = new Boussole(brainOf(config), catalog, readTraditions(existsSync(traditions) ? traditions : null), undefined, fatima ? readPlaces() : []);
  const file = fatima ? `${config.model}-fatima` : config.model;
  const answers = read(file);

  const ask = async (c: Case): Promise<Answer> => {
    const meter = new Meter();
    const started = Date.now();
    const once = async (message: string, before?: AssistantResponse) => {
      const at = Date.now();
      const response = await boussole.answer({
        requestId: "exam", conversationId: c.id, clientId: "exam", message,
        history: before ? [{ role: "user", content: c.message }, { role: "assistant", content: before.reply }] : [],
        lastItinerary: before?.itinerary ?? null,
      }, AbortSignal.timeout(config.answerTimeoutMs), meter);
      return { response, ms: Date.now() - at };
    };
    try {
      const { response, ms } = await once(c.message);
      const then = c.then && response.itinerary ? await once(c.then.message, response) : undefined;
      return { ms: Math.max(ms, then?.ms ?? 0), used: String(meter), response, ...(then ? { then: then.response } : {}) };
    } catch (e) {
      return { ms: Date.now() - started, used: String(meter), error: e instanceof Error ? `${e.name}: ${e.message.slice(0, 200)}` : "?" };
    }
  };

  const wanted = Number(fatima ? CASES.length : first ?? CASES.length);
  // Spread: one of every few, so that a short run meets each language and the traps.
  const step = CASES.length / Math.min(wanted, CASES.length);
  const queue = (fatima ? fatimaCases.filter((c) => rest.length === 0 || rest.includes(c.id)) : Array.from({ length: Math.min(wanted, CASES.length) }, (_, i) => CASES[Math.floor(i * step)]!)).filter((c) => !answers[c.id]);
  console.info(`${config.model}: ${queue.length} requests to ask, ${Object.keys(answers).length} already answered`);
  mkdirSync(DIR, { recursive: true });
  await Promise.all(Array.from({ length: 16 }, async () => {
    for (let c = queue.shift(); c; c = queue.shift()) {
      const answer = await ask(c);
      // Cut by the quota or the network: not the model's fault, asked again next time.
      if (/answered (4|5)\d\d|fetch failed/.test(answer.error ?? "")) console.warn(`${c.id}: ${answer.error}`);
      else answers[c.id] = answer;
      writeFileSync(fileOf(file), JSON.stringify(answers, null, 1));
    }
  }));
  const marks = marksOf(answers);
  console.info(`\n${summary(marks)}\n`);
  if (fatima) for (const c of fatimaCases.filter((c) => answers[c.id])) {
    const a = answers[c.id];
    console.info(`\n### ${c.id} (${c.lang}, ${a?.ms} ms, ${a?.used})\n> ${c.message}\n${a?.response?.reply ?? a?.error}`);
    for (const [i, d] of (a?.response?.itinerary?.days ?? []).entries()) console.info(`  J${i + 1} ${d.city} (${d.note}): ${d.stops.map((s) => `${s.time ?? ""} ${s.title ?? items.find((x) => x.id === s.refId)?.name} [${s.note ?? ""}]`).join(" / ")}`);
  }
  for (const m of marks.filter((m) => m.faults.length > 0)) console.info(`${m.id}: ${m.faults.join(" ; ")}`);
}
api.close();
