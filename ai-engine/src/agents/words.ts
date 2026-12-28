import type { Desire } from "../brain/brain.ts";
import type { Item } from "../knowledge/catalog.ts";
import type { Unplaced } from "./optimise.ts";

/** The few sentences the engine writes itself, because they must be exact. */
const WORDS = {
  fr: {
    near: (name: string) => `à côté de : ${name}`,
    kinds: { "restaurant": "restaurant", "cafe": "café", "bureau de change": "bureau de change", "cinema": "cinéma", "theatre": "théâtre", "nightclub": "boîte de nuit", "casino": "casino", "bar": "bar", "pharmacy": "pharmacie", "hospital": "hôpital ou clinique", "police": "police", "bus station": "gare routière", "marketplace": "marché", "public bath": "hammam ou bains", "hotel": "hôtel", "guest house": "maison d'hôtes ou riad", "hostel": "auberge", "attraction": "à voir", "museum": "musée", "gallery": "galerie", "viewpoint": "point de vue", "theme park": "parc d'attractions", "zoo": "zoo", "mall": "centre commercial", "craft": "artisanat", "carpet": "tapis", "leather": "cuir", "pottery": "poterie", "park": "parc", "garden": "jardin", "water park": "parc aquatique", "station": "gare" } as Record<string, string>,
    fromMap: "Lieux trouvés sur la carte (© OpenStreetMap), pas encore vérifiés par MarocSphere : confirmez l'adresse et l'ouverture avant d'y aller.",
    budget: (total: string, n: number) => `Budget vérifié : ${total} MAD par personne pour les entrées et expériences de cet itinéraire (${n} payantes). Transport, repas, hébergement et visites privées ne sont pas compris.`,
    times: "Les heures sont des propositions : vérifiez l'ouverture des lieux et la disponibilité avant de réserver.",
    none: "Je n'ai pas pu tracer d'itinéraire avec les lieux vérifiés de MarocSphere. Essayez une autre ville.",
    book: (names: string) => `À réserver avant de partir : ${names}.`,
    leftOut: (name: string) => `${name} n'est pas dans ce programme : il ne tenait pas dans la journée.`,
    once: (name: string, day: number) => `${name} est prévu une seule fois, le jour ${day}.`,
  },
  en: {
    near: (name: string) => `near ${name}`,
    kinds: { "restaurant": "restaurant", "cafe": "café", "bureau de change": "exchange office", "cinema": "cinema", "theatre": "theatre", "nightclub": "nightclub", "casino": "casino", "bar": "bar", "pharmacy": "pharmacy", "hospital": "hospital or clinic", "police": "police", "bus station": "bus station", "marketplace": "market", "public bath": "hammam or baths", "hotel": "hotel", "guest house": "guest house or riad", "hostel": "hostel", "attraction": "sight", "museum": "museum", "gallery": "gallery", "viewpoint": "viewpoint", "theme park": "theme park", "zoo": "zoo", "mall": "shopping centre", "craft": "crafts", "carpet": "carpets", "leather": "leather", "pottery": "pottery", "park": "park", "garden": "garden", "water park": "water park", "station": "station" } as Record<string, string>,
    fromMap: "Places found on the map (© OpenStreetMap), not yet verified by MarocSphere: check the address and opening hours before you go.",
    budget: (total: string, n: number) => `Verified budget: ${total} MAD per person for the entries and experiences of this trip (${n} paid). Transport, meals, accommodation and private tours are not included.`,
    times: "Times are suggestions: check opening hours and availability before you book.",
    none: "I could not trace an itinerary with MarocSphere's verified places. Try another city.",
    book: (names: string) => `To book before you go: ${names}.`,
    leftOut: (name: string) => `${name} is not in this trip: it did not fit in the day.`,
    once: (name: string, day: number) => `${name} is planned once, on day ${day}.`,
  },
  es: {
    near: (name: string) => `cerca de: ${name}`,
    kinds: { "restaurant": "restaurante", "cafe": "café", "bureau de change": "oficina de cambio", "cinema": "cine", "theatre": "teatro", "nightclub": "discoteca", "casino": "casino", "bar": "bar", "pharmacy": "farmacia", "hospital": "hospital o clínica", "police": "policía", "bus station": "estación de autobuses", "marketplace": "mercado", "public bath": "hammam o baños", "hotel": "hotel", "guest house": "casa de huéspedes o riad", "hostel": "albergue", "attraction": "lugar de interés", "museum": "museo", "gallery": "galería", "viewpoint": "mirador", "theme park": "parque de atracciones", "zoo": "zoo", "mall": "centro comercial", "craft": "artesanía", "carpet": "alfombras", "leather": "cuero", "pottery": "cerámica", "park": "parque", "garden": "jardín", "water park": "parque acuático", "station": "estación" } as Record<string, string>,
    fromMap: "Lugares encontrados en el mapa (© OpenStreetMap), aún sin verificar por MarocSphere: confirme la dirección y el horario antes de ir.",
    budget: (total: string, n: number) => `Presupuesto verificado: ${total} MAD por persona para las entradas y experiencias de este itinerario (${n} de pago). No incluye transporte, comidas, alojamiento ni visitas privadas.`,
    times: "Las horas son propuestas: compruebe la apertura y la disponibilidad antes de reservar.",
    none: "No he podido trazar un itinerario con los lugares verificados de MarocSphere. Pruebe con otra ciudad.",
    book: (names: string) => `Hay que reservar antes de salir: ${names}.`,
    leftOut: (name: string) => `${name} no está en este programa: no cabía en el día.`,
    once: (name: string, day: number) => `${name} está previsto una sola vez, el día ${day}.`,
  },
  ar: {
    near: (name: string) => `بالقرب من: ${name}`,
    kinds: { "restaurant": "مطعم", "cafe": "مقهى", "bureau de change": "مكتب صرف", "cinema": "سينما", "theatre": "مسرح", "nightclub": "ملهى ليلي", "casino": "كازينو", "bar": "بار", "pharmacy": "صيدلية", "hospital": "مستشفى أو مصحة", "police": "شرطة", "bus station": "محطة الحافلات", "marketplace": "سوق", "public bath": "حمام", "hotel": "فندق", "guest house": "دار ضيافة أو رياض", "hostel": "نزل", "attraction": "معلمة", "museum": "متحف", "gallery": "رواق فني", "viewpoint": "إطلالة", "theme park": "مدينة ألعاب", "zoo": "حديقة حيوانات", "mall": "مركز تجاري", "craft": "صناعة تقليدية", "carpet": "زرابي", "leather": "جلد", "pottery": "فخار", "park": "منتزه", "garden": "حديقة", "water park": "ألعاب مائية", "station": "محطة القطار" } as Record<string, string>,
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
