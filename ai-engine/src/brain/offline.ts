import { nameKey } from "../text.ts";
import { TOWNS } from "../knowledge/places.ts";
import type { Brain, Conversation, Desire, Quest, QuestInput } from "./brain.ts";

/**
 * No model, no key, no network: simple word rules, to work on everything around the model.
 * It understands little and says so; production refuses it.
 */
export class OfflineBrain implements Brain {
  readonly name = "offline";

  async readDesire({ message, history }: Conversation): Promise<Desire> {
    const said = [...history.filter((t) => t.role === "user").map((t) => t.content), message];
    const lower = message.toLowerCase();
    const days = said.map((t) => /(\d{1,2})\s*(?:jours?|days?|d[ií]as?)/i.exec(t)?.[1]).findLast(Boolean);
    const key = nameKey(said.join(" "));
    const cities = TOWNS.filter((c) => key.includes(nameKey(c)));
    const plan = /itin[ée]raire|itinerary|jours?\b|days?\b|circuit|programme|voyage|\btrip\b/.test(lower);
    return {
      intent: plan ? "itinerary" : "recommendation",
      changesTrip: false,
      language: /\b(the|days?|what|trip|want|in)\b/.test(lower) ? "en" : "fr",
      cities,
      restated: message,
      openToOtherCities: cities.length === 0 || /depuis|from|autour|around/.test(lower),
      days: days ? Number(days) : null,
      startDate: /\b\d{4}-\d{2}-\d{2}\b/.exec(message)?.[0] ?? null,
      pace: /calme|calm|tranquille|repos|slow|quiet/.test(lower) ? "slow" : "normal",
      topics: [],
      needs: [],
      practical: [],
      pages: [],
      danger: "none",
      underlying: null,
    };
  }

  async traceQuest({ desire, catalog, together }: QuestInput): Promise<Quest> {
    const fr = desire.language !== "en";
    const joined = together.split("\n").filter(Boolean).map((line) => line.split(" | "));
    if (desire.intent !== "itinerary" && (desire.needs.includes("departures") || desire.needs.includes("community")) && joined.length > 0) {
      return {
        reply: `${fr ? "[Mode hors ligne] À rejoindre :" : "[Offline mode] To join:"} ${joined.map(([, , title, city]) => `${title} (${city})`).join(", ")}`,
        used: joined.map(([key = ""]) => key), names: joined.map(([, , title = ""]) => title), itinerary: null,
      };
    }
    const entries = catalog.split("\n").filter(Boolean).map((line) => {
      const [key = "", , name = "", city = ""] = line.split(" | ");
      return { key, name, city };
    });
    if (desire.intent !== "itinerary") {
      const some = entries.slice(0, 5);
      return {
        reply: `${fr ? "[Mode hors ligne] Dans le catalogue vérifié :" : "[Offline mode] In the verified catalogue:"} ${some.map((e) => `${e.name} (${e.city})`).join(", ") || "—"}`,
        used: some.map((e) => e.key),
        names: some.map((e) => e.name),
        itinerary: null,
      };
    }
    const cities = [...new Set(entries.map((e) => e.city))];
    const count = desire.days ?? 2;
    const perDay = desire.pace === "slow" ? 2 : 4;
    const left = new Map(cities.map((c) => [c, entries.filter((e) => e.city === c)]));
    const days = Array.from({ length: Math.min(count, 30) }, (_, i) => {
      const city = cities.find((c) => left.get(c)!.length > 0) ?? cities.at(i % (cities.length || 1)) ?? "";
      const taken = left.get(city)?.splice(0, perDay) ?? [];
      return {
        city,
        note: null,
        stops: [
          ...taken.map((e, n) => ({ key: e.key, title: null, moment: n < perDay / 2 ? "morning" as const : "afternoon" as const, note: null })),
          { key: null, title: fr ? "Thé à la menthe et temps libre" : "Mint tea and free time", moment: "evening" as const, note: null },
        ],
      };
    });
    return {
      reply: fr ? "[Mode hors ligne] Voici un itinéraire construit avec le catalogue vérifié, sans modèle d'IA."
        : "[Offline mode] Here is an itinerary built from the verified catalogue, without an AI model.",
      used: [],
      names: [],
      itinerary: { title: fr ? `${count} jours au Maroc` : `${count} days in Morocco`, notes: null, days },
    };
  }
}
