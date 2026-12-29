import type { Brain, Conversation, Desire, Quest, QuestInput } from "./brain.ts";
import type { Meter } from "./meter.ts";

/** Two models: the second answers when the first cannot, so that a used-up quota does not silence Fatima. */
export class BackupBrain implements Brain {
  readonly name: string;
  private readonly first: Brain;
  private readonly second: Brain;

  constructor(first: Brain, second: Brain) {
    this.first = first;
    this.second = second;
    this.name = `${first.name}, with a backup`;
  }

  readDesire(conversation: Conversation, today: string, signal: AbortSignal, meter: Meter): Promise<Desire> {
    return this.either(signal, (brain) => brain.readDesire(conversation, today, signal, meter));
  }

  traceQuest(input: QuestInput, signal: AbortSignal, meter: Meter): Promise<Quest> {
    return this.either(signal, (brain) => brain.traceQuest(input, signal, meter));
  }

  private async either<T>(signal: AbortSignal, ask: (brain: Brain) => Promise<T>): Promise<T> {
    try {
      return await ask(this.first);
    } catch (error) {
      // Too late for anyone: the traveller already has an answer, or an error.
      if (signal.aborted) throw error;
      // The schemas' errors quote the model's text, which can repeat the traveller's.
      console.warn(`The backup model is asked: ${error instanceof Error && error.constructor === Error ? error.message : "no usable answer"}`);
      return ask(this.second);
    }
  }
}
