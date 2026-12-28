/**
 * `npm run dialogues`: conversations in darija written the way people write it, asked to the model of `.env`. What it understood
 * and answered is printed, for a person to judge; the city, the intent and the language are checked. About 60,000 tokens.
 * The first dialogue is a real failure of 2026-12-28: distance for "how is", Fès for Marrakech, darija for a French message.
 */
import type { AddressInfo } from "node:net";
import { Boussole } from "../src/boussole.ts";
import type { Brain, Desire } from "../src/brain/brain.ts";
import { brainOf } from "../src/brain/choose.ts";
import { readConfig } from "../src/config.ts";
import type { AssistantRequest, AssistantResponse } from "../src/contract.ts";
import { Catalog } from "../src/knowledge/catalog.ts";
import { readMap } from "../src/knowledge/map.ts";
import { createMockApi } from "./mock-api.ts";

interface Turn {
  say: string;
  language: Desire["language"];
  city?: string;
  /** What the French restatement must hold: the proof that it was understood. */
  means: RegExp;
}
const t = (say: string, language: Desire["language"], means: RegExp, city?: string): Turn => ({ say, language, means, ...(city ? { city } : {}) });

const DIALOGUES: Turn[][] = [
  [
    t("Bonjour, que voir a Fes en une journee ?", "fr", /F[èe]s/, "Fès"),
    t("KIF DAIRA MRRAKESH F LBERD", "darija", /froid|hiver/i, "Marrakech"),
    t("BGHITEK TWERINI FIN NMCHI ANA O SAHBTI BLIL ? POUR SOIR22 ZWINA", "darija", /soir|nuit/i, "Marrakech"),
    t("HAD L3CHIA WACH KAINA CHI HAFLA WLA BRNAMAJ WWZININ", "darija", /f[êe]te|soir[ée]e|concert/i, "Marrakech"),
    t("JE VEUX QUE TU LE DIRIGE DANS LES ANCIENNES MEDINA A MARRAKECH POUR FAIRE LE CHANGE DE MES EUROS", "fr", /euros|change/i, "Marrakech"),
  ],
  // Words that the instructions do not explain: they show whether it reads darija, or only the list.
  [
    t("salam khouya, 3afak chno mzyan ndir f chefchaouen m3a lwalida, rah kat3ya bzzaf", "darija", /fatigu/i, "Chefchaouen"),
    t("w ila tahet chta?", "darija", /pluie|pleu|pluv/i, "Chefchaouen"),
    t("safi, daba goul liya 3la rbat, wach tatste7e9 tzar?", "darija", /m[ée]rite|vaut/i, "Rabat"),
  ],
  [t("ma 3ndich lflous bzaf, wach nqder ntsara f fes b 200 dh", "darija", /promen|balad|visit/i, "Fès")],
  [t("واش كاين شي حاجة نديرو مع الدراري فمراكش الصباح", "darija", /enfants/i, "Marrakech")],
  [t("fach kaykon lmosm dyal lward?", "darija", /rose/i)],
  [t("tla9it m3a wa7ed lguide w ma3jebnich, 3tini chi wa7ed akhor f fes", "darija", /autre/i, "Fès")],
];

const api = createMockApi();
await new Promise<void>((done) => api.listen(0, "127.0.0.1", done));
const base = `http://127.0.0.1:${(api.address() as AddressInfo).port}`;
const config = readConfig({ ...process.env, API_BASE_URL: base, AI_WEBHOOK_SECRET: "x".repeat(32) });
const catalog = new Catalog(base, 3_600_000);

const talk = async (turns: Turn[], id: number): Promise<string[]> => {
  const out: string[] = [];
  let desire: Desire | undefined;
  const model = brainOf(config);
  const brain: Brain = {
    name: model.name,
    readDesire: async (...a) => (desire = await model.readDesire(...a)),
    traceQuest: (...a) => model.traceQuest(...a),
  };
  const boussole = new Boussole(brain, catalog, [], undefined, readMap());
  const history: AssistantRequest["history"] = [];
  let last: AssistantResponse["itinerary"] | null = null;
  for (const turn of turns) {
    const answer: AssistantResponse = await boussole.answer(
      { requestId: "dialogue", conversationId: `d${id}`, clientId: "dialogue", message: turn.say, history: [...history], lastItinerary: last ?? null },
      AbortSignal.timeout(config.answerTimeoutMs));
    const d = desire!;
    const faults = [
      !turn.means.test(d.restated) && "misread",
      d.language !== turn.language && `language ${d.language}`,
      turn.city && !d.cities.includes(turn.city) && `cities ${d.cities.join(", ") || "none"}`,
    ].filter(Boolean);
    out.push(`${faults.length ? "FAULT " + faults.join(" ; ") : "ok"}\n  > ${turn.say}\n  = ${d.restated}\n  < ${answer.reply.replace(/\n+/g, "\n    ")}`);
    history.push({ role: "user", content: turn.say }, { role: "assistant", content: answer.reply });
    last = answer.itinerary ?? last;
  }
  return out;
};
const all = (await Promise.all(DIALOGUES.map((d, i) => talk(d, i).catch((e: unknown) => [`FAULT ${String(e).slice(0, 200)}`])))).flat();
console.info(all.join("\n\n"));
console.info(`\n${all.filter((a) => a.startsWith("ok")).length} of ${DIALOGUES.flat().length} understood`);
api.close();
