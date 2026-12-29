/**
 * Dollars per million tokens: input, output, cache read, five-minute cache write.
 * From platform.claude.com/docs/en/about-claude/pricing on 2026-12-28; the fallback's models are here too.
 * Qwen: alibabacloud.com/help/en/model-studio/model-pricing on 2026-12-29, Singapore (Frankfurt costs a little less); a cache read
 * is counted at a twentieth of the input and a write at five quarters, as for qwen4-35b-a3b.
 */
const PRICES: Record<string, readonly [input: number, output: number, cacheRead: number, cacheWrite: number]> = {
  "claude-opus-5-6": [4, 20, 0.2, 5],
  "claude-opus-5-5": [4, 20, 0.2, 5],
  "claude-opus-5": [5, 25, 0.5, 6.25],
  "claude-opus-4-8": [5, 25, 0.5, 6.25],
  "claude-sonnet-5-6": [2, 10, 0.1, 2.5],
  "claude-sonnet-5-5": [2, 10, 0.1, 2.5],
  "claude-sonnet-5": [2, 10, 0.2, 2.5],
  "qwen4-max": [1.5, 4.5, 0.075, 1.875],
  "qwen3.8-max": [2, 6, 0.1, 2.5],
  "qwen4-35b-a3b": [0.06, 0.36, 0.003, 0.075],
};

export interface Tokens { input: number; output: number; cacheRead?: number; cacheWrite?: number }

/** What one answer used: figures only, so that the log can hold it. */
export class Meter {
  private input = 0;
  private output = 0;
  private cached = 0;
  private usd = 0;
  private priced = true;
  private readonly left = new Map<string, number>();

  /** `model` null: our own machine, paid by the hour and not by the token. */
  add(model: string | null, { input, output, cacheRead = 0, cacheWrite = 0 }: Tokens): void {
    this.input += input + cacheRead + cacheWrite;
    this.output += output;
    this.cached += cacheRead;
    const price = model === null ? undefined : PRICES[model];
    if (price) this.usd += (input * price[0] + output * price[1] + cacheRead * price[2] + cacheWrite * price[3]) / 1_000_000;
    else this.priced = false;
  }

  /** Sentences that a check took out of an answer: its name and how many, never the words. */
  dropped(check: string, count: number): void {
    if (count > 0) this.left.set(check, (this.left.get(check) ?? 0) + count);
  }

  /** An unknown price is said, never counted as zero. */
  toString(): string {
    return `in=${this.input} out=${this.output}${this.cached ? ` cached=${this.cached}` : ""} usd=${this.priced ? this.usd.toFixed(4) : "unknown"}${this.left.size ? ` dropped=${[...this.left].map(([check, n]) => `${check}:${n}`).join(",")}` : ""}`;
  }
}
