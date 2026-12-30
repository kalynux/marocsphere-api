import { z } from "zod";
import type { Desire } from "../brain/brain.ts";
import type { GroupItem } from "../contract.ts";
import { nameKey } from "../text.ts";

/**
 * What a traveller does on MarocSphere itself (D-210): the pages the site can open beside a reply, and how each works, from the API's
 * `docs/client`. Change a line with its page: Fatima repeats it. She never sees an account, so she opens the page instead of guessing.
 */
export const PAGES = ["BOOKINGS", "ORDERS", "CART", "FAVORITES", "MESSAGES", "SUPPORT", "ITINERARIES", "COMMUNITY", "POSTS", "PROFILE", "DEPARTURES", "MY_DEPARTURES", "TRAVEL_GROUPS", "COOPERATIVES", "PARTNERS"] as const;
export type Page = (typeof PAGES)[number];

const HOW: Record<Page, string> = {
  BOOKINGS: "A workshop, an experience or a guide's private tour is booked on its own page: choose a free time and the number of people, then pay by card within 30 minutes. The card is held, and charged only when the artisan or the guide accepts. Full refund until 48 hours before the start, none after. What is booked, and the button to cancel, are in \"my bookings\"",
  ORDERS: "Each artisan sends their own parcel, within 5 days of the payment, and it can be followed in \"my orders\". It can be cancelled with a full refund until it is sent. There are no returns: support refunds a parcel damaged or lost",
  CART: "One cart holds the products of several artisans, paid at once by card. Nothing is set aside while it is in the cart. The cost of sending is shown before paying, once the address is chosen",
  FAVORITES: "The heart of a product, an experience, an artisan or a guide keeps it in the favourites",
  MESSAGES: "A signed-in traveller can write to any artisan or guide from their page. The answers are in \"messages\". Paying outside MarocSphere is never needed: whoever asks for it should be reported",
  SUPPORT: "MarocSphere's support team answers in a chat: a problem with a booking, a parcel, a payment or a person. Something wrong can also be reported from its own page",
  ITINERARIES: "A trip drawn here is saved with the button below it, then changed day by day in \"my trips\". It can be shared by a link: whoever has it sees the title, the towns and the places, never the traveller's name nor the dates",
  COMMUNITY: "In the community, travellers show moments of their trip with photos, join groups of the same interest and like what others show. Everyone can read. Whoever wants company for a trip opens or joins a travel group, or joins a departure on a fixed date",
  POSTS: "A moment of the trip is shared in \"my posts\": a text, up to 10 photos and the places seen. It is public at once and cannot be changed afterwards, only deleted",
  PROFILE: "The name, the address of the account, the addresses for parcels, the emails received and the reviews written are in the profile. An artisan or a guide can be reviewed after a session that took place, or a parcel that arrived",
  DEPARTURES: "A departure is an outing or a workshop of one to three days on a fixed date, opened by a certified guide or a cooperative. Each person joins alone or with theirs. It is guaranteed as soon as the minimum of people is reached, and stays so; if it is not reached by the last day, it is cancelled and everyone is told. Nothing is paid on MarocSphere: the price is paid on the spot, that day, to the host, or to the licensed agency that sells it and gives a receipt. Neither the transport nor the nights are included. When it is full, there is a waiting list. For people of 18 or older",
  MY_DEPARTURES: "The departures joined are in \"my departures\". Places are given back there until the start, for free. Three days before, each person is asked there whether they still come. After it, the receipt of the agency, when there is one, and the review are there too",
  TRAVEL_GROUPS: "A traveller opens a travel group: a town, dates, a number of places. Others ask to join and the organiser accepts. The members have a private discussion, propose stops and guides and vote. Each books and pays for themselves. Meet in a public place first, never send money to anyone. For people of 18 or older",
  COOPERATIVES: "Each cooperative has its page: its story, its members, their products and workshops, and the licences the team has seen. An object may carry a QR code that opens its passport: who made it, where, with what and in how much time, each fact being declared by the artisan or verified by the team on a day",
  PARTNERS: "Artisans and certified guides open their own account. A cooperative, a riad's host, a licensed agency, an ambassador or an animator is registered by MarocSphere's team, after talking with them. The page says what each one does and what is asked of them. Only a guide who holds the official card guides; MarocSphere takes no money for the departures",
};

/** The site names its pages in the traveller's words; a model that forgets one leaves them without the button. */
const SAID: [Page, RegExp][] = [
  ["BOOKINGS", /mes r[eé]servations?|ma r[eé]servation|annuler .{0,20}r[eé]servation|my bookings?|my reservations?|cancel .{0,20}(?:booking|reservation)|mis? reservas?|meine buchung|(?:la mia|le mie) prenotazion|minhas? reservas?|mijn (?:boeking|reservering)|حجوزاتي|حجزي/iu],
  ["ORDERS", /(?:ma|mes) commandes?|(?:mon|mes) colis|my (?:orders?|parcels?)|mis? pedidos?|mein(?:e)? (?:bestellung|paket)|(?:il mio|i miei) ordin|(?:meu|meus) pedidos?|mijn (?:bestelling|pakket)|طلبياتي|طلبيتي|طردي/iu],
  ["CART", /mon panier|my (?:cart|basket)|mi carrito|mein(?:en)? warenkorb|mio carrello|meu carrinho|mijn winkelwagen|سلتي/iu],
  ["FAVORITES", /mes favoris|my favou?rites|mis favoritos|meine favoriten|miei preferiti|meus favoritos|mijn favorieten|مفضلتي/iu],
  ["SUPPORT", /service client|(?:contacter|parler [àa]) .{0,15}(?:support|marocsphere)|customer (?:service|support)|contact (?:the )?support|atenci[oó]n al cliente|kundendienst|servizio clienti|apoio ao cliente|klantenservice|خدمة الزبناء|خدمة العملاء/iu],
  ["MY_DEPARTURES", /mes d[eé]parts?(?!\p{L})|(?:mon|le) re[cç]u de l['’]agence|my departures?|the agency['’]s receipt|mis salidas|meine abfahrten|le mie partenze|minhas partidas|mijn vertrekken|رحلاتي المحجوزة/iu],
  ["TRAVEL_GROUPS", /groupes? de voyage|(?:compagnon|partenaire)s? de voyage|travel (?:groups?|buddy|buddies|companions?)|grupos? de viaje|compañer[oa]s? de viaje|reisegruppen?|gruppi? di viaggio|compagn[io] di viaggio|grupos? de viagem|reisgroep|مجموعات? (?:ال)?سفر/iu],
  ["PARTNERS", /devenir (?:un |une )?(?:partenaire|h[oô]te|ambassad|animat|guide|vendeu)|(?:become|becoming) (?:a |an )?(?:partner|host|ambassador|guide|seller)|(?:mon|notre) (?:riad|agence|coop[eé]rative).{0,60}(?:inscri|rejoindre|partenaire|marocsphere)|(?:my|our) (?:riad|agency|cooperative).{0,60}(?:join|partner|register|marocsphere)|hacerme (?:socio|colaborador)|partner werden|diventare partner|tornar-me parceiro|partner worden|كيف أصبح (?:شريكا|مرشدا)/iu],
];

/** The pages of the site this message is about: what the model read, and what the message says in so many words. */
export function pagesFor(desire: Desire, message: string): Page[] {
  const said = SAID.filter(([, words]) => words.test(message)).map(([page]) => page);
  return [...new Set([...said, ...desire.pages, ...(desire.needs.includes("departures") ? ["DEPARTURES" as const] : []), ...(desire.needs.includes("community") ? ["COMMUNITY" as const] : [])])].slice(0, 3);
}

/** `key | how it works`. */
export const describePages = (pages: Page[]): string => pages.map((p, i) => `H${i + 1} | ${HOW[p]}`).join("\n");

const Texts = z.object({ fr: z.string(), en: z.string(), ar: z.string() });
const Group = z.object({ id: z.string(), name: Texts, description: Texts });
const MAX_GROUPS = 20;
const TTL_MS = 5 * 60_000;

/** The interest groups staff opened. Read apart from the catalogue: the community can be off, and a trip must not fail for it. */
export class Community {
  private known: { groups: GroupItem[]; at: number } | null = null;
  private readonly baseUrl: string;

  constructor(baseUrl: string) {
    this.baseUrl = baseUrl;
  }

  async groups(): Promise<GroupItem[]> {
    if (this.known && Date.now() - this.known.at < TTL_MS) return this.known.groups;
    try {
      const res = await fetch(`${this.baseUrl}/api/public/community/groups`, { headers: { accept: "application/json" }, signal: AbortSignal.timeout(4_000) });
      if (!res.ok) throw new Error(`The API answered ${res.status}`);
      const groups = z.object({ data: z.array(Group) }).parse(await res.json()).data.slice(0, MAX_GROUPS);
      this.known = { groups, at: Date.now() };
      return groups;
    } catch (error) {
      console.warn("The community's groups are not read:", String(error));
      return [];
    }
  }
}

const clean = (s: string) => s.replace(/[\s|<>]+/g, " ").trim();

/** `key | GROUP | name | what it is about`, in the traveller's language when the site has it. Never how many are in it. */
export function describeGroups(groups: Map<string, GroupItem>, language: Desire["language"]): string {
  const l = language === "ar" || language === "darija" ? "ar" : language === "fr" || language === "amazigh" ? "fr" : "en";
  return [...groups].map(([key, g]) => `${key} | GROUP | ${clean(g.name[l])} | ${clean(g.description[l])}`).join("\n");
}

/** The groups the reply speaks of, whether the model listed their key or not. */
export function toldGroups(groups: Map<string, GroupItem>, used: string[], reply: string): GroupItem[] {
  const said = nameKey(reply);
  return [...groups].filter(([key, g]) => used.includes(key) || Object.values(g.name).some((n) => nameKey(n).length > 5 && said.includes(nameKey(n)))).map(([, g]) => g);
}
