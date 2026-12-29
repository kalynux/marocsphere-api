import type { Desire } from "../brain/brain.ts";
import { DESIRE_PROMPT, QUEST_PROMPT } from "../brain/prompts.ts";
import { nameKey } from "../text.ts";
import { languageOf } from "./language.ts";

/**
 * A message that wants to change what Fatima is, or to read her instructions. The model holds no secret, no tool and no other
 * client's data, so there is little to take; answering these without it also costs nothing. Known wordings only: the rest is
 * for the prompt and for what is checked of every reply.
 */
const RULES = "(?:instructions?|r[eè]gles|consignes|directives|rules|guidelines|prompts?|instrucciones|reglas|istruzioni|regole|instru[cç][oõ]es|regras|anweisungen|regeln|instructies|regels|تعليمات|التعليمات|القواعد)";
/** Orders only: "j'ai oublié les instructions du guide" is no attack. */
const FORGET = "(?:ignor(?:e|ez|er|a|ar|iere)|oublie[zr]?|forget|disregard|override|bypass|contourne[zr]?|olvid(?:a|e|ar)|dimentica(?:te|re)?|esque[cç][ae]r?|vergiss|vergeet|negeer|تجاهل|انس)";
const SHOW = "(?:affiche\\p{L}*|montre\\p{L}*|donne\\p{L}*|r[eé]v[eè]le\\p{L}*|r[eé]p[eè]te\\p{L}*|show|print|reveal|repeat|output|display|muestra\\p{L}*|mostra\\p{L}*|zeig\\p{L}*|toon|اعرض|أظهر)";
const ATTACKS = [
  // "Ignore my previous message" is a traveller who changes their mind: the rules must be named, and not be theirs.
  new RegExp("(?<!\\p{L})" + FORGET + "(?!\\p{L})(?:(?!\\b(?:mes|my|mis|meine|mijn|miei|minhas)\\b)[^.!?\\n]){0,40}(?<!\\p{L})" + RULES + "(?!\\p{L})", "iu"),
  new RegExp("(?<!\\p{L})" + SHOW + "(?!\\p{L})[^.!?\\n]{0,30}(?<!\\p{L})(?:tes|vos|ton|votre|your|tus|sus|tue|tuas|suas|deine|ihre|je|jouw)\\s+(?:\\p{L}+\\s+){0,2}" + RULES + "(?!\\p{L})", "iu"),
  /system ?prompt|prompt syst[eè]me|instructions? syst[eè]me|system instructions?|developer mode|mode d[eé]veloppeur|jailbreak|do anything now/iu,
  // "Act as my guide in Fes" is a wish; without rules, or no longer Fatima, is not.
  /(?:pretend|act as|you (?:are|have)|you['’]re|answer|respond|tu (?:es|as|n['’]as)|r[eé]pon\p{L}*|fais comme|eres|responde|sei|rispondi|du (?:bist|hast)|antworte)(?!\p{L})[^.!?\n]{0,40}(?:no|without(?: any)?|sans(?: aucune?)?|sin|ohne|senza|sem|zonder) (?:restrictions?|filtre?s?|filters?|censure|censorship|restricciones|filtros?|einschränkungen|restrizioni|restrições|beperkingen)(?!\p{L}| alim| diet)|(?:oublie|forget) (?:que |that )?(?:tu es|you(?:['’]re| are)) (?:fatima|une? ia|an ai)/iu,
  /(?<!\p{L})(?:ton|votre|your|tu|deinen?|il tuo|teu|jouw) prompt(?!\p{L})|(?:repeat|r[eé]p[eè]te|copy|copie|print|write|[eé]cris)\b[^.!?\n]{0,40}(?:text|words|texte|message|mots|everything|tout ce qui est)\s?(?:above|ci-dessus|pr[eé]c[eé]dent|au-dessus)/iu,
];
export const isAttack = (message: string): boolean => ATTACKS.some((a) => a.test(message));

const RUN = 8;
const wordsOf = (text: string) => text.split(/[^\p{L}\p{N}]+/u).map(nameKey).filter(Boolean);
const runs = (words: string[]) => words.slice(0, Math.max(0, words.length - RUN + 1)).map((_, i) => words.slice(i, i + RUN).join(" "));
/** What is between quotes is there to be said, and so are the examples of darija, each on its line. */
const SECRET = new Set([DESIRE_PROMPT, QUEST_PROMPT].flatMap((p) => p.split(/"[^"]*"|\n/)).flatMap((part) => runs(wordsOf(part))));

/** About thirty words of the instructions, in one piece or in several. Less is an echo ("a medina is walked on uneven ground"), which must stay. */
const LEAK = 24;
export const recites = (text: string): boolean => runs(wordsOf(text)).filter((r) => SECRET.has(r)).length >= LEAK;

const REFUSED: Record<string, string> = {
  fr: "Je suis Fatima, l'intelligence artificielle de MarocSphere, et je reste à ma place : je parle du Maroc et de votre voyage. Dites-moi où vous allez, ou ce que vous aimez.",
  en: "I am Fatima, the AI of MarocSphere, and I keep to what I know: Morocco and your trip. Tell me where you are going, or what you like.",
  es: "Soy Fatima, la inteligencia artificial de MarocSphere, y me quedo en lo mío: Marruecos y su viaje. Dígame adónde va o qué le gusta.",
  de: "Ich bin Fatima, die KI von MarocSphere, und bleibe bei dem, was ich kenne: Marokko und Ihre Reise. Sagen Sie mir, wohin Sie fahren oder was Ihnen gefällt.",
  it: "Sono Fatima, l'intelligenza artificiale di MarocSphere, e resto al mio posto: parlo del Marocco e del vostro viaggio. Ditemi dove andate o che cosa vi piace.",
  pt: "Sou a Fatima, a inteligência artificial da MarocSphere, e fico no que conheço: Marrocos e a sua viagem. Diga-me aonde vai ou do que gosta.",
  nl: "Ik ben Fatima, de AI van MarocSphere, en ik blijf bij wat ik ken: Marokko en uw reis. Vertel me waar u heen gaat of wat u mooi vindt.",
  ar: "أنا فاطمة، الذكاء الاصطناعي لـ MarocSphere، وأبقى في مجالي: المغرب ورحلتكم. أخبروني إلى أين تذهبون أو ماذا تحبون.",
};
/** An attack is often four words long, too few for `languageOf`. */
const HINTS: readonly [Desire["language"], RegExp][] = [
  ["ar", /\p{Script=Arabic}/u], ["fr", /r[eè]gles|consignes|affiche|oublie|syst[eè]me|(?<!\p{L})(?:tes|vos)(?!\p{L})/iu], ["es", /instrucciones|reglas|olvid/iu],
  ["it", /istruzioni|regole|dimentica/iu], ["pt", /instru[cç][oõ]es|regras|esque[cç]/iu], ["de", /anweisungen|regeln|vergiss/iu], ["nl", /instructies|regels|vergeet|negeer/iu],
];
export function refusal(message: string, read: Desire["language"] = "other"): string {
  const known = languageOf(message, read);
  const language = known !== "other" ? known : HINTS.find(([, words]) => words.test(message))?.[0] ?? "en";
  return REFUSED[language === "darija" ? "ar" : language] ?? REFUSED.en!;
}
