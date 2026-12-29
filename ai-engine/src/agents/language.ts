import type { Desire } from "../brain/brain.ts";

type Lang = Desire["language"];

/** Words that belong to one of these languages only, among those a traveller writes in a few words. */
const OWN: Partial<Record<Lang, string>> = {
  fr: "je|nous|vous|où|quel|quelle|quels|quelles|avec|jours?|journée|une|des|les|est-ce|pour|dans|hiver|été|voudrais|veux|combien|chez|sans|du|et",
  en: "the|where|what|which|how|with|days?|weeks?|want|would|can|we|is|are|and|for|near|without|tonight|trip|looking",
  es: "dónde|donde|qué|cómo|días?|noche|quiero|queremos|podemos|puedo|cerca|cuánto|cuál|hay|hacer|viaje|mañana|esta|los|las|el|y",
  de: "ich|wir|wo|wie|was|und|der|die|das|ein|eine|mit|ohne|tage?n?|nacht|für|ist|sind|nicht|möchte|möchten|kann|können|heute|abend|im|zu|zum|zur|besichtigen|reise",
  it: "giorn[io]|dove|cosa|come|vorrei|vorremmo|posso|possiamo|della|dello|degli|delle|dell|nella|nell|all|sono|con il|stasera|notte|vicino|quanto|viaggio|settimana|gli|per|artigianato|preparami|insegna|e",
  pt: "onde|quero|queremos fazer|dias em|você|vocês|não|uma|noite|perto|quanto custa|gostaria|gostaríamos|posso ir|viagem|hoje|amanhã|são|com|em|os|dois",
  nl: "ik|wij|waar|hoe|wat|een|het|en|van|voor|met|zonder|dagen|dag|vanavond|kunnen|willen|graag|naar|niet|zijn|reis",
};
const WORDS = Object.entries(OWN).map(([lang, words]) => [lang as Lang, new RegExp(`(?<![\\p{L}\\p{N}])(?:${words})(?![\\p{L}\\p{N}])`, "giu")] as const);

/** Darija in Latin letters: a figure inside a word, or one of its small words. */
const DARIJA = /\p{L}[23579]|(?<!\p{L})[379]\p{L}{2}|(?<!\p{L})(?:wa[ck]?h|fin|fash|bghit|bghina|chno|chnou|kifach|ch7al|dyal|liya|ana|hna|ila|walakin|bzz?af|salam|labas|khoya|ghadi|wla|kayn|mzyan|men|nakol|nmchi|f)(?!\p{L})/iu;

/**
 * The language to answer in: the one the model read, unless the message has no word of it and clearly has those of another. "2 giorni
 * a Fes all'insegna dell'artigianato" was read as French, and answered in French. Darija and Arabic are left to the model.
 */
export function languageOf(message: string, read: Lang): Lang {
  // "Agafay o Merzouga?" was read as Arabic, and answered in it.
  if (read === "ar" && !/\p{Script=Arabic}/u.test(message)) return languageOf(message, "other");
  // Then as darija. A long message is left to the model.
  if (read === "darija" && !DARIJA.test(message) && !/\p{Script=Arabic}/u.test(message) && message.trim().split(/\s+/).length <= 6) return languageOf(message, "other");
  if (!(read in OWN) && read !== "other") return read;
  const found = WORDS.map(([lang, words]) => ({ lang, count: new Set([...message.toLowerCase().matchAll(words)].map((m) => m[0])).size })).sort((a, b) => b.count - a.count);
  const [first, second] = found;
  const own = found.find((f) => f.lang === read)?.count ?? 0;
  return own === 0 && first!.count > 1 && first!.count > second!.count ? first!.lang : read;
}
