import type { Desire } from "../brain/brain.ts";
import type { Need } from "../knowledge/map.ts";

/** Words that leave no doubt. A model sometimes reads "fin nsref lflous" well and still forgets to say that an exchange office is wanted. */
const SAID: [Need, RegExp][] = [
  ["exchange", /(?<!\p{L})(?:n|t)?serr?ef(?!\p{L})|(?<!\p{L})nsref(?!\p{L})|bureaux? de change|changer? (?:de |des |mes |mon |l['’])?(?:euros?|argent|devises|dollars)|le change de mes|(?:exchange|change) (?:some |my )?(?:money|euros|dollars|currency)|cambiar (?:dinero|euros|dólares|divisas)|geld (?:wechseln|umtauschen)|euros? (?:wechseln|umtauschen)|wechselstube|cambiare (?:soldi|euro|denaro)|ufficio di cambio|trocar (?:dinheiro|euros)|casa de câmbio|geld wisselen|wisselkantoor|نصرف|صرف العملة/iu],
  ["eat", /(?<!\p{L})n(?:akou?l|aklou|t3ech+[aw]+|tghed+[aw]+)(?!\p{L})|restaurants?(?!\p{L})|où (?:manger|dîner|déjeuner)|where (?:to|can (?:i|we)) eat|dónde (?:puedo |podemos )?(?:comer|cenar)|restaurantes?(?!\p{L})|ristorant[ei]|dove (?:mangiare|cenare)|wo (?:kann ich|können wir) .{0,30}essen|onde (?:comer|jantar)|waar (?:kan ik|kunnen we) .{0,30}eten|ناكل|نتعشا|نتعشى|نتغدا|مطعم/iu],
  ["stay", /(?<!\p{L})n(?:n?3ess|bat)(?!\p{L})|où (?:dormir|loger)|where (?:to|can (?:i|we)) (?:stay|sleep)|dónde (?:dormir|alojarse)|dove dormire|wo (?:kann ich|können wir) .{0,30}(?:schlafen|übernachten)|onde (?:dormir|ficar)|waar (?:kan ik|kunnen we) .{0,30}(?:slapen|overnachten)|ننعس|نبات/iu],
  ["health", /pharmac(?:y|ies?)(?!\p{L})|farm[aá]cia|apotheken?(?!\p{L})|apotheek|farmasyan|فرمسيان|صيدلية/iu],
];

/** What they need: what the model read, and what the message says in so many words. A plan has its own free moments for meals. */
export function withSaidNeeds(desire: Desire, message: string): Desire {
  if (desire.intent === "itinerary") return desire;
  const said = SAID.filter(([, words]) => words.test(message)).map(([need]) => need);
  return { ...desire, needs: [...new Set([...said, ...desire.needs])] };
}
