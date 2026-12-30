import { readFileSync } from "node:fs";
import { z } from "zod";
import { townKey } from "../text.ts";
import { TEAM } from "./team.ts";

/**
 * What a traveller asks before anything else and no catalogue holds: the road, the weather, money, papers, customs. Written here, with
 * where it was read, so that the model never answers from memory. Read on 2026-12-28: read again before each season.
 */
export const TOPICS = ["road", "train_bus", "taxi", "driving", "money", "entry", "phone", "weather", "desert", "mosque", "ramadan",
  "law", "alone", "guide", "hiking", "manners", "tickets", "health", "prices", "family", "food", "lodging"] as const;
export type Topic = (typeof TOPICS)[number];
interface Fact { topic: Topic; text: string; source: string | null }

const CHANGE = "Office des Changes · oc.gov.ma", UK = "UK travel advice, Morocco · gov.uk", CANADA = "Canada travel advice, Morocco · travel.gc.ca",
  FRANCE = "France travel advice, Morocco · diplomatie.gouv.fr", TICKETS = "Ministry of Culture ticket office · e-services.minculture.gov.ma";
/** Common knowledge that nobody at MarocSphere confirmed yet: told, without a source. */
const USE = null;
export const FACTS: Fact[] = [
  { topic: "train_bus", source: USE, text: "Trains (ONCF) link Tanger, Kénitra, Rabat and Casablanca (high speed, Al Boraq), Casablanca and Marrakech, and Casablanca, Rabat, Meknès and Fès. No train goes to Agadir, Essaouira, Chefchaouen, Ouarzazate or Merzouga: coach (CTM, Supratours) or car. Times and fares are on the site of each company" },
  { topic: "taxi", source: USE, text: "Small taxis (petits taxis) stay inside a city: ask for the meter, or agree on the price before getting in. Large taxis (grands taxis) go between cities and out of town, shared or for oneself: agree on the price first. At an airport, look for the official fares shown at the taxi rank and refuse whoever approaches inside the hall. For a ride whose fare is not in these lines, say you do not have it, never give an amount" },
  // Validated by the owner on 2026-12-30, like every line of the team below.
  { topic: "taxi", source: TEAM, text: "Large taxi (grand taxi) from Marrakech airport to the medina: 150 MAD from 6:00 to 19:00, 200 MAD from 19:00 to 6:00, for the whole car, luggage included" },
  { topic: "taxi", source: TEAM, text: "Small taxi inside Marrakech, medina to Guéliz: 20 to 30 MAD in the day, 30 to 50 MAD at night" },
  { topic: "taxi", source: TEAM, text: "The applications Yassir and inDrive work in Casablanca, Rabat, Agadir, Marrakech and Tanger. Uber came back at the end of 2025, in five cities" },
  // Told by the owner, who lives with these fares, on 2026-12-29: other sources disagree, so it is said as an order of size.
  { topic: "taxi", source: null, text: "Small taxi at Marrakech airport, as MarocSphere's own team knows it: the meter for a short ride, and 50 to 70 MAD when it is far in the city. A driver may ask more: never over 10 euros. Say it may change, and to agree on the meter or the price before getting in" },
  { topic: "taxi", source: UK, text: "Cars booked through applications may have no licence" },
  { topic: "driving", source: UK, text: "Avoid driving at night: badly lit roads, people and animals on them. Mountain roads are hard in bad weather. Any alcohol at the wheel is an offence. Ask the hire company which licence it wants: a British one needs the 1968 international permit with it" },
  { topic: "money", source: UK, text: "The dirham is a closed currency: it is hard to get or to change outside Morocco. 100,000 MAD or more in foreign money is declared on entering or leaving" },
  { topic: "money", source: CHANGE, text: "Change at a bank or a licensed exchange office and keep each receipt: it is asked for when changing dirhams back. At the airport, on leaving, up to 2,000 MAD a passport are changed back with the boarding pass" },
  { topic: "money", source: CANADA, text: "Card fraud and thefts at cash machines happen: use one inside a bank or in a busy place, cover the keypad, and check the account afterwards" },
  { topic: "money", source: TEAM, text: "Keep cash for souks, small shops and taxis: 500 to 1,000 MAD on oneself. At the end of 2026 one euro gave about 10.75 MAD in town and 10.30 at the airport: change 50 to 100 euros on arrival, the rest in town. The rate moves" },
  { topic: "money", source: TEAM, text: "Budget without the hotel: about 900 to 1,300 MAD a day for a couple; 2,000 to 3,500 MAD a person for 4 days, of which 800 to 1,000 in cash" },
  { topic: "money", source: TEAM, text: "A cash machine gives up to 2,000 MAD at a time, for a fee of about 30 MAD. Marrakech airport has 3 exchange offices and 4 cash machines in the hall, open day and night" },
  { topic: "money", source: TEAM, text: "Tips: 10 % in a tourist restaurant, 1 to 2 MAD in a café, 150 to 250 MAD a day for a guide, 50 to 100 MAD a day for a private driver, 10 to 20 MAD for a porter" },
  // Told by the owner on 2026-12-29.
  { topic: "money", source: null, text: "Euros are often accepted too, as MarocSphere's own team knows it: ask first what rate they count and in which money the change comes. Dirhams stay simpler for small purchases" },
  { topic: "entry", source: UK, text: "It depends on the nationality. A British passport needs no visa for up to 90 days of tourism and must be valid 3 months after arrival. To stay longer, ask at a police station before the end of the stay. For any other nationality, the Moroccan consulate and the airline" },
  { topic: "entry", source: FRANCE, text: "French travellers: a passport valid for the whole stay, the identity card alone is no longer accepted. A visitor who does not live in Morocco must be able to show a return ticket and enough money for the stay. Beyond 90 days, an extension is exceptional" },
  { topic: "entry", source: TEAM, text: "A return ticket is often asked for, with a proof of where one stays" },
  { topic: "phone", source: TEAM, text: "A local SIM card costs 70 to 80 MAD in all for 20 GB; an eSIM 150 to 250 MAD" },
  { topic: "phone", source: USE, text: "Maroc Telecom, Orange and inwi sell prepaid SIM cards; a passport is asked for. An eSIM works if the phone takes one. The prices change: compare them on arrival" },
  { topic: "desert", source: USE, text: "Agafay, near Marrakech, is a desert of stones, without dunes. The dunes are at Merzouga (Erg Chebbi) and beyond Zagora (Erg Chigaga). From Marrakech, 3 days and 2 nights are the usual shortest trip to the dunes: it can be done, with two long days on the road, and a night on the way each time makes it gentler. Nights are cold in winter; summer is too hot for many" },
  { topic: "desert", source: TEAM, text: "A night at Agafay: 800 to 1,500 MAD. Merzouga, 3 days and 2 nights: 1,200 to 1,800 MAD. In August the desert reaches 48 to 50 °C in the day and 32 °C at night" },
  { topic: "mosque", source: USE, text: "Mosques in use are for Muslims; others see them from outside, the Koutoubia and Al Quaraouiyine among them. The Hassan II mosque in Casablanca has guided visits for all. Many old medersas are open to all" },
  { topic: "ramadan", source: UK, text: "The next Ramadan is expected around 8 February to 9 March 2027, confirmed by the moon a day before. In the daytime do not eat, drink or smoke in the street; many cafés are closed then and hours change. Streets come alive after sunset" },
  { topic: "law", source: UK, text: "Alcohol is only for licensed places, never in the street. Drugs are illegal. The law punishes same-sex relations, and affection in public can bring trouble. No photo of police, soldiers or official buildings; ask people first" },
  { topic: "alone", source: UK, text: "Hold bag and telephone away from the road, take lit streets at night, share a guide's or driver's details with someone. Remarks in the street happen, to women above all: a short no and walking on is usually enough" },
  { topic: "guide", source: UK, text: "An official guide has a badge: ask to see it, above all in the old medinas, where people posing as official guides are common. Agree on the length and the price before leaving" },
  { topic: "guide", source: TEAM, text: "Official guide in Marrakech: 350 to 400 MAD for half a day. Guide in the Saghro: 300 to 400 MAD a day" },
  { topic: "manners", source: USE, text: "Greet first: \"salam\". Invited to a home: bring pastries, dates, fruit or a sugar loaf, never alcohol; take off shoes at the door when the hosts do; eat with the right hand from the shared dish, from one's own side. Accept the tea" },
  { topic: "hiking", source: USE, text: "The mountains nearest to Marrakech are around Imlil and the Ourika valley; Toubkal is climbed from Imlil, over two days or more" },
  { topic: "hiking", source: "Routard, Toubkal · routard.com", text: "An official local mountain guide is compulsory to climb Toubkal" },
  { topic: "hiking", source: UK, text: "In the Atlas take a professional guide, tell someone the route, and keep away from river beds after rain: floods come fast" },
  { topic: "hiking", source: CANADA, text: "In remote areas, take only an official guide recommended by the hotel, a travel agency or the local tourist office, and never hike alone" },
  { topic: "hiking", source: TEAM, text: "From Marrakech, an outing to the Ourika costs 250 to 350 MAD a person, about 600 through a hotel; Imlil is 90 km away, about 1 h 30" },
  // Read on 2026-12-30. Adult visitor from abroad, then the Moroccan or resident adult.
  { topic: "tickets", source: TICKETS, text: "Entry for a foreign adult (a foreign child of 7 to 13 pays half: 50, 40 or 30 MAD; 30 MAD for a Moroccan or resident adult, 10 for their child), read on 30 December 2026. 100 MAD: Bahia palace, Saadian tombs, El Badi palace and Almoravid dome in Marrakech, Volubilis. 80 MAD: Lixus, the kasbah of Chefchaouen, the caves of Hercules in Tanger, the Marinid medersa of Salé, Tamuda near Tétouan. 60 MAD: the pavilion of the Ménara in Marrakech, the Sqala of the port in Essaouira, the Perdicaris palace in Tanger, Dar Sanaa in Tétouan. A price may change: confirm it, and the hours, at the ticket office" },
  { topic: "tickets", source: "Médersa Ben Youssef · medersabenyoussef.ma", text: "Ben Youssef medersa, Marrakech: 50 MAD for a foreign visitor, 20 for a Moroccan, 10 under 12 years, read on 30 December 2026" },
  { topic: "tickets", source: "Jardin Majorelle · jardinmajorelle.com", text: "Majorelle garden, Marrakech: every day 8:00 to 17:30, last entry 17:00; the Berber museum inside 8:30 to 17:00. 165 MAD, as MarocSphere's team knows it. Tickets are sold online only, on tickets.jardinmajorelle.com. Read on 30 December 2026" },
  { topic: "tickets", source: "Musée Yves Saint Laurent · museeyslmarrakech.com", text: "Yves Saint Laurent museum, Marrakech: 10:00 to 18:00, last entry 17:30, closed on Wednesday. 135 MAD, as MarocSphere's team knows it. Read on 30 December 2026" },
  { topic: "tickets", source: "Fondation nationale des musées · fnm.ma", text: "Dar Jamaï, national museum of music, Meknès: 30 MAD for an adult, 10:00 to 18:00, closed on Tuesday. Read on 30 December 2026" },
  { topic: "train_bus", source: TEAM, text: "Fares: coach Marrakech to Essaouira 90 to 120 MAD; Marrakech to Agadir 120 to 220 MAD; Tanger to Chefchaouen, then Chefchaouen to Fès, 60 to 80 MAD; train Fès to Tanger 130 MAD, about four hours" },
  { topic: "train_bus", source: TEAM, text: "At Marrakech airport, be there three hours before an international flight, two hours before a flight inside Morocco" },
  { topic: "driving", source: TEAM, text: "A private driver costs 800 to 1,200 MAD a day, 6,000 to 8,000 MAD for 7 days; Agadir to Marrakech 900 to 1,200 MAD. A hired car costs 300 to 400 MAD a day. A baby seat costs 100 to 150 MAD a day: ask 48 hours before" },
  { topic: "weather", source: TEAM, text: "Agadir in July: mist until late morning, 22 °C then 26 to 28 °C, sea at 21 °C" },
  { topic: "prices", source: TEAM, text: "In a souk the first price is about three times the fair one. Rugs: a small one 800 to 3,000 MAD, handmade from 1,500 MAD, a large handmade one 5,000 MAD and more; start 30 % lower. Argan oil 150 to 250 MAD for 100 ml, a basket 80 MAD" },
  { topic: "prices", source: TEAM, text: "Meals: a skewer 15 to 25 MAD, a vegetable tajine in Marrakech 70 to 90 MAD, harira or bissara 15 to 25 MAD, a tajine on the seafront of Agadir 50 to 70 MAD. Water: 6 to 7 MAD for 1.5 litres, 2 MAD for 50 cl" },
  { topic: "prices", source: TEAM, text: "Small services: a porter to the riad 20 to 30 MAD, a small favour 5 to 10 MAD, a posed photo 10 to 20 MAD, toilets 2 to 5 MAD. A carriage or a camel ride 100 to 200 MAD an hour. A vet's visit 150 to 300 MAD" },
  { topic: "prices", source: TEAM, text: "Neighbourhood hammam: entry 20 to 40 MAD, scrub 50 to 100 MAD; a spa from 300 MAD. With a teenager in Marrakech: Oasiria 250 MAD, quad 400 to 500 MAD, Chez Ali 450 MAD. Hot-air balloon: 1,800 to 2,400 MAD a person" },
  { topic: "ramadan", source: TEAM, text: "In Ramadan cafés and small restaurants close in the day and offices keep short hours, about 9:00 to 15:00. In the evening, after the ftour (the fast is broken about 18:30), streets and restaurants fill up. Book the evening: many restaurants serve a set ftour menu at 150 to 300 MAD a person and open only after sunset. Trains may change their hours: check the day before on oncf.ma. Avoid the road just before sunset. The country's clock no longer changes for Ramadan" },
  { topic: "ramadan", source: TEAM, text: "Aïd al-Adha, the feast of the sacrifice, is expected around mid-May 2027: shops close for one or two days, trains and coaches are full three days before and after, prices go up. Book the journeys three to four weeks before" },
  { topic: "driving", source: TEAM, text: "A French licence is accepted by most hire companies; the French ministry advises an international permit with it. They often ask for 21 to 25 years of age, one year of licence and a credit card for a deposit of 5,000 to 15,000 MAD. Insurance: read the excess (1,500 to 3,000 MAD) and what is left out, often tyres and windows; take photos at the start and at the end" },
  { topic: "driving", source: TEAM, text: "No car enters the lanes of the medina of Marrakech: guarded car parks near Bab Doukkala and the Koutoubia, 30 to 50 MAD a night; leave nothing in sight. The Tichka pass (2,260 m) is often open in January, but snow may close it: check the weather and the road the day before and the same morning, and keep a spare day" },
  { topic: "train_bus", source: TEAM, text: "Trains also reach Oujda. First class has a booked seat, is calmer and costs about half as much again: Casablanca to Marrakech about 150 MAD in second, 230 MAD in first. Casablanca and Marrakech in one day by train can be done, but leaves time for one thing only: better to sleep in Marrakech" },
  { topic: "taxi", source: TEAM, text: "A large taxi between towns is shared, 6 seats, and leaves when full. Marrakech to Essaouira: about 150 to 200 MAD a seat, 800 to 1,000 MAD the whole car. Say before getting in whether it is a seat or the car" },
  { topic: "hiking", source: TEAM, text: "Toubkal: altitude sickness can touch anyone. Climb slowly, drink, sleep at the refuge before the summit. With a bad headache, vomiting or confusion, go down. See a doctor before when there is a medical history" },
  { topic: "desert", source: TEAM, text: "With a small child: no legal age, but the road from Marrakech to Merzouga takes nine to ten hours with the stops. Agafay, an hour away, is easier. Avoid summer and ask the camp for a cot" },
  { topic: "weather", source: TEAM, text: "Marrakech in December: 18 to 20 °C in the day, 5 to 10 °C at night. Riads of stone stay cold: ask for heating, bring a real jacket" },
  { topic: "phone", source: TEAM, text: "Plugs are of types C and E, 220 V, as in France: an adapter is needed from the United Kingdom, the United States or Switzerland" },
  { topic: "prices", source: TEAM, text: "The tourist tax is paid per person and per night, 20 to 40 MAD according to the town and the hotel, and is not always in the price shown: ask the hotel" },
  { topic: "law", source: TEAM, text: "No drone without the permission of the Moroccan civil aviation: it may be seized, with a fine. Cannabis is forbidden, even a small quantity: never carry a parcel for a stranger. Nothing may be taken from an archaeological site; fossils and antiques need a permit to leave the country: buy from a licensed shop, with an invoice" },
  { topic: "law", source: TEAM, text: "Avoid politics, religion, the king and the Sahara in conversation: criticising the king or Islam can have legal consequences. No kissing in the street. Alcohol only in licensed hotels, bars and restaurants, never from the street: it can hold deadly methanol" },
  { topic: "driving", source: TEAM, text: "The road N13 to Merzouga is paved: a 4x4 serves only for tracks and dunes, with a local driver, and most hire contracts forbid tracks. Stopped by the police: stay polite, show licence, passport and hire papers; for a fine ask for the report and the receipt, never pay without one. After a small accident: photos, a signed joint report, call the hire company at once; sign nothing you cannot read" },
  { topic: "health", source: TEAM, text: "No vaccine is compulsory to enter; tetanus up to date, hepatitis A to consider: see a doctor 4 to 6 weeks before. Medicines: original box, prescription, hand luggage. Codeine, tramadol and strong sleeping pills are controlled: ask the Moroccan consulate before leaving. Pharmacies on duty at night are listed on the door of the others. Travel insurance with care and repatriation is a must: check whether quad, surf, trek and balloon are covered" },
  { topic: "family", source: TEAM, text: "A parent travelling alone with a child: passport, copy of the birth certificate and a letter of agreement of the other parent; rules differ by country, ask the consulate. Nappies and baby milk are found in town pharmacies and supermarkets: stock up before the mountains or the desert. The Atlantic has strong currents: the lagoon of Oualidia and the watched beaches of Agadir are gentler for small children. In a souk, put a phone number in the child's pocket and agree on a meeting point" },
  { topic: "family", source: TEAM, text: "Wheelchair or little walking: the medina of Marrakech has cobbles, steps and motorbikes; the modern town, a hotel with a lift, a ground-floor room and early visits are easier. Ask for photos of the entrance and the bathroom before booking" },
  { topic: "food", source: TEAM, text: "Nut allergy: almonds are in pastries, pastilla and some tajines; show a card in French and Arabic at each meal, and when in doubt do not eat. Gluten: bread, couscous and harira contain wheat; grilled meat, rice and cooked salads may suit, always ask. Vegan: bissara, lentils, cooked salads, vegetable tajines; ask for no meat broth, butter or smen. Nearly all meat is halal" },
  { topic: "food", source: TEAM, text: "Tanjia is a clay jar cooked in the ashes of the hammam's oven, a speciality of Marrakech; a tajine is a round dish with a pointed lid. Also to taste: rfissa, bissara, snails in broth, grilled sardines at the port. Mint tea comes very sweet: \"bla sokkar\" is without sugar; \"nouss-nouss\" is half coffee, half milk" },
  { topic: "lodging", source: TEAM, text: "A riad has charm, a roof and a patio, but stairs, few windows on the street and sometimes noise; a hotel has a lift, a pool and parking. Near a mosque the call to prayer is heard at dawn. Asked for a full bank transfer before arrival: beware, call the number on the riad's official site; a deposit is normal, the whole sum to a stranger is not" },
  { topic: "lodging", source: TEAM, text: "Unmarried foreign couples are generally accepted in hotels. The law forbids relations outside marriage, and a hotel may ask for a marriage certificate if one of them is Moroccan: write before booking. Wild camping: ask the owner or the village, never in a river bed, even dry" },
  { topic: "health", source: FRANCE, text: "Drink bottled or sealed drinks, or water that was boiled or filtered. Do not touch or feed animals, even friendly ones: rabies exists. After a bite, a scratch or a lick on broken skin, wash at once with soap and water and see a doctor urgently, even if vaccinated" },
];

const Climate = z.object({ normals: z.array(z.tuple([z.string(), z.array(z.tuple([z.number(), z.number()])).length(12)])) });
const Roads = z.object({ roads: z.array(z.tuple([z.string(), z.string(), z.number(), z.number()])) });
const load = (file: string) => JSON.parse(readFileSync(new URL(file, import.meta.url), "utf8"));
/** Means of 1991 to 2020 of the Moroccan weather service (Direction de la Météorologie Nationale), published by the WMO. */
const NORMALS = Climate.parse(load("./climate.json")).normals;
/** Kilometres and minutes by car between towns, worked out on OpenStreetMap's roads (ODbL). */
const ROADS = Roads.parse(load("./osm/roads.json")).roads;
const WMO = "Direction de la Météorologie Nationale · worldweather.wmo.int", OSM = "Road times worked out on OpenStreetMap";
const MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
/** Near enough to a weather station to say its figures; the mountains are not. */
const LIKE: Record<string, string> = { merzouga: "Errachidia", zagora: "Ouarzazate", tinghir: "Ouarzazate", agafay: "Marrakech", meknes: "Fès", aitbenhaddou: "Ouarzazate" };

/** "5 h 30": to the half hour above, because a map knows no lorry, no herd and no photo stop. */
export function roadTime(minutes: number): string {
  const halves = Math.ceil(minutes / 30);
  return halves < 2 ? "30 min" : `${Math.floor(halves / 2)} h${halves % 2 ? " 30" : ""}`;
}

export function road(from: string, to: string): { km: number; minutes: number } | null {
  const [a, b] = [townKey(from), townKey(to)];
  const found = ROADS.find(([x, y]) => (townKey(x) === a && townKey(y) === b) || (townKey(x) === b && townKey(y) === a));
  return found ? { km: found[2], minutes: found[3] } : null;
}

const TOWNS_BY_ROAD = [...new Set(ROADS.flatMap(([a, b]) => [a, b]))];
const NEAR = 120;

/** The towns with a known road that a text names. */
export function townsIn(text: string): string[] {
  const parts = text.split(/[^\p{L}\p{M}]+/u);
  // "Aït Ben Haddou" is three words.
  const said = new Set(parts.flatMap((_, i) => [1, 2, 3].map((n) => townKey(parts.slice(i, i + n).join("")))));
  return TOWNS_BY_ROAD.filter((t) => said.has(townKey(t)));
}

export interface Practical { text: string; sources: Map<string, string | null> }

/** The lines for this question: `key | what is true`. `around`: the towns of what the model is shown, so that it knows how far they are. */
export function practicalFor(topics: Topic[], cities: string[], around: string[], today: string, startDate: string | null, plan = false, places: [text: string, source: string][] = []): Practical {
  const lines: [text: string, source: string | null][] = FACTS.filter((f) => topics.includes(f.topic)).map((f) => [f.text, f.source]);
  lines.push(...places);
  const asked = [...new Map(cities.map((c) => [townKey(c), c])).values()];
  const others = [...new Map([...asked, ...around].map((c) => [townKey(c), c])).values()];
  const pairs = asked.flatMap((a) => others.filter((b) => !asked.includes(b) || asked.indexOf(b) > asked.indexOf(a)).map((b) => [a, b] as const));
  // Of a plan, the roads between the towns it may add too, the shortest first.
  if (plan) pairs.push(...others.flatMap((a, i) => others.slice(i + 1).filter(() => !asked.includes(a)).map((b) => [a, b] as const))
    .sort(([a, b], [c, d]) => (road(a, b)?.minutes ?? Infinity) - (road(c, d)?.minutes ?? Infinity)));
  // What can be seen in a day from where they are, even if nothing there is in the catalogue.
  else if (around.length > 0) pairs.push(...asked.flatMap((a) => TOWNS_BY_ROAD.filter((b) => !others.includes(b) && (road(a, b)?.minutes ?? Infinity) <= NEAR).map((b) => [a, b] as const)));
  const roads = pairs.flatMap(([a, b]) => { const r = road(a, b); return r ? [`${a} to ${b}: about ${r.km} km, ${roadTime(r.minutes)} by car`] : []; }).slice(0, plan ? 30 : 15);
  if (roads.length > 0) lines.push([roads.join("; "), OSM]);
  if (topics.includes("weather")) {
    const month = Number((startDate ?? today).slice(5, 7)) - 1;
    for (const city of asked) {
      const station = LIKE[townKey(city)] ?? city;
      const normal = NORMALS.find(([name]) => townKey(name) === townKey(station));
      if (!normal) continue;
      const all = normal[1].map(([night, day], m) => `${MONTHS[m]} ${night}/${day}`).join(", ");
      lines.push([`${city}${station === city ? "" : ` (as measured in ${station})`}, usual night/day temperatures in °C: ${all}. Now or on their date: ${MONTHS[month]}. A mean of past years, not a forecast`, WMO]);
    }
  }
  return {
    text: lines.map(([text], i) => `F${i + 1} | ${text}`).join("\n"),
    sources: new Map(lines.map(([, source], i) => [`F${i + 1}`, source])),
  };
}

