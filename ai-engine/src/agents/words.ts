import type { Desire } from "../brain/brain.ts";
import type { Item } from "../knowledge/catalog.ts";
import type { Unplaced } from "./optimise.ts";

/** The few sentences the engine writes itself, because they must be exact. */
const WORDS = {
  fr: {
    fromMap: "Lieux trouvés sur la carte (© OpenStreetMap), pas encore vérifiés par MarocSphere : confirmez l'adresse et l'ouverture avant d'y aller.",
    budget: (total: string, n: number) => `Budget vérifié : ${total} MAD par personne pour les entrées et expériences de cet itinéraire (${n} payantes). Transport, repas, hébergement et visites privées ne sont pas compris.`,
    times: "Les heures sont des propositions : vérifiez l'ouverture des lieux et la disponibilité avant de réserver.",
    none: "Je n'ai pas pu tracer d'itinéraire avec les lieux vérifiés de MarocSphere. Essayez une autre ville.",
    book: (names: string) => `À réserver avant de partir : ${names}.`,
    leftOut: (name: string) => `${name} n'est pas dans ce programme : il ne tenait pas dans la journée.`,
    once: (name: string, day: number) => `${name} est prévu une seule fois, le jour ${day}.`,
  },
  en: {
    fromMap: "Places found on the map (© OpenStreetMap), not yet verified by MarocSphere: check the address and opening hours before you go.",
    budget: (total: string, n: number) => `Verified budget: ${total} MAD per person for the entries and experiences of this trip (${n} paid). Transport, meals, accommodation and private tours are not included.`,
    times: "Times are suggestions: check opening hours and availability before you book.",
    none: "I could not trace an itinerary with MarocSphere's verified places. Try another city.",
    book: (names: string) => `To book before you go: ${names}.`,
    leftOut: (name: string) => `${name} is not in this trip: it did not fit in the day.`,
    once: (name: string, day: number) => `${name} is planned once, on day ${day}.`,
  },
  es: {
    fromMap: "Lugares encontrados en el mapa (© OpenStreetMap), aún sin verificar por MarocSphere: confirme la dirección y el horario antes de ir.",
    budget: (total: string, n: number) => `Presupuesto verificado: ${total} MAD por persona para las entradas y experiencias de este itinerario (${n} de pago). No incluye transporte, comidas, alojamiento ni visitas privadas.`,
    times: "Las horas son propuestas: compruebe la apertura y la disponibilidad antes de reservar.",
    none: "No he podido trazar un itinerario con los lugares verificados de MarocSphere. Pruebe con otra ciudad.",
    book: (names: string) => `Hay que reservar antes de salir: ${names}.`,
    leftOut: (name: string) => `${name} no está en este programa: no cabía en el día.`,
    once: (name: string, day: number) => `${name} está previsto una sola vez, el día ${day}.`,
  },
  ar: {
    fromMap: "أماكن من الخريطة (© OpenStreetMap) لم تتحقق منها MarocSphere بعد: تأكدوا من العنوان ومواعيد الفتح قبل الذهاب.",
    budget: (total: string, n: number) => `الميزانية المؤكدة: ${total} درهم للشخص لرسوم الدخول والتجارب في هذا البرنامج (المدفوعة منها: ${n}). لا تشمل النقل والوجبات والإقامة والجولات الخاصة.`,
    times: "الأوقات مقترحة: تحققوا من مواعيد الفتح والتوفر قبل الحجز.",
    none: "لم أتمكن من رسم برنامج بالأماكن المؤكدة لدى MarocSphere. جربوا مدينة أخرى.",
    book: (names: string) => `يجب الحجز مسبقا: ${names}.`,
    leftOut: (name: string) => `${name}: غير مدرج في هذا البرنامج لأن اليوم لا يتسع له.`,
    once: (name: string, day: number) => `${name}: مبرمج مرة واحدة، في اليوم ${day}.`,
  },
};

/** `latin`: darija written in Latin letters. Whoever writes it so reads French more easily than standard Arabic. */
export function words(language: Desire["language"], latin = false) {
  if (language === "darija") return latin ? WORDS.fr : WORDS.ar;
  if (language === "amazigh") return WORDS.fr;
  return language === "other" ? WORDS.en : WORDS[language];
}

/** Below the reply of a trip: what the code took out, what it costs, from the catalogue's prices only, and what is not certain. */
export function tripFooter(items: Item[], unplaced: Unplaced[], language: Desire["language"], latin = false): string {
  const w = words(language, latin);
  const toBook = items.filter((i) => i.kind !== "LANDMARK").map((i) => i.name);
  const paid = items.filter((i) => (i.price ?? 0) > 0);
  const total = paid.reduce((sum, i) => sum + i.price!, 0) / 100;
  return [...unplaced.map(({ item, keptOn }) => (keptOn === null ? w.leftOut(item.name) : w.once(item.name, keptOn))),
    ...(toBook.length > 0 ? [w.book(toBook.join(", "))] : []),
    ...(paid.length > 0 ? [w.budget(String(total), paid.length)] : []), w.times].join("\n");
}
