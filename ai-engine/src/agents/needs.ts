import type { Desire } from "../brain/brain.ts";
import type { Need } from "../knowledge/map.ts";

/** Words that leave no doubt. A model sometimes reads "fin nsref lflous" well and still forgets to say that an exchange office is wanted. */
const SAID: [Need, RegExp][] = [
  ["exchange", /(?<!\p{L})(?:n|t)?serr?ef(?!\p{L})|(?<!\p{L})nsref(?!\p{L})|bureaux? de change|changer? (?:de |des |mes |mon |l['’])?(?:euros?|argent|devises|dollars)|le change de mes|(?:exchange|change) (?:some |my )?(?:money|euros|dollars|currency)|cambiar (?:dinero|euros|dólares|divisas)|geld (?:wechseln|umtauschen)|euros? (?:wechseln|umtauschen)|wechselstube|cambiare (?:soldi|euro|denaro)|ufficio di cambio|trocar (?:dinheiro|euros)|casa de câmbio|geld wisselen|wisselkantoor|نصرف|صرف العملة/iu],
  ["eat", /(?<!\p{L})n(?:akou?l|aklou|t3ech+[aw]+|tghed+[aw]+)(?!\p{L})|restaurants?(?!\p{L})|où (?:manger|dîner|déjeuner)|where (?:to|can (?:i|we)) eat|dónde (?:puedo |podemos )?(?:comer|cenar)|restaurantes?(?!\p{L})|ristorant[ei]|dove (?:mangiare|cenare)|wo (?:kann ich|können wir) .{0,30}essen|onde (?:comer|jantar)|waar (?:kan ik|kunnen we) .{0,30}eten|ناكل|نتعشا|نتعشى|نتغدا|مطعم/iu],
  ["stay", /(?<!\p{L})n(?:n?3ess|bat)(?!\p{L})|où (?:dormir|loger)|where (?:to|can (?:i|we)) (?:stay|sleep)|dónde (?:dormir|alojarse)|dove dormire|wo (?:kann ich|können wir) .{0,30}(?:schlafen|übernachten)|onde (?:dormir|ficar)|waar (?:kan ik|kunnen we) .{0,30}(?:slapen|overnachten)|ننعس|نبات/iu],
  ["health", /pharmac(?:y|ies?)(?!\p{L})|farm[aá]cia|apotheken?(?!\p{L})|apotheek|farmasyan|فرمسيان|صيدلية/iu],
];

const ONLY_SAID: Partial<Record<Need, RegExp>> = {
  health: /pharm|farm[aá]c|apothe|farmasy|h[oôòó]s?pi[ct]?t?al|spital|ziekenhuis|krankenhaus|clini|klini|doctor|docteur|m[eé]dec|m[eé]dic|arzt|ärzt|dentist|dokter|tbib|sbitar|صيدل|مستشف|مصح|طبيب|سبيطار|فرمسيان/iu,
  police: /poli[cztsç]|commissari|comisar[ií]a|esquadra|questura|boulis|شرطة|بوليس|كوميسارية/iu,
  transport: /(?<!\p{L})gares?(?!\p{L})|station|bahnhof|estaci[oó]n|stazion|esta[cç]|halte|haltestelle|terminal|arrêt|bus stop|la ?gare|محطة|لاكار/iu,
};

/** The mountains near Marrakech have their own facts, which the model did not ask for when "the Atlas" was only half of the wish. */
const MOUNTAINS = /(?<!\p{L})(?:atlas|toubkal|imlil|ourika|hik(?:e|es|ing)|trek\p{L}*|randonn\p{L}+|senderismo|wander(?:n|ung|ungen)|escursion[ei]|caminhadas?|wandelen|الأطلس|توبقال)(?!\p{L})/iu;

/** What they need: what the model read, and what the message says in so many words. A plan has its own free moments for meals. */
export function withSaidNeeds(desire: Desire, message: string): Desire {
  if (MOUNTAINS.test(message) && !desire.practical.includes("hiking")) desire = { ...desire, practical: [...desire.practical, "hiking"] };
  if (desire.intent === "itinerary") return desire;
  const said = SAID.filter(([, words]) => words.test(message)).map(([need]) => need);
  // A hospital or a bus station that nobody asked for came below "is Fès safe?" and "can a wheelchair go there?".
  const read = desire.needs.filter((n) => !(n in ONLY_SAID) || ONLY_SAID[n]!.test(message));
  return { ...desire, needs: [...new Set([...said, ...read])] };
}
