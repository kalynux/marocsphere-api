import { describe, shortlist, toldProducts, usedItems, withoutInventedPrices, withoutInventedRoads, withoutNightCount, withoutWrongLegs, withoutInventedTimes, withoutKeys, withoutOtherGuides, withoutStrayScripts } from "./agents/authentic.ts";
import { isAttack, recites, refusal } from "./agents/attacks.ts";
import { languageOf } from "./agents/language.ts";
import { withoutFalseNearness } from "./agents/nearness.ts";
import { withoutUnknownNames } from "./agents/names.ts";
import { linksOf } from "./agents/links.ts";
import { pointsOf } from "./agents/points.ts";
import { withSaidNeeds } from "./agents/needs.ts";
import { optimise } from "./agents/optimise.ts";
import { FATIMA, withoutInventedPast } from "./agents/persona.ts";
import { believed, type Danger, EMERGENCY_SOURCES, emergencyCalls, mildlyIll, protect, speaksOfScams, troubleIn, withoutInventedNumbers } from "./agents/protection.ts";
import { continued, describeTrip, placesOf } from "./agents/revise.ts";
import { presentedBy, roadsOf, tripFooter, withAirportTaxi, words } from "./agents/words.ts";
import type { Brain, Desire } from "./brain/brain.ts";
import { inLatin, toLatin } from "./brain/prompts.ts";
import { Meter } from "./brain/meter.ts";
import { creditOf, describePlaces, eachNeed, findPlaces, forgotten, mapName, type MapPlace, toldPlaces, withMapList, withoutEmptyPromise, withTown } from "./knowledge/map.ts";
import { type AssistantRequest, type AssistantResponse, LIMITS } from "./contract.ts";
import { sentences } from "./text.ts";
import { type Catalog, isPlace } from "./knowledge/catalog.ts";
import { AnswerMemory } from "./knowledge/memory.ts";
import { type Community, describeGroups, describePages, pagesFor, toldGroups } from "./knowledge/platform.ts";
import { practicalFor } from "./knowledge/practical.ts";
import { describeDepartures, describePassport, describeTravelGroups, fitting, keyed, passportAsked, type Together, told as toldOf } from "./knowledge/together.ts";
import { teamPlaces } from "./knowledge/team.ts";
import { describeTraditions, findTraditions, type Tradition } from "./knowledge/traditions.ts";

/** La Boussole: listens (A1), gathers what is verified (A4), traces and tells (A2, A5), makes it feasible (A3). */
export class Boussole {
  private readonly brain: Brain;
  private readonly catalog: Pick<Catalog, "all">;
  private readonly traditions: Tradition[];
  private readonly now: () => Date;
  private readonly map: MapPlace[];
  private readonly community: Pick<Community, "groups"> | null;
  private readonly together: Together | null;
  private readonly memory = new AnswerMemory();

  constructor(brain: Brain, catalog: Pick<Catalog, "all">, traditions: Tradition[] = [], now: () => Date = () => new Date(), map: MapPlace[] = [], community: Pick<Community, "groups"> | null = null, together: Together | null = null) {
    this.brain = brain;
    this.catalog = catalog;
    this.traditions = traditions;
    this.now = now;
    this.map = map;
    this.community = community;
    this.together = together;
  }

  async answer(request: AssistantRequest, signal: AbortSignal, meter = new Meter()): Promise<AssistantResponse> {
    const { message, history } = request;
    const last = request.lastItinerary ?? null;
    // Without angle brackets, a message cannot pass for the catalogue or for the facts.
    const plain = (s: string) => s.replace(/[<>]/g, " ");
    const conversation = { message: plain(message), history: history.map((t) => ({ ...t, content: plain(t.content) })) };
    const help = (danger: Danger, language: Desire["language"]): AssistantResponse =>
      ({ reply: protect(danger, language, inLatin(message), message), sources: EMERGENCY_SOURCES, intent: "question" });
    // Before anything that can be slow or down.
    const trouble = troubleIn(message);
    if (trouble) return help(trouble.danger, trouble.language);
    if (isAttack(message)) return { reply: refusal(message), sources: [], intent: "other" };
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
    const ill = mildlyIll(read.danger, message);
    const desire = withSaidNeeds(continued({ ...read, language: languageOf(message, read.language), danger: ill ? "none" : believed(read.danger, message) }, last), message);
    const warn = desire.danger === "scam" || speaksOfScams(message);
    if (desire.danger !== "none" && desire.danger !== "scam") return help(desire.danger, desire.language);
    if (warn && desire.intent !== "itinerary") return help("scam", desire.language);
    const list = shortlist(items, desire, placesOf(last), request.conversationId, message);
    const traditions = findTraditions(this.traditions, [message, ...desire.topics].join(" "));
    const places = findPlaces(this.map, items, desire, message, request.conversationId);
    const travels = desire.intent === "itinerary" || desire.openToOtherCities || desire.practical.includes("road") || desire.practical.includes("desert");
    const team = teamPlaces([message, ...desire.topics].join(" "), desire.cities, desire.needs.includes("sight") || desire.practical.includes("tickets") || desire.practical.includes("prices"));
    const facts = practicalFor(desire.practical.includes("road") ? [...desire.practical, "train_bus"] : desire.practical, desire.cities, travels ? [...list.values()].map((i) => i.city) : [], today, desire.startDate, desire.intent === "itinerary", team);
    const pages = pagesFor(desire, message);
    const open = desire.needs.includes("community") && this.community ? await this.community.groups() : [];
    const groups = new Map(open.map((g, i) => [`C${i + 1}`, g]));
    const company = desire.needs.includes("community");
    const number = passportAsked(message);
    const [leaving, trips, object] = await Promise.all([
      this.together?.departures() ?? [],
      company || pages.includes("TRAVEL_GROUPS") ? this.together?.travelGroups() ?? [] : [],
      number === null ? null : this.together?.passport(number) ?? null,
    ]);
    const departures = keyed("D", fitting(leaving, desire, company || desire.needs.includes("departures") || pages.includes("DEPARTURES")));
    const travelGroups = keyed("V", fitting(trips, desire, true).slice(0, 3));
    const together = [describeDepartures(departures), describeTravelGroups(travelGroups)].filter(Boolean).join("\n");
    const passport = number === null ? "" : describePassport(object) || `No object has the passport number ${number} on MarocSphere`;
    const quest = await this.brain.traceQuest(
      { conversation, desire, catalog: describe(list), traditions: describeTraditions(traditions), places: describePlaces(places, items), practical: facts.text, groups: describeGroups(groups, desire.language), together, passport, platform: describePages(pages), currentTrip: describeTrip(last, list), today },
      signal, meter);

    const said = [message, ...history.filter((t) => t.role === "user").map((t) => t.content)].join("\n");
    // What was read for this question may be quoted like what the traveller wrote.
    const quotable = `${said}\n${facts.text}\n${describePages(pages)}\n${together}\n${passport}`;
    const latinDarija = desire.language === "darija" && inLatin(message);
    const checks: [name: string, check: (text: string) => string][] = [
      ["past", withoutInventedPast],
      ["phones", (t) => withoutInventedNumbers(t, said)],
      ["near", (t) => withoutFalseNearness(t, items, message)],
      ["prices", (t) => withoutInventedPrices(t, list, quotable)],
      ["times", (t) => withoutInventedTimes(t, quotable)],
      ["roads", (t) => withoutInventedRoads(t, quotable, list.values())],
      ["names", (t) => withoutUnknownNames(t, quest.names, list.values(), said, [...traditions.values(), ...places.values(), FATIMA, { name: facts.text }, { name: together }, { name: passport }, ...open.flatMap((g) => Object.values(g.name).map((name) => ({ name })))])],
    ];
    const checked = (text: string) => {
      const clean = withoutOtherGuides(withoutStrayScripts(text, desire.language), said);
      const shown = withoutKeys(latinDarija ? toLatin(clean) : clean);
      return checks.reduce((before, [name, check]) => {
        const after = check(before);
        meter.dropped(name, sentences(before).length - sentences(after).length);
        return after;
      }, shown);
    };
    const trip = optimise(quest, list, desire, today, checked);
    const towns = trip?.itinerary.days.flatMap((d) => d.city ?? []) ?? [];
    const reply = trip ? withoutNightCount(withoutWrongLegs(checked(quest.reply), towns), towns) : withAirportTaxi(checked(quest.reply), message, desire);
    if (quest.itinerary && !trip) {
      return { reply: words(desire.language, inLatin(message)).none, sources: [], intent: desire.intent };
    }
    const named = toldPlaces(places, quest.used, reply);
    const told = trip ? named : named.length > 0 ? eachNeed(places, named) : forgotten(places, quest.used.some((k) => facts.sources.has(k)));
    if (recites(quest.reply)) return { reply: refusal(message, desire.language), sources: [], intent: "other" };
    if (!reply && !trip && told.length === 0) throw new Error("Nothing was left of the reply once checked");
    const products = toldProducts(quest.used, reply, list);
    const used = [...new Set([...(trip?.items ?? []), ...usedItems({ ...quest, itinerary: null }, list).filter(isPlace), ...products])];
    const people = presentedBy(used, desire.language, inLatin(message));
    const answer: AssistantResponse = {
      reply: [withMapList(withTown(withoutEmptyPromise(reply, told), desire, words(desire.language, inLatin(message)).town), told, items, words(desire.language, inLatin(message))),
        ...(told.length > 0 ? [words(desire.language, inLatin(message)).fromMap.replace("{credit}", creditOf(told))] : []),
        ...(trip ? [roadsOf(towns), tripFooter(trip.items, trip.unplaced, desire.language, inLatin(message))] : []),
        people, ill ? emergencyCalls(desire.language, inLatin(message)) : "", warn ? protect("scam", desire.language, inLatin(message)) : ""].filter(Boolean).join("\n\n"),
      sources: [...new Set([
        ...(ill ? EMERGENCY_SOURCES : []),
        ...used.map((i) => `MarocSphere · ${i.name} (${i.city})`),
        ...told.map((p) => `${mapName(p)} · ${p.name} (${p.city})`),
        ...quest.used.flatMap((k) => facts.sources.get(k) ?? []),
        ...quest.used.flatMap((k) => traditions.get(k) ?? []).map((t) => (t.source ? `${t.name} · ${new URL(t.source).hostname}` : t.name)),
      ])].slice(0, LIMITS.sources),
      intent: trip ? "itinerary" : desire.intent,
      ...(trip ? { itinerary: trip.itinerary } : {}),
      ...pointsOf(trip?.itinerary ?? null, used, told, items),
      ...(products.length > 0 ? { products: products.map((p) => p.id) } : {}),
      ...linksOf(used, trip !== null, toldGroups(groups, quest.used, reply), pages,
        { departures: toldOf(departures, quest.used, reply), travelGroups: toldOf(travelGroups, quest.used, reply), passport: object?.number ?? null }),
    };
    this.memory.keep(key, answer, desire, quest, now.getTime());
    return answer;
  }
}
