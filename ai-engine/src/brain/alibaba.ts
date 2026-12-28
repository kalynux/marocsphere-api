import { LocalBrain } from "./local.ts";

/**
 * Qwen hosted by Alibaba Cloud (Model Studio), behind the same chat API. Our own check refuses an answer that does not follow
 * the schema. qwen4-35b-a3b can later run on our own machine; qwen4-max cannot, its weights are not public.
 */
export class AlibabaBrain extends LocalBrain {
  override readonly name = "alibaba";
  private readonly key: string;

  /** `baseUrl` ends with `/compatible-mode`. */
  constructor(baseUrl: string, model: string, key: string) {
    super(baseUrl, model);
    this.key = key;
  }

  protected override request(system: string, name: string, schema: object) {
    return {
      headers: { authorization: `Bearer ${this.key}` },
      // Kept ready for 5 minutes: read again at about a tenth of the price. Below 1 024 tokens, Alibaba ignores the mark.
      system: [{ type: "text", text: system, cache_control: { type: "ephemeral" } }],
      body: {
        // Documented for qwen4-max only; qwen4-35b-a3b follows it too (tried on 2026-12-28). Plain "json_object" ignored the schema.
        response_format: { type: "json_schema", json_schema: { name, strict: true, schema } },
        // Qwen4 thinks by default: too slow for the API's 60 s.
        enable_thinking: false,
      },
    };
  }

  protected override pricedAs(): string {
    return this.model;
  }
}
