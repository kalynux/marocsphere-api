import type { Desire } from "../brain/brain.ts";

/** Words that leave no doubt. A model sometimes reads "fin nsref lflous" well and still forgets to say that an exchange office is wanted. */
const SAID: [Desire["needs"][number], RegExp][] = [
  ["products", /produits? (?:d['’])?artisan|artisanaux(?!\p{L})|(?:acheter|offrir|rapporter|ramener|commander) .{0,25}(?:tapis|poterie|céramique|bijou|babouche|cuir|argan|épices|souvenir|cadeau|artisan)|(?:handmade|hand-?crafted|craft|artisan(?:al)?) (?:products?|goods|items|gifts)|(?:buy|bring (?:back|home)|shop for) .{0,25}(?:rug|carpet|potter|ceramic|jewel|leather|argan|spices|souvenir|gift|craft|handmade)|productos? artesanal|artesanías?|comprar .{0,25}(?:alfombra|cerámica|joya|cuero|recuerdo|regalo|tapete|cerâmica|joia|couro|lembrança|presente)|produtos? artesana|kunsthandwerk|(?:teppich|keramik|schmuck|leder|souvenir|geschenk)\p{L}* .{0,20}kaufen|prodott[oi] artigianal|comprare .{0,25}(?:tappet|ceramic|gioiell|pelle|souvenir|regal)|ambachtelijke producten|(?:tapijt|keramiek|sieraden|leer|souvenir|cadeau)\p{L}* .{0,20}kopen|منتجات (?:ال)?(?:حرفي|تقليدي|يدوي)/iu],
  ["workshop", /ateliers?(?!\p{L})|(?:apprendre|m['’]initier) .{0,30}(?:poterie|tissage|zellige|tapis|cuir|broderie|artisan)|(?:pottery|weaving|craft|leather|zellige|ceramics?) (?:workshop|class|lesson)s?|workshops?(?!\p{L})|taller(?:es)? (?:de|con)|laborator(?:io|i) (?:di|con)|oficinas? de (?:cer|olaria|tecel|artes)|töpferkurs|webkurs|ورشة|ورشات/iu],
  ["community", /autres voyageu|voyager (?:avec|à plusieurs|en groupe)|rencontrer (?:des|d['’]autres) (?:voyageu|gens)|other travell?ers|travel (?:with others|buddy|companion)|meet (?:other )?(?:people|travell?ers)|otros viajeros|andere(?:n)? reisende|altri viaggiatori|outros viajantes|andere reizigers|مسافرين آخرين/iu],
  ["departures", /d[eé]parts? (?:garantis?|[aà] rejoindre|group[eé]s?|pr[eé]vus?|de la semaine|cette semaine|possibles?|disponibles?)|(?:prochains?|quels?|vos|les) d[eé]parts?(?!\p{L})|sorties? (?:en |de )?groupe|(?:rejoindre|me joindre [aà]) (?:un groupe|une sortie|un d[eé]part)|(?:guaranteed|upcoming|next|group) departures?|group (?:tours?|outings?)|join (?:a |an )?(?:group|tour|outing|departure)|salidas? (?:en grupo|garantizadas?)|excursi[oó]n(?:es)? en grupo|gruppen(?:ausflug|tour)|gita di gruppo|partenze garantite|passeios? em grupo|groepsuitstap|رحل(?:ة|ات) جماعية/iu],
  ["exchange", /(?<!\p{L})(?:n|t)?serr?ef(?!\p{L})|(?<!\p{L})nsref(?!\p{L})|bureaux? de change|changer? (?:de |des |mes |mon |l['’])?(?:euros?|argent|devises|dollars)|le change de mes|(?:exchange|change) (?:some |my )?(?:money|euros|dollars|currency)|cambiar (?:dinero|euros|dólares|divisas)|geld (?:wechseln|umtauschen)|euros? (?:wechseln|umtauschen)|wechselstube|cambiare (?:soldi|euro|denaro)|ufficio di cambio|trocar (?:dinheiro|euros)|casa de câmbio|geld wisselen|wisselkantoor|نصرف|صرف العملة/iu],
  ["eat", /(?<!\p{L})n(?:akou?l|aklou|t3ech+[aw]+|tghed+[aw]+)(?!\p{L})|restaurants?(?!\p{L})|où (?:manger|dîner|déjeuner)|where (?:to|can (?:i|we)) eat|dónde (?:puedo |podemos )?(?:comer|cenar)|restaurantes?(?!\p{L})|ristorant[ei]|dove (?:mangiare|cenare)|wo (?:kann ich|können wir) .{0,30}essen|onde (?:comer|jantar)|waar (?:kan ik|kunnen we) .{0,30}eten|ناكل|نتعشا|نتعشى|نتغدا|مطعم/iu],
  ["stay", /(?<!\p{L})n(?:n?3ess|bat)(?!\p{L})|où (?:dormir|loger)|where (?:to|can (?:i|we)) (?:stay|sleep)|dónde (?:dormir|alojarse)|dove dormire|wo (?:kann ich|können wir) .{0,30}(?:schlafen|übernachten)|onde (?:dormir|ficar)|waar (?:kan ik|kunnen we) .{0,30}(?:slapen|overnachten)|ننعس|نبات/iu],
  ["health", /pharmac(?:y|ies?)(?!\p{L})|farm[aá]cia|apotheken?(?!\p{L})|apotheek|farmasyan|فرمسيان|صيدلية/iu],
];

const ONLY_SAID: Partial<Record<Desire["needs"][number], RegExp>> = {
  health: /pharm|farm[aá]c|apothe|farmasy|h[oôòó]s?pi[ct]?t?al|spital|ziekenhuis|krankenhaus|clini|klini|doctor|docteur|m[eé]dec|m[eé]dic|arzt|ärzt|dentist|dokter|tbib|sbitar|صيدل|مستشف|مصح|طبيب|سبيطار|فرمسيان/iu,
  police: /poli[cztsç]|commissari|comisar[ií]a|esquadra|questura|boulis|شرطة|بوليس|كوميسارية/iu,
  transport: /(?<!\p{L})gares?(?!\p{L})|station|bahnhof|estaci[oó]n|stazion|esta[cç]|halte|haltestelle|terminal|arrêt|bus stop|la ?gare|محطة|لاكار/iu,
};

/** The mountains near Marrakech have their own facts, which the model did not ask for when "the Atlas" was only half of the wish. */
const MOUNTAINS = /(?<!\p{L})(?:atlas|toubkal|imlil|ourika|hik(?:e|es|ing)|trek\p{L}*|randonn\p{L}+|senderismo|wander(?:n|ung|ungen)|escursion[ei]|caminhadas?|wandelen|الأطلس|توبقال)(?!\p{L})/iu;

/** "How much is the Bahia?": the official fees, for a visitor, a resident and a child, which the catalogue does not hold. */
const TICKETS = /(?:prix|tarifs?|coûte|billets?|ticket|combien).{0,40}(?:entrée|entrer|visite|palais|bahia|badi|tombeaux|saadien|médersa|volubilis|kasbah|grottes|ménara|monument|musée|majorelle|sqala|lixus)|(?:how much|price|cost|fee|tickets?).{0,40}(?:entr(?:y|ance)|enter|visit|palace|bahia|badi|tombs|medersa|madrasa|volubilis|kasbah|caves|monument|menara|museum|majorelle)|entr(?:y|ance) (?:fee|price|ticket)|prix d['’]entrée|(?:precio|cuánto|entradas?|biglietti?|quanto|eintritt\p{L}*|bilhetes?|toegang\p{L}*|kaartjes).{0,40}(?:entra\p{L}+|palacio|palazzo|palast|palácio|paleis|bahia|volubilis|kasbah|monument\p{L}*|kost\p{L}*)|(?:ثمن|كم|سعر).{0,30}(?:الدخول|دخول|تذكرة|قصر|وليلي)/iu;

/** What they need: what the model read, and what the message says in so many words. A plan has its own free moments for meals. */
export function withSaidNeeds(desire: Desire, message: string): Desire {
  if (MOUNTAINS.test(message) && !desire.practical.includes("hiking")) desire = { ...desire, practical: [...desire.practical, "hiking"] };
  if (TICKETS.test(message) && !desire.practical.includes("tickets")) desire = { ...desire, practical: [...desire.practical, "tickets"] };
  const said = SAID.filter(([, words]) => words.test(message)).map(([need]) => need);
  // A plan too can be made with others, or hold a workshop.
  if (desire.intent === "itinerary") return { ...desire, needs: [...new Set([...desire.needs, ...said.filter((n) => n === "workshop" || n === "community" || n === "departures")])] };
  // A hospital or a bus station that nobody asked for came below "is Fès safe?" and "can a wheelchair go there?".
  const read = desire.needs.filter((n) => !(n in ONLY_SAID) || ONLY_SAID[n]!.test(message));
  return { ...desire, needs: [...new Set([...said, ...read])] };
}
