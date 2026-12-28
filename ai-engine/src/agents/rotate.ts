import { createHash } from "node:crypto";

/**
 * An order that owes nothing to fame, ratings, the alphabet or who came first: drawn from the conversation, so that every entry gets its
 * turn and the same conversation always sees the same ones. Without a conversation (a test), the order stays as given.
 */
export function rotated<T>(entries: T[], idOf: (entry: T) => string, seed: string): T[] {
  if (!seed) return entries;
  return entries.map((entry) => ({ entry, draw: createHash("sha256").update(`${seed}\n${idOf(entry)}`).digest("hex") }))
    .sort((a, b) => (a.draw < b.draw ? -1 : 1)).map(({ entry }) => entry);
}
