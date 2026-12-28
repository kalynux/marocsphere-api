/** `npm run chat -- "5 jours calmes depuis Marrakech"`: one message to the engine of `npm run dev`. */
import type { AssistantResponse } from "../src/contract.ts";
import { LISTS } from "./mock-api.ts";

const message = process.argv.slice(2).join(" ") || "Un itinéraire calme de 3 jours à Marrakech";
const res = await fetch(process.env.ENGINE_URL ?? "http://127.0.0.1:8090/webhook/assistant", {
  method: "POST",
  headers: {
    "content-type": "application/json",
    "x-webhook-secret": process.env.AI_WEBHOOK_SECRET || "local-development-secret-not-for-a-server",
  },
  body: JSON.stringify({ requestId: "local", conversationId: "local", clientId: "local", message, history: [] }),
});
if (!res.ok) throw new Error(`HTTP ${res.status} ${await res.text()}`);
const answer = await res.json() as AssistantResponse;
const names = new Map((Object.values(LISTS).flat() as { id: string; name?: string; title?: string; firstName?: string; lastName?: string }[])
  .map((e) => [e.id, e.name ?? e.title ?? `${e.firstName} ${e.lastName}`]));
console.log(`${answer.reply}\n`);
answer.itinerary?.days.forEach((d, i) => {
  console.log(`— ${i + 1}. ${d.city ?? ""}${d.note ? ` : ${d.note}` : ""}`);
  for (const s of d.stops) console.log(`   ${s.time}  ${s.title ?? names.get(s.refId!) ?? s.refId} [${s.kind}]${s.note ? `\n          ${s.note}` : ""}`);
});
console.log(`\nSources: ${answer.sources.join(" ; ")}`);
