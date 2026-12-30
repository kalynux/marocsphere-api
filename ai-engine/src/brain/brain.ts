import { z } from "zod";
import { DANGERS } from "../agents/protection.ts";
import type { AssistantRequest } from "../contract.ts";
import { NEEDS } from "../knowledge/map.ts";
import { PAGES } from "../knowledge/platform.ts";
import { TOPICS } from "../knowledge/practical.ts";
import type { Meter } from "./meter.ts";

/** A1's reading of the traveller. */
export const Desire = z.object({
  // First on purpose: a model that has to say the message again understands it before it fills the rest.
  restated: z.string().describe("The last message alone, said again in plain French, faithful to each word. Not an answer"),
  intent: z.enum(["itinerary", "recommendation", "price", "question", "other"])
    .describe("itinerary: they want a plan, or a change to the plan of the conversation. Whoever says how long they stay, even one day, and asks what to do wants a plan"),
  changesTrip: z.boolean()
    .describe("They want the trip already proposed in the conversation changed or continued, not a new trip"),
  language: z.enum(["fr", "en", "es", "de", "it", "pt", "nl", "ar", "darija", "amazigh", "other"]).describe("Language of the last message alone, even when the earlier ones are in another"),
  cities: z.array(z.string()).describe("Moroccan cities or areas concerned, in travel order, French spelling. When the last message names none, the one the traveller spoke of last. Empty if none"),
  openToOtherCities: z.boolean().describe("They would travel beyond these cities (a start point, a tour, no city given)"),
  days: z.number().int().nullable().describe("Length of the trip in days, null if not said. Arriving one day and leaving the next is 2; 7 nights are 8 days"),
  startDate: z.string().nullable().describe("yyyy-MM-dd, only if they gave a precise date"),
  pace: z.enum(["slow", "normal", "full"]).describe("slow: calm, rest, children, older people. full: wants to see a lot"),
  topics: z.array(z.string())
    .describe("Moroccan traditions their wish touches (music, dish, craft, symbol, feast), as short English keywords like 'gnawa music'. Empty if none"),
  needs: z.array(z.enum([...NEEDS, "products", "workshop", "community", "departures"]))
    .describe("Practical places the last message asks for: eat (restaurant), stay (hotel, riad), exchange (change money), going_out (bar, club, evening), products (to buy something handmade: craft, rug, pottery, jewel, souvenir, gift), workshop (to make something with an artisan, learn a craft, also in a plan), community (to meet other travellers, not to travel alone, a group, what others lived or showed), departures (an outing on a fixed date with other people, a group tour to join, what leaves this week), shopping (mall, market), health (pharmacy, hospital), sight (what to see), sport (golf, surf, riding). Empty if none, and for a plan, but for workshop"),
  practical: z.array(z.enum(TOPICS))
    .describe("What the last message asks to know: road (how far, how to go from one town to another), train_bus, taxi (also from an airport), driving (hire a car, licence), money (cash, cards, changing, budget), entry (visa, immigration, passport rules, length of stay), phone (SIM, internet, plugs), weather (season, heat, clothes, swimming), desert, mosque, ramadan (and the feasts), law (alcohol, photos, couples, drone, drugs, fossils), alone (safety, a woman or a person alone), guide, hiking (the mountains), manners (greeting, being invited, gifts, table), tickets (what the entry of a monument, a palace or a site costs, for whom, and the hours of a museum or garden), health (tap water, animals, vaccines, medicines, insurance), family (children, a baby, a disability, an old parent), food (allergy, diet, dishes), lodging (riad or hotel, booking, camping, unmarried couple), prices (what a meal, a souvenir, a hammam, a tip, the tourist tax or an outing costs, how to bargain). Empty if none"),
  pages: z.array(z.enum(PAGES))
    .describe("What they ask to do or find on MarocSphere itself, never a place of Morocco: BOOKINGS (how to book, cancel or be refunded, their bookings), ORDERS (a parcel, delivery, returns), CART (paying for products), FAVORITES, MESSAGES (writing to an artisan or a guide), SUPPORT (a problem, a complaint, someone to talk to), ITINERARIES (saving, finding or sharing their trip), COMMUNITY (how groups work), POSTS (showing their photos or story), PROFILE (their account, reviews, emails), DEPARTURES (how joining an outing on a fixed date works), MY_DEPARTURES (the ones they joined, their receipt), TRAVEL_GROUPS (opening or joining a group for a trip), COOPERATIVES (the cooperatives, the QR code or passport of an object), PARTNERS (a professional who wants to work with MarocSphere: guide, artisan, riad, agency, cooperative). Empty if none"),
  danger: z.enum(DANGERS)
    .describe("What is happening to the traveller, or to someone with them, now or just before, in the last message: medical (accident, injury, illness that cannot wait, an animal's bite, fire), despair (wants to die or to hurt themselves), assault (attacked, followed, threatened, touched, held against their will; not remarks or insistent sellers), lost (a person of theirs is missing, or they are lost in the desert or the mountains; not looking for their way in a town), papers (passport lost or stolen), theft, scam (cheated, or asking how not to be). none for all the rest: a stomach ache, a pharmacy, a museum, whether a city is safe"),
  underlying: z.string().nullable().describe("What they really want beyond their words, one short sentence"),
});
export type Desire = z.infer<typeof Desire>;

export const MOMENTS = ["morning", "midday", "afternoon", "evening"] as const;

/** A2's trip: places are keys of the catalogue it was shown, never names or ids. */
export const Quest = z.object({
  reply: z.string().describe("The answer shown to the traveller, in their language"),
  used: z.array(z.string()).describe("Keys of the catalogue entries the reply mentions"),
  names: z.array(z.string())
    .describe("Every monument, business, guide or artisan named anywhere in your answer, spelled as you wrote it. Not towns or regions"),
  itinerary: z.object({
    title: z.string(),
    notes: z.string().nullable(),
    days: z.array(z.object({
      city: z.string(),
      note: z.string().nullable().describe("The spirit of the day, one sentence"),
      stops: z.array(z.object({
        key: z.string().nullable().describe("Catalogue key, like L3. null for a free moment"),
        title: z.string().nullable().describe("Only for a free moment: what to do. null with a key"),
        moment: z.enum(MOMENTS),
        note: z.string().nullable().describe("Why this stop, or its story, one or two sentences"),
      })),
    })),
  }).nullable().describe("null unless the traveller wants a plan"),
});
export type Quest = z.infer<typeof Quest>;

export type Conversation = Pick<AssistantRequest, "message" | "history">;

export interface QuestInput {
  conversation: Conversation;
  desire: Desire;
  /** The catalogue entries as text, one per line, each starting with its key. */
  catalog: string;
  /** Background on traditions, one per line, each starting with its key. Empty when none fits. */
  traditions: string;
  /** Places of the map, not verified, one per line, each starting with its key. Empty when none is asked for. */
  places: string;
  /** What is true of roads, weather, money, papers and customs, one per line, each starting with its key. */
  practical: string;
  /** The community's groups, one per line, each starting with its key. Empty when they do not ask for other travellers. */
  groups: string;
  /** The departures on a fixed date and the travel groups that can be joined, one per line, each starting with its key. */
  together: string;
  /** The passport of the object they ask about. Empty when they give no number, or nobody knows it. */
  passport: string;
  /** How MarocSphere's own pages work, one per line, each starting with its key. Empty when none is asked for. */
  platform: string;
  /** The trip proposed before, day by day, with catalogue keys. Empty when there is none. */
  currentTrip: string;
  today: string;
}

/** What needs a language model. Each call reports its tokens to the meter, even when its answer cannot be used. Another provider is another implementation of these two calls. */
export interface Brain {
  readonly name: string;
  /** A1: the real wish behind the words (R1). */
  readDesire(conversation: Conversation, today: string, signal: AbortSignal, meter: Meter): Promise<Desire>;
  /** A2 + A5: the quest, day by day, and how it is told (R2, R3, R6). */
  traceQuest(input: QuestInput, signal: AbortSignal, meter: Meter): Promise<Quest>;
}
