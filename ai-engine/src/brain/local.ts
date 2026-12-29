import { z } from "zod";
import { type Brain, type Conversation, Desire, Quest, type QuestInput } from "./brain.ts";
import { Meter } from "./meter.ts";
import { DESIRE_PROMPT, QUEST_PROMPT, questContext, turnsOf } from "./prompts.ts";

const Completion = z.object({
  choices: z.array(z.object({ finish_reason: z.string().nullable(), message: z.object({ content: z.string().nullable() }) })).min(1),
  usage: z.object({
    prompt_tokens: z.number(), completion_tokens: z.number(),
    prompt_tokens_details: z.object({ cached_tokens: z.number().nullish(), cache_write_tokens: z.number().nullish() }).nullish(),
  }).nullish(),
});

class Unusable extends Error {}

/** An open model on our own machine, behind the chat API that llama.cpp, Ollama, LM Studio and vLLM share. */
export class LocalBrain implements Brain {
  readonly name: string = "local";
  protected readonly url: string;
  protected readonly model: string;

  constructor(baseUrl: string, model: string) {
    this.url = `${baseUrl}/v1/chat/completions`;
    this.model = model;
  }

  readDesire(conversation: Conversation, today: string, signal: AbortSignal, meter = new Meter()): Promise<Desire> {
    return this.ask(DESIRE_PROMPT, conversation, `Today is ${today}.`, Desire, 600, signal, meter);
  }

  traceQuest(input: QuestInput, signal: AbortSignal, meter = new Meter()): Promise<Quest> {
    return this.ask(QUEST_PROMPT, input.conversation, questContext(input), Quest, 4_000, signal, meter);
  }

  /** What differs from one server to another: the headers, and how the answer's format is asked. */
  protected request(system: string, name: string, schema: object): { headers: Record<string, string>; system: unknown; body: object } {
    return {
      headers: {},
      system,
      body: {
        response_format: { type: "json_schema", json_schema: { name, strict: true, schema } },
        // Small models think for minutes on a laptop.
        chat_template_kwargs: { enable_thinking: false },
      },
    };
  }

  /** Null: paid by the hour, not by the token. */
  protected pricedAs(): string | null {
    return null;
  }

  /** A model sometimes repeats itself until it is cut, or breaks its JSON: asked again, once, it answers. A refusal of the server is not asked again. */
  private async ask<S extends z.ZodType>(system: string, conversation: Conversation, context: string,
      schema: S, maxTokens: number, signal: AbortSignal, meter: Meter): Promise<z.infer<S>> {
    try {
      return await this.askOnce(system, conversation, context, schema, maxTokens, signal, meter);
    } catch (e) {
      if (signal.aborted || !(e instanceof Unusable || e instanceof SyntaxError || e instanceof z.ZodError)) throw e;
      return this.askOnce(system, conversation, context, schema, maxTokens, signal, meter);
    }
  }

  private async askOnce<S extends z.ZodType>(system: string, { message, history }: Conversation, context: string,
      schema: S, maxTokens: number, signal: AbortSignal, meter: Meter): Promise<z.infer<S>> {
    const request = this.request(system, "answer", z.toJSONSchema(schema));
    const res = await fetch(this.url, {
      method: "POST",
      headers: { ...request.headers, "content-type": "application/json" },
      signal,
      body: JSON.stringify({
        model: this.model,
        messages: [{ role: "system", content: request.system }, ...turnsOf(history), { role: "user", content: `${context}\n\nThe traveller's message:\n${message}` }],
        max_tokens: maxTokens,
        temperature: 0.3,
        ...request.body,
      }),
    });
    if (!res.ok) throw new Error(`The ${this.name} model answered ${res.status}`);
    const { choices: [choice], usage } = Completion.parse(await res.json());
    const cacheRead = usage?.prompt_tokens_details?.cached_tokens ?? 0;
    const cacheWrite = usage?.prompt_tokens_details?.cache_write_tokens ?? 0;
    meter.add(this.pricedAs(), { input: (usage?.prompt_tokens ?? 0) - cacheRead - cacheWrite, output: usage?.completion_tokens ?? 0, cacheRead, cacheWrite });
    if (choice!.finish_reason !== "stop") throw new Unusable(`The ${this.name} model gave no usable answer (${choice!.finish_reason})`);
    return schema.parse(JSON.parse(choice!.message.content ?? ""));
  }
}
