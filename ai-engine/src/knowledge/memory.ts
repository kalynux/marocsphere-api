import { createHash } from "node:crypto";
import type { Desire, Quest } from "../brain/brain.ts";
import type { AssistantRequest, AssistantResponse } from "../contract.ts";
import type { Item } from "./catalog.ts";

const DAY_MS = 86_400_000;
const MAX_MESSAGE = 200;

/**
 * Answers to general questions ("what should I wear in winter?"), given again without asking the model. Kept in the engine's own
 * memory and never on disk: a message may be personal, so it is held as a fingerprint, a week at most, and a restart forgets all.
 */
export class AnswerMemory {
  private readonly answers = new Map<string, { answer: AssistantResponse; until: number }>();
  private readonly max: number;
  private readonly ttlMs: number;

  constructor(max = 500, ttlMs = 7 * DAY_MS) {
    this.max = max;
    this.ttlMs = ttlMs;
  }

  /** Not a question that follows from a conversation, nor one long enough to tell a personal story. */
  shareable({ message, history, lastItinerary }: AssistantRequest): boolean {
    return !(history.length > 0 || lastItinerary || message.length > MAX_MESSAGE);
  }

  /** The day counts ("this evening"), and so does the catalogue: "we have nothing in Safi" is no longer true once we have. */
  key(request: AssistantRequest, items: Item[], today: string): string | null {
    if (!this.shareable(request)) return null;
    const { message } = request;
    const asked = message.normalize("NFC").toLowerCase().replace(/[\s?!.…؟]+/gu, " ").trim();
    return createHash("sha256").update(JSON.stringify([asked, today, items])).digest("hex");
  }

  get(key: string | null, now: number): AssistantResponse | null {
    const found = key === null ? undefined : this.answers.get(key);
    if (!found || found.until <= now) return null;
    return structuredClone(found.answer);
  }

  /** `shown`: the names the model was shown. An answer that names a place is never kept: everyone would be sent to the same ones. */
  keep(key: string | null, answer: AssistantResponse, desire: Desire, quest: Quest, now: number): void {
    const general = (desire.intent === "question" || desire.intent === "other") && desire.needs.length === 0 && desire.startDate === null;
    if (key === null || !general || answer.itinerary || quest.itinerary || quest.names.length > 0 || quest.used.some((k) => !/^[TFH]/.test(k))
      || answer.links?.some((l) => l.kind !== "PAGE")
      || answer.sources.some((s) => /^(MarocSphere|OpenStreetMap|Overture Maps) · /.test(s))) return;
    this.answers.delete(key);
    this.answers.set(key, { answer: structuredClone(answer), until: now + this.ttlMs });
    if (this.answers.size > this.max) this.answers.delete(this.answers.keys().next().value!);
  }
}
