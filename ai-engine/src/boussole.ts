import { describe, shortlist, toldProducts, usedItems, withoutInventedPrices, withoutInventedTimes, withoutKeys, withoutOtherGuides, withoutStrayScripts } from "./agents/authentic.ts";
import { languageOf } from "./agents/language.ts";
import { withoutFalseNearness } from "./agents/nearness.ts";
import { withoutUnknownNames } from "./agents/names.ts";
import { pointsOf } from "./agents/points.ts";
import { withSaidNeeds } from "./agents/needs.ts";
import { optimise } from "./agents/optimise.ts";
import { continued, describeTrip, placesOf } from "./agents/revise.ts";
import { tripFooter, words } from "./agents/words.ts";
import type { Brain } from "./brain/brain.ts";
import { inLatin, toLatin } from "./brain/prompts.ts";
import { Meter } from "./brain/meter.ts";
import { describePlaces, findPlaces, forgotten, type MapPlace, toldPlaces, withMapList } from "./knowledge/map.ts";
import { type AssistantRequest, type AssistantResponse, LIMITS } from "./contract.ts";
import { type Catalog, isPlace } from "./knowledge/catalog.ts";
import { AnswerMemory } from "./knowledge/memory.ts";
import { describeTraditions, findTraditions, type Tradition } from "./knowledge/traditions.ts";

/** La Boussole: listens (A1), gathers what is verified (A4), traces and tells (A2, A5), makes it feasible (A3). */
export class Boussole {
  private readonly brain: Brain;
  private readonly catalog: Pick<Catalog, "all">;
  private readonly traditions: Tradition[];
  private readonly now: () => Date;
  private readonly map: MapPlace[];
  private readonly memory = new AnswerMemory();

  constructor(brain: Brain, catalog: Pick<Catalog, "all">, traditions: Tradition[] = [], now: () => Date = () => new Date(), map: MapPlace[] = []) {
    this.brain = brain;
    this.catalog = catalog;
    this.traditions = traditions;
    this.now = now;
    this.map = map;
  }

  async answer(request: AssistantRequest, signal: AbortSignal, meter = new Meter()): Promise<AssistantResponse> {
    const { message, history } = request;
    const last = request.lastItinerary ?? null;
    const conversation = { message, history };
    // en-CA writes yyyy-MM-dd.
    const now = this.now();
    const today = now.toLocaleDateString("en-CA", { timeZone: "Africa/Casablanca" });
    const listen = () => this.brain.readDesire(conversation, today, signal, meter);
    // An answer already given needs no model; when there can be none, the model starts while the catalogue is read.
    const early = this.memory.shareable(request) ? null : listen();
    const [items] = await Promise.all([this.catalog.all(), early]);
    const key = this.memory.key(request, items, today);
    const known = this.memory.get(key, now.getTime());
    if (known) return known;
    const read = await (early ?? listen());
    const desire = withSaidNeeds(continued({ ...read, language: languageOf(message, read.language) }, last), message);
    const list = shortlist(items, desire, placesOf(last), request.conversationId, message);
    const traditions = findTraditions(this.traditions, [message, ...desire.topics].join(" "));
    const places = findPlaces(this.map, items, desire, message, request.conversationId);
    const quest = await this.brain.traceQuest(
      { conversation, desire, catalog: describe(list), traditions: describeTraditions(traditions), places: describePlaces(places, items), currentTrip: describeTrip(last, list), today },
      signal, meter);

    const said = [message, ...history.filter((t) => t.role === "user").map((t) => t.content)].join("\n");
    const latinDarija = desire.language === "darija" && inLatin(message);
    const checked = (text: string) => {
      const clean = withoutOtherGuides(withoutStrayScripts(text, desire.language), said);
      const shown = withoutKeys(latinDarija ? toLatin(clean) : clean);
      const near = withoutFalseNearness(shown, items, message);
      return withoutUnknownNames(withoutInventedTimes(withoutInventedPrices(near, list, said), said), quest.names, list.values(), said, [...traditions.values(), ...places.values()]);
    };
    const trip = optimise(quest, list, desire, today, checked);
    const reply = checked(quest.reply);
    if (quest.itinerary && !trip) {
      return { reply: words(desire.language, inLatin(message)).none, sources: [], intent: desire.intent };
    }
    const named = toldPlaces(places, quest.used, reply);
    const told = named.length > 0 || trip ? named : forgotten(places);
    if (!reply && !trip && told.length === 0) throw new Error("Nothing was left of the reply once checked");
    const products = toldProducts(quest.used, reply, list);
    const used = [...new Set([...usedItems({ ...quest, itinerary: null }, list).filter(isPlace), ...products])];
    const answer: AssistantResponse = {
      reply: [withMapList(reply, told, items, words(desire.language, inLatin(message))),
        ...(told.length > 0 ? [words(desire.language, inLatin(message)).fromMap] : []),
        ...(trip ? [tripFooter(trip.items, trip.unplaced, desire.language, inLatin(message))] : [])].filter(Boolean).join("\n\n"),
      sources: [...new Set([
        ...[...(trip?.items ?? []), ...used].map((i) => `MarocSphere · ${i.name} (${i.city})`),
        ...told.map((p) => `OpenStreetMap · ${p.name} (${p.city})`),
        ...quest.used.flatMap((k) => traditions.get(k) ?? []).map((t) => (t.source ? `${t.name} · ${new URL(t.source).hostname}` : t.name)),
      ])].slice(0, LIMITS.sources),
      intent: trip ? "itinerary" : desire.intent,
      ...(trip ? { itinerary: trip.itinerary } : {}),
      ...pointsOf(trip?.itinerary ?? null, used, told, items),
      ...(products.length > 0 ? { products: products.map((p) => p.id) } : {}),
    };
    this.memory.keep(key, answer, desire, quest, now.getTime());
    return answer;
  }
}
