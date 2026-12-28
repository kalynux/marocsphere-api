import Anthropic from "@anthropic-ai/sdk";
import { betaZodOutputFormat } from "@anthropic-ai/sdk/helpers/beta/zod";
import type { z } from "zod";
import { type Brain, type Conversation, Desire, Quest, type QuestInput } from "./brain.ts";
import { Meter } from "./meter.ts";
import { DESIRE_PROMPT, QUEST_PROMPT, questContext, turnsOf } from "./prompts.ts";

/** Claude through the Messages API. */
export class ClaudeBrain implements Brain {
  readonly name = "claude";
  private readonly client: Anthropic;
  private readonly model: string;

  constructor(model: string, client = new Anthropic({ maxRetries: 1 })) {
    this.model = model;
    this.client = client;
  }

  readDesire(conversation: Conversation, today: string, signal: AbortSignal, meter = new Meter()): Promise<Desire> {
    return this.ask(DESIRE_PROMPT, conversation, `Today is ${today}.`, Desire, "low", signal, meter);
  }

  traceQuest(input: QuestInput, signal: AbortSignal, meter = new Meter()): Promise<Quest> {
    return this.ask(QUEST_PROMPT, input.conversation, questContext(input), Quest, "medium", signal, meter);
  }

  private async ask<S extends z.ZodType>(system: string, { message, history }: Conversation, context: string,
      schema: S, effort: "low" | "medium", signal: AbortSignal, meter: Meter): Promise<z.infer<S>> {
    // Not `parse`: it throws on an answer that cannot be read, and its tokens would never be counted.
    const response = await this.client.beta.messages.create({
      model: this.model,
      max_tokens: 16_000,
      system,
      messages: [
        ...turnsOf(history),
        { role: "user", content: [{ type: "text", text: context }, { type: "text", text: message }] },
      ],
      output_config: { effort, format: betaZodOutputFormat(schema) },
      betas: ["server-side-fallback-2026-07-01"],
      fallbacks: "default",
    }, { signal });
    // After a refusal, the top-level counts are those of the last model only; `iterations` has every one.
    const { usage } = response;
    const runs = usage.iterations?.filter((r) => r.type === "message" || r.type === "fallback_message") ?? [];
    for (const run of runs.length > 0 ? runs : [{ ...usage, model: response.model }]) {
      meter.add(run.model ?? response.model, {
        input: run.input_tokens, output: run.output_tokens,
        cacheRead: run.cache_read_input_tokens ?? 0, cacheWrite: run.cache_creation_input_tokens ?? 0,
      });
    }
    if (response.stop_reason !== "end_turn") throw new Error(`The model gave no usable answer (${response.stop_reason})`);
    return schema.parse(JSON.parse(response.content.map((b) => (b.type === "text" ? b.text : "")).join("")));
  }
}
