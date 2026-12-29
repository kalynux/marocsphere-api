import type { Desire } from "../brain/brain.ts";
import type { Item } from "../knowledge/catalog.ts";
import { road, roadTime } from "../knowledge/practical.ts";
import { inLatin } from "../brain/prompts.ts";
import { sentences, townKey } from "../text.ts";
import type { Unplaced } from "./optimise.ts";

/** The few sentences the engine writes itself, because they must be exact. */
const WORDS = {
  fr: {
    town: "Dans quelle ville êtes-vous ?",
    airportTaxi: "Entre l'aéroport de Marrakech et la ville : le compteur pour un trajet court, 50 à 70 dirhams si c'est loin, et jamais plus de 10 euros.",
    themselves: (names: string) => `Fiches écrites par les personnes elles-mêmes : ${names}.`,
    near: (name: string) => `à côté de : ${name}`,
    kinds: { "restaurant": "restaurant", "cafe": "café", "bureau de change": "bureau de change", "cinema": "cinéma", "theatre": "théâtre", "nightclub": "boîte de nuit", "casino": "casino", "bar": "bar", "pharmacy": "pharmacie", "hospital": "hôpital ou clinique", "police": "police", "bus station": "gare routière", "marketplace": "marché", "public bath": "hammam ou bains", "hotel": "hôtel", "guest house": "maison d'hôtes ou riad", "hostel": "auberge", "attraction": "à voir", "museum": "musée", "gallery": "galerie", "viewpoint": "point de vue", "theme park": "parc d'attractions", "zoo": "zoo", "mall": "centre commercial", "craft": "artisanat", "carpet": "tapis", "leather": "cuir", "pottery": "poterie", "park": "parc", "garden": "jardin", "water park": "parc aquatique", "station": "gare" } as Record<string, string>,
    fromMap: "Lieux trouvés sur la carte (© OpenStreetMap), pas encore vérifiés par MarocSphere : confirmez l'adresse et l'ouverture avant d'y aller.",
    budget: (total: string, n: number) => `Budget vérifié : ${total} MAD par personne pour les entrées et expériences de cet itinéraire (${n} payantes). Transport, repas, hébergement et visites privées ne sont pas compris.`,
    times: "Les heures sont des propositions : vérifiez l'ouverture des lieux et la disponibilité avant de réserver.",
    none: "Je n'ai pas pu tracer d'itinéraire avec les lieux vérifiés de MarocSphere. Essayez une autre ville.",
    book: (names: string) => `À réserver avant de partir : ${names}.`,
    leftOut: (names: string) => `Pas dans ce programme, faute de temps : ${names}.`,
    once: (name: string, day: number) => `${name} est prévu une seule fois, le jour ${day}.`,
  },
  en: {
    town: "Which town are you in?",
    airportTaxi: "Between Marrakech airport and the city: the meter for a short ride, 50 to 70 dirhams if it is far, and never more than 10 euros.",
    themselves: (names: string) => `Profiles written by the people themselves: ${names}.`,
    near: (name: string) => `near ${name}`,
    kinds: { "restaurant": "restaurant", "cafe": "café", "bureau de change": "exchange office", "cinema": "cinema", "theatre": "theatre", "nightclub": "nightclub", "casino": "casino", "bar": "bar", "pharmacy": "pharmacy", "hospital": "hospital or clinic", "police": "police", "bus station": "bus station", "marketplace": "market", "public bath": "hammam or baths", "hotel": "hotel", "guest house": "guest house or riad", "hostel": "hostel", "attraction": "sight", "museum": "museum", "gallery": "gallery", "viewpoint": "viewpoint", "theme park": "theme park", "zoo": "zoo", "mall": "shopping centre", "craft": "crafts", "carpet": "carpets", "leather": "leather", "pottery": "pottery", "park": "park", "garden": "garden", "water park": "water park", "station": "station" } as Record<string, string>,
    fromMap: "Places found on the map (© OpenStreetMap), not yet verified by MarocSphere: check the address and opening hours before you go.",
    budget: (total: string, n: number) => `Verified budget: ${total} MAD per person for the entries and experiences of this trip (${n} paid). Transport, meals, accommodation and private tours are not included.`,
    times: "Times are suggestions: check opening hours and availability before you book.",
    none: "I could not trace an itinerary with MarocSphere's verified places. Try another city.",
    book: (names: string) => `To book before you go: ${names}.`,
    leftOut: (names: string) => `Not in this trip, for lack of time: ${names}.`,
    once: (name: string, day: number) => `${name} is planned once, on day ${day}.`,
  },
  es: {
    town: "¿En qué ciudad está?",
    airportTaxi: "Entre el aeropuerto de Marrakech y la ciudad: el taxímetro para un trayecto corto, de 50 a 70 dirhams si está lejos, y nunca más de 10 euros.",
    themselves: (names: string) => `Fichas escritas por las propias personas: ${names}.`,
    near: (name: string) => `cerca de: ${name}`,
    kinds: { "restaurant": "restaurante", "cafe": "café", "bureau de change": "oficina de cambio", "cinema": "cine", "theatre": "teatro", "nightclub": "discoteca", "casino": "casino", "bar": "bar", "pharmacy": "farmacia", "hospital": "hospital o clínica", "police": "policía", "bus station": "estación de autobuses", "marketplace": "mercado", "public bath": "hammam o baños", "hotel": "hotel", "guest house": "casa de huéspedes o riad", "hostel": "albergue", "attraction": "lugar de interés", "museum": "museo", "gallery": "galería", "viewpoint": "mirador", "theme park": "parque de atracciones", "zoo": "zoo", "mall": "centro comercial", "craft": "artesanía", "carpet": "alfombras", "leather": "cuero", "pottery": "cerámica", "park": "parque", "garden": "jardín", "water park": "parque acuático", "station": "estación" } as Record<string, string>,
    fromMap: "Lugares encontrados en el mapa (© OpenStreetMap), aún sin verificar por MarocSphere: confirme la dirección y el horario antes de ir.",
    budget: (total: string, n: number) => `Presupuesto verificado: ${total} MAD por persona para las entradas y experiencias de este itinerario (${n} de pago). No incluye transporte, comidas, alojamiento ni visitas privadas.`,
    times: "Las horas son propuestas: compruebe la apertura y la disponibilidad antes de reservar.",
    none: "No he podido trazar un itinerario con los lugares verificados de MarocSphere. Pruebe con otra ciudad.",
    book: (names: string) => `Hay que reservar antes de salir: ${names}.`,
    leftOut: (names: string) => `Fuera de este programa, por falta de tiempo: ${names}.`,
    once: (name: string, day: number) => `${name} está previsto una sola vez, el día ${day}.`,
  },
  de: {
    town: "In welcher Stadt sind Sie?",
    airportTaxi: "Zwischen dem Flughafen Marrakesch und der Stadt: der Taxameter für eine kurze Fahrt, 50 bis 70 Dirham, wenn es weit ist, und nie mehr als 10 Euro.",
    themselves: (names: string) => `Von den Personen selbst verfasste Profile: ${names}.`,
    near: (name: string) => `in der Nähe von: ${name}`,
    kinds: { "restaurant": "Restaurant", "cafe": "Café", "bureau de change": "Wechselstube", "cinema": "Kino", "theatre": "Theater", "nightclub": "Nachtclub", "casino": "Casino", "bar": "Bar", "pharmacy": "Apotheke", "hospital": "Krankenhaus oder Klinik", "police": "Polizei", "bus station": "Busbahnhof", "marketplace": "Markt", "public bath": "Hammam oder Bad", "hotel": "Hotel", "guest house": "Gästehaus oder Riad", "hostel": "Hostel", "attraction": "Sehenswürdigkeit", "museum": "Museum", "gallery": "Galerie", "viewpoint": "Aussichtspunkt", "theme park": "Freizeitpark", "zoo": "Zoo", "mall": "Einkaufszentrum", "craft": "Kunsthandwerk", "carpet": "Teppiche", "leather": "Lederwaren", "pottery": "Keramik", "park": "Park", "garden": "Garten", "water park": "Wasserpark", "station": "Bahnhof" } as Record<string, string>,
    fromMap: "Orte von der Karte (© OpenStreetMap), von MarocSphere noch nicht geprüft: Bitte Adresse und Öffnungszeiten vorher bestätigen.",
    budget: (total: string, n: number) => `Geprüftes Budget: ${total} MAD pro Person für die Eintritte und Erlebnisse dieser Reise (${n} kostenpflichtig). Transport, Mahlzeiten, Unterkunft und private Führungen sind nicht enthalten.`,
    times: "Die Uhrzeiten sind Vorschläge: Bitte Öffnungszeiten und Verfügbarkeit vor der Buchung prüfen.",
    none: "Mit den geprüften Orten von MarocSphere konnte ich keine Route erstellen. Versuchen Sie es mit einer anderen Stadt.",
    book: (names: string) => `Vor der Reise zu buchen: ${names}.`,
    leftOut: (names: string) => `Aus Zeitgründen nicht in diesem Programm: ${names}.`,
    once: (name: string, day: number) => `${name} ist nur einmal vorgesehen, an Tag ${day}.`,
  },
  it: {
    town: "In quale città siete?",
    airportTaxi: "Tra l'aeroporto di Marrakech e la città: il tassametro per un tragitto breve, da 50 a 70 dirham se è lontano, e mai più di 10 euro.",
    themselves: (names: string) => `Schede scritte dalle persone stesse: ${names}.`,
    near: (name: string) => `vicino a: ${name}`,
    kinds: { "restaurant": "ristorante", "cafe": "caffè", "bureau de change": "ufficio di cambio", "cinema": "cinema", "theatre": "teatro", "nightclub": "discoteca", "casino": "casinò", "bar": "bar", "pharmacy": "farmacia", "hospital": "ospedale o clinica", "police": "polizia", "bus station": "stazione degli autobus", "marketplace": "mercato", "public bath": "hammam o bagni", "hotel": "hotel", "guest house": "guest house o riad", "hostel": "ostello", "attraction": "da vedere", "museum": "museo", "gallery": "galleria", "viewpoint": "punto panoramico", "theme park": "parco divertimenti", "zoo": "zoo", "mall": "centro commerciale", "craft": "artigianato", "carpet": "tappeti", "leather": "pelletteria", "pottery": "ceramiche", "park": "parco", "garden": "giardino", "water park": "parco acquatico", "station": "stazione" } as Record<string, string>,
    fromMap: "Luoghi trovati sulla mappa (© OpenStreetMap), non ancora verificati da MarocSphere: confermate indirizzo e orari prima di andarci.",
    budget: (total: string, n: number) => `Budget verificato: ${total} MAD a persona per gli ingressi e le esperienze di questo itinerario (${n} a pagamento). Trasporti, pasti, alloggio e visite private non sono inclusi.`,
    times: "Gli orari sono proposte: verificate apertura e disponibilità prima di prenotare.",
    none: "Non sono riuscita a creare un itinerario con i luoghi verificati di MarocSphere. Provate un'altra città.",
    book: (names: string) => `Da prenotare prima di partire: ${names}.`,
    leftOut: (names: string) => `Non in questo programma, per mancanza di tempo: ${names}.`,
    once: (name: string, day: number) => `${name} è previsto una sola volta, il giorno ${day}.`,
  },
  pt: {
    town: "Em que cidade está?",
    airportTaxi: "Entre o aeroporto de Marraquexe e a cidade: o taxímetro para um trajeto curto, 50 a 70 dirhams se for longe, e nunca mais de 10 euros.",
    themselves: (names: string) => `Fichas escritas pelas próprias pessoas: ${names}.`,
    near: (name: string) => `perto de: ${name}`,
    kinds: { "restaurant": "restaurante", "cafe": "café", "bureau de change": "casa de câmbio", "cinema": "cinema", "theatre": "teatro", "nightclub": "discoteca", "casino": "casino", "bar": "bar", "pharmacy": "farmácia", "hospital": "hospital ou clínica", "police": "polícia", "bus station": "estação rodoviária", "marketplace": "mercado", "public bath": "hammam ou banhos", "hotel": "hotel", "guest house": "casa de hóspedes ou riad", "hostel": "hostel", "attraction": "a visitar", "museum": "museu", "gallery": "galeria", "viewpoint": "miradouro", "theme park": "parque de diversões", "zoo": "jardim zoológico", "mall": "centro comercial", "craft": "artesanato", "carpet": "tapetes", "leather": "artigos de couro", "pottery": "cerâmica", "park": "parque", "garden": "jardim", "water park": "parque aquático", "station": "estação" } as Record<string, string>,
    fromMap: "Lugares encontrados no mapa (© OpenStreetMap), ainda não verificados pela MarocSphere: confirme a morada e o horário antes de ir.",
    budget: (total: string, n: number) => `Orçamento verificado: ${total} MAD por pessoa para as entradas e experiências deste itinerário (${n} pagas). Transporte, refeições, alojamento e visitas privadas não estão incluídos.`,
    times: "As horas são sugestões: verifique a abertura e a disponibilidade antes de reservar.",
    none: "Não consegui traçar um itinerário com os lugares verificados da MarocSphere. Experimente outra cidade.",
    book: (names: string) => `A reservar antes de partir: ${names}.`,
    leftOut: (names: string) => `Fora deste programa, por falta de tempo: ${names}.`,
    once: (name: string, day: number) => `${name} está previsto uma só vez, no dia ${day}.`,
  },
  nl: {
    town: "In welke stad bent u?",
    airportTaxi: "Tussen de luchthaven van Marrakech en de stad: de taximeter voor een korte rit, 50 tot 70 dirham als het ver is, en nooit meer dan 10 euro.",
    themselves: (names: string) => `Profielen geschreven door de personen zelf: ${names}.`,
    near: (name: string) => `in de buurt van: ${name}`,
    kinds: { "restaurant": "restaurant", "cafe": "café", "bureau de change": "wisselkantoor", "cinema": "bioscoop", "theatre": "theater", "nightclub": "nachtclub", "casino": "casino", "bar": "bar", "pharmacy": "apotheek", "hospital": "ziekenhuis of kliniek", "police": "politie", "bus station": "busstation", "marketplace": "markt", "public bath": "hammam of badhuis", "hotel": "hotel", "guest house": "pension of riad", "hostel": "hostel", "attraction": "bezienswaardigheid", "museum": "museum", "gallery": "galerie", "viewpoint": "uitzichtpunt", "theme park": "pretpark", "zoo": "dierentuin", "mall": "winkelcentrum", "craft": "ambachten", "carpet": "tapijten", "leather": "leer", "pottery": "aardewerk", "park": "park", "garden": "tuin", "water park": "waterpark", "station": "station" } as Record<string, string>,
    fromMap: "Plaatsen gevonden op de kaart (© OpenStreetMap), nog niet gecontroleerd door MarocSphere: controleer het adres en de openingstijden voordat u gaat.",
    budget: (total: string, n: number) => `Gecontroleerd budget: ${total} MAD per persoon voor de toegang en ervaringen van deze reis (${n} betaald). Vervoer, maaltijden, verblijf en privérondleidingen zijn niet inbegrepen.`,
    times: "De tijden zijn voorstellen: controleer openingstijden en beschikbaarheid voordat u boekt.",
    none: "Ik kon geen route maken met de gecontroleerde plaatsen van MarocSphere. Probeer een andere stad.",
    book: (names: string) => `Vooraf te boeken: ${names}.`,
    leftOut: (names: string) => `Niet in dit programma, wegens tijdgebrek: ${names}.`,
    once: (name: string, day: number) => `${name} staat één keer gepland, op dag ${day}.`,
  },
  ar: {
    town: "في أي مدينة أنتم؟",
    airportTaxi: "بين مطار مراكش والمدينة: العداد للمسافة القصيرة، ومن 50 إلى 70 درهما إذا كان المكان بعيدا، ولا أكثر من 10 يورو أبدا.",
    themselves: (names: string) => `بطاقات كتبها أصحابها بأنفسهم: ${names}.`,
    near: (name: string) => `بالقرب من: ${name}`,
    kinds: { "restaurant": "مطعم", "cafe": "مقهى", "bureau de change": "مكتب صرف", "cinema": "سينما", "theatre": "مسرح", "nightclub": "ملهى ليلي", "casino": "كازينو", "bar": "بار", "pharmacy": "صيدلية", "hospital": "مستشفى أو مصحة", "police": "شرطة", "bus station": "محطة الحافلات", "marketplace": "سوق", "public bath": "حمام", "hotel": "فندق", "guest house": "دار ضيافة أو رياض", "hostel": "نزل", "attraction": "معلمة", "museum": "متحف", "gallery": "رواق فني", "viewpoint": "إطلالة", "theme park": "مدينة ألعاب", "zoo": "حديقة حيوانات", "mall": "مركز تجاري", "craft": "صناعة تقليدية", "carpet": "زرابي", "leather": "جلد", "pottery": "فخار", "park": "منتزه", "garden": "حديقة", "water park": "ألعاب مائية", "station": "محطة القطار" } as Record<string, string>,
    fromMap: "أماكن من الخريطة (© OpenStreetMap) لم تتحقق منها MarocSphere بعد: تأكدوا من العنوان ومواعيد الفتح قبل الذهاب.",
    budget: (total: string, n: number) => `الميزانية المؤكدة: ${total} درهم للشخص لرسوم الدخول والتجارب في هذا البرنامج (المدفوعة منها: ${n}). لا تشمل النقل والوجبات والإقامة والجولات الخاصة.`,
    times: "الأوقات مقترحة: تحققوا من مواعيد الفتح والتوفر قبل الحجز.",
    none: "لم أتمكن من رسم برنامج بالأماكن المؤكدة لدى MarocSphere. جربوا مدينة أخرى.",
    book: (names: string) => `يجب الحجز مسبقا: ${names}.`,
    leftOut: (names: string) => `غير مدرج في هذا البرنامج لضيق الوقت: ${names}.`,
    once: (name: string, day: number) => `${name}: مبرمج مرة واحدة، في اليوم ${day}.`,
  },
};

/** `latin`: darija written in Latin letters. Whoever writes it so reads French more easily than standard Arabic. */
export function words(language: Desire["language"], latin = false) {
  if (language === "darija") return latin ? WORDS.fr : WORDS.ar;
  if (language === "amazigh") return WORDS.fr;
  return language === "other" ? WORDS.en : WORDS[language];
}

/** The long roads of a trip, from the map's own figures: a plan that hides them is a bad surprise. */
export function roadsOf(cities: string[]): string {
  const legs = cities.flatMap((to, i) => { const r = i > 0 ? road(cities[i - 1]!, to) : null; return r ? [`${cities[i - 1]} → ${to} : ≈ ${r.km} km, ${roadTime(r.minutes)}`] : []; });
  return [...new Set(legs)].join("\n");
}

/** Below the reply of a trip: what the code took out, what it costs, from the catalogue's prices only, and what is not certain. */
export function tripFooter(items: Item[], unplaced: Unplaced[], language: Desire["language"], latin = false): string {
  const w = words(language, latin);
  const toBook = items.filter((i) => i.kind !== "LANDMARK").map((i) => i.name);
  const paid = items.filter((i) => (i.price ?? 0) > 0);
  const total = paid.reduce((sum, i) => sum + i.price!, 0) / 100;
  const leftOut = unplaced.filter((u) => u.keptOn === null).map((u) => u.item.name);
  return [...(leftOut.length > 0 ? [w.leftOut(leftOut.join(", "))] : []), ...unplaced.flatMap(({ item, keptOn }) => (keptOn === null ? [] : [w.once(item.name, keptOn)])),
    ...(toBook.length > 0 ? [w.book(toBook.join(", "))] : []),
    ...(paid.length > 0 ? [w.budget(String(total), paid.length)] : []), w.times].join("\n");
}

/** Where the engine knows a person from: what an artisan or a guide says of themselves is not what MarocSphere checked. */
const AIRPORT = /a[eéè]rop|airport|flughafen|luchthaven|مطار|(?<!\p{L})(?:l)?matar(?!\p{L})/iu;
const TAXI = /taxi|طاكسي|تاكسي/iu;
/** The owner's fares of Marrakech airport: whoever asks gets them whole, whatever the model wrote or the checks took out of its reply. */
export function withAirportTaxi(reply: string, message: string, desire: Desire): string {
  if (!AIRPORT.test(message) || !TAXI.test(message) || !desire.cities.some((c) => townKey(c) === "marrakech")
    || (/(?<!\d)50(?!\d)/.test(reply) && /(?<!\d)70(?!\d)/.test(reply))) return reply;
  const rest = sentences(reply).filter((s) => !/(?<!\d)10\s*(?:€|euro|يورو)/iu.test(s)).join("").trim();
  return [words(desire.language, inLatin(message)).airportTaxi, rest].filter(Boolean).join(" ");
}

export function presentedBy(items: Item[], language: Desire["language"], latin = false): string {
  const names = [...new Set(items.filter((i) => i.kind === "ARTISAN" || i.kind === "GUIDE").map((i) => i.name))];
  return names.length > 0 ? words(language, latin).themselves(names.join(", ")) : "";
}
