/**
 * `npm run trial`: five requests of the map and the catalogue, asked in turn to the model of `.env`, with what each one used. About
 * 25,000 tokens. The last lines, after RECORDS, are entries for the training notebook, still to be read by a person.
 */
import { Boussole } from "../src/boussole.ts";
import type { Brain, Desire, Quest } from "../src/brain/brain.ts";
import { brainOf } from "../src/brain/choose.ts";
import { Meter } from "../src/brain/meter.ts";
import { readConfig } from "../src/config.ts";
import { Catalog } from "../src/knowledge/catalog.ts";
import { readMap } from "../src/knowledge/map.ts";
import type { Entry } from "./notebook.ts";

const ASKED = [
  "Où changer des euros près de l'hôtel Tazi à Marrakech ?",
  "Je cherche un restaurant pour ce soir à Fès",
  "fin nqder nkhrej blil f marrakech, bghit chi blassa fiha lmousi9a",
  "Je veux absolument voir la place Jemaa el-Fna, c'est comment ?",
  "Je voudrais rencontrer un artisan qui travaille le cuir à Fès",
];
const config = readConfig({ ...process.env, AI_WEBHOOK_SECRET: "x".repeat(32) });
const model = brainOf(config);
const records: Entry[] = [];
for (const [i, say] of ASKED.entries()) {
  let desire: Desire | undefined, quest: Quest | undefined;
  const calls: string[] = [];
  const counted = async <T>(what: string, meter: Meter, call: (own: Meter) => Promise<T>): Promise<T> => {
    const own = new Meter();
    try { return await call(own); } finally { calls.push(`${what} ${own}`); void meter; }
  };
  const brain: Brain = {
    name: model.name,
    readDesire: async (c, today, signal, meter) => (desire = await counted("reads", meter, (own) => model.readDesire(c, today, signal, own))),
    traceQuest: async (input, signal, meter) => (quest = await counted("answers", meter, (own) => model.traceQuest(input, signal, own))),
  };
  const started = Date.now();
  try {
    const answer = await new Boussole(brain, new Catalog(config.apiBaseUrl, 3_600_000), [], undefined, readMap()).answer(
      { requestId: "trial", conversationId: `trial-${i}`, clientId: "trial", message: say, history: [], lastItinerary: null }, AbortSignal.timeout(config.answerTimeoutMs));
    console.info(`\n${i + 1}. ${say}\n   needs=${desire!.needs} cities=${desire!.cities} intent=${desire!.intent} language=${desire!.language} ${Date.now() - started}ms\n   ${calls.join(" | ")}\n   < ${answer.reply.replace(/\n+/g, "\n     ")}\n   sources: ${answer.sources.join(" ; ")}\n   raw: ${quest!.reply}`);
    records.push({ status: "simulated", say, reply: answer.reply, desire, quest });
  } catch (error) {
    console.info(`\n${i + 1}. ${say}\n   FAILED ${String(error).slice(0, 200)}\n   ${calls.join(" | ")}`);
  }
}
console.info(`\nRECORDS\n${records.map((r) => JSON.stringify(r)).join("\n")}`);
