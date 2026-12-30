import { createServer, type Server } from "node:http";

/**
 * A stand-in for the API's public lists, so the engine runs without Java, Docker or MongoDB.
 * Same ids, names and shapes as the API's seed (`core/seed/sets`): fictional people, approximate places.
 */
const id = (collection: number, n: number) =>
  `5eed${String(collection).padStart(4, "0")}${String(n).padStart(16, "0")}`;

const landmark = (n: number, name: string, category: string, zone: string, latitude: number, longitude: number,
    entryFee: number, description: string) =>
  ({ id: id(8, n), name, category, zone, latitude, longitude, entryFee, currency: "MAD", description });

const person = (collection: number, n: number, firstName: string, lastName: string, city: string, bio: string) =>
  ({ id: id(collection, n), firstName, lastName, city, bio, ratingAverage: 0, ratingCount: 0, visitPoint: null });

const guides = [
  { ...person(4, 1, "Hassan", "Idrissi", "Marrakech", "Guide officiel, médina et cuisine marocaine."),
    languages: ["fr", "en", "ar"], specialties: ["Médina", "Gastronomie"],
    visitPoint: { latitude: 31.6258, longitude: -7.9891, directions: "Devant la poste", hours: null },
    privateTour: { pricePerHour: 25_000, currency: "MAD", minHours: 2, maxHours: 6, minNoticeHours: 24 } },
  { ...person(4, 2, "Guide", "Deux", "Fès", "Histoire de Fès, artisanat et souks."),
    languages: ["fr", "es"], specialties: ["Histoire", "Artisanat"], privateTour: null },
];
const experience = (n: number, guide: number, title: string, category: string, city: string,
    durationMinutes: number, pricePerPerson: number) =>
  ({ id: id(10, n), title, category, city, durationMinutes, pricePerPerson, currency: "MAD", guide: guides[guide - 1] });

export const LISTS: Record<string, unknown[]> = {
  landmarks: [
    landmark(1, "Place Jemaa el-Fna", "SQUARE", "Marrakech", 31.6258, -7.9891, 0, "La place centrale de la médina, conteurs et marchés le soir."),
    landmark(2, "Mosquée Koutoubia", "MOSQUE", "Marrakech", 31.6237, -7.9937, 0, "Le minaret emblématique de Marrakech, visible de toute la ville."),
    landmark(3, "Palais de la Bahia", "PALACE", "Marrakech", 31.6216, -7.9831, 10_000, "Palais aux jardins et plafonds de cèdre peints."),
    landmark(4, "Jardin Majorelle", "GARDEN", "Marrakech", 31.6417, -8.0033, 17_000, "Jardin botanique et villa bleue Majorelle."),
    landmark(5, "Mosquée Hassan II", "MOSQUE", "Casablanca", 33.6084, -7.6326, 14_000, "Une des plus grandes mosquées du monde, ouverte aux visites guidées."),
    landmark(6, "Tour Hassan", "MONUMENT", "Rabat", 34.024, -6.8227, 0, "Minaret inachevé face au mausolée Mohammed V."),
    landmark(7, "Université Al Quaraouiyine", "MONUMENT", "Fès", 34.0646, -4.9733, 0, "Au cœur de Fès el-Bali, l'une des plus anciennes universités du monde."),
    landmark(8, "Ksar d'Aït-Ben-Haddou", "ARCHAEOLOGICAL_SITE", "Ouarzazate", 31.0472, -7.1295, 0, "Ksar en terre crue au bord de l'oued Ounila."),
    landmark(9, "Site archéologique de Volubilis", "ARCHAEOLOGICAL_SITE", "Meknès", 34.074, -5.5546, 7_000, "Ruines romaines et mosaïques au pied du Zerhoun."),
    landmark(10, "Médina de Chefchaouen", "MEDINA", "Chefchaouen", 35.1688, -5.2636, 0, "La médina bleue du Rif."),
  ],
  experiences: [
    experience(1, 1, "Les secrets de la médina", "CULTURAL", "Marrakech", 180, 30_000),
    experience(2, 1, "Cours de cuisine marocaine", "CULINARY", "Marrakech", 240, 55_000),
    experience(3, 2, "Fès el-Bali, mille ans d'histoire", "HISTORICAL", "Fès", 210, 35_000),
  ],
  artisans: [
    { ...person(3, 1, "Fatima", "Zahra", "Safi", "Potière depuis vingt ans, émaux traditionnels de Safi."), craftCategory: "POTTERY" },
    { ...person(3, 2, "Artisan", "Deux", "Fès", "Sacs et babouches en cuir tanné à Chouara."), craftCategory: "LEATHERWORK",
      visitPoint: { latitude: 34.066, longitude: -4.9716, directions: "Porte bleue", hours: "9h-18h" } },
    { ...person(3, 3, "Artisan", "Trois", "Taznakht", "Tapis tissés à la main, laine et teintures naturelles."), craftCategory: "WEAVING" },
  ],
  guides,
  products: [
    { id: id(9, 1), name: "Tajine émaillé de Safi", category: "POTTERY_CERAMICS", coverUrl: null, sale: { price: 28_000, currency: "MAD", stock: 6, inStock: true }, workshop: null, artisan: { id: id(3, 1), firstName: "Fatima", lastName: "Zahra", city: "Safi" } },
    { id: id(9, 2), name: "Babouches brodées", category: "LEATHERWORK", coverUrl: null, sale: { price: 22_000, currency: "MAD", stock: 0, inStock: false }, workshop: null, artisan: { id: id(3, 2), firstName: "Artisan", lastName: "Deux", city: "Fès" } },
    { id: id(9, 3), name: "Tapis Ouaouzguit", category: "CARPETS_RUGS", coverUrl: null, sale: { price: 90_000, currency: "MAD", stock: 0, inStock: false }, workshop: { pricePerPerson: 40_000, currency: "MAD", durationMinutes: 180, maxParticipants: 6, minNoticeHours: 48, description: null, city: "Taznakht" }, sustainabilityBadge: "GOLD", artisan: { id: id(3, 3), firstName: "Artisan", lastName: "Trois", city: "Taznakht", cooperativeName: "Coopérative Exemple" } },
  ],
  departures: [
    { id: id(23, 1), title: "Deux jours dans les ateliers de Marrakech", city: "Marrakech", status: "OPEN", joinable: true, startDate: "2027-02-08", startTime: "09:00", endDate: "2027-02-09", decideBy: "2027-02-01",
      minPeople: 4, maxPeople: 8, peopleCount: 2, pricePerPerson: 60_000, included: ["Le guide", "Les ateliers"], languages: ["fr", "en"], host: { name: "Hassan Idrissi" }, seller: null },
    { id: id(23, 2), title: "Une journée chez les potiers de Safi", city: "Safi", status: "CONFIRMED", joinable: true, startDate: "2027-02-14", startTime: "10:00", endDate: "2027-02-14", decideBy: "2027-02-10",
      minPeople: 3, maxPeople: 6, peopleCount: 4, pricePerPerson: 35_000, included: ["L'atelier"], languages: ["fr"], host: { name: null }, seller: { name: "Agence fictive" } },
    { id: id(23, 3), title: "Complet à Fès", city: "Fès", status: "CONFIRMED", joinable: false, startDate: "2027-02-20", startTime: "10:00", endDate: "2027-02-20", decideBy: "2027-02-10",
      minPeople: 3, maxPeople: 6, peopleCount: 6, pricePerPerson: 35_000, included: ["L'atelier"], languages: ["fr"], host: { name: null }, seller: null },
  ],
  "community/trips": [
    { id: id(21, 1), title: "Désert et étoiles", city: "Merzouga", startDate: "2027-03-14", endDate: "2027-03-18", places: 6, memberCount: 2, languages: ["fr"] },
    { id: id(21, 2), title: "Groupe complet", city: "Merzouga", startDate: "2027-03-14", endDate: "2027-03-18", places: 2, memberCount: 2, languages: [] },
  ],
  "community/groups": [
    { id: id(20, 1), slug: "hiking", name: { fr: "Randonnée et montagne", en: "Hiking and mountains", ar: "المشي والجبال" }, description: { fr: "Atlas, Rif et sentiers.", en: "Atlas, Rif and trails.", ar: "الأطلس والريف." }, cover: null, memberCount: 3, postCount: 1, joined: false },
  ],
};

export function createMockApi(): Server {
  return createServer((req, res) => {
    const url = new URL(req.url ?? "/", "http://mock");
    const list = LISTS[url.pathname.replace("/api/public/", "")];
    const limit = Number(url.searchParams.get("limit") ?? 20);
    const page = Number(url.searchParams.get("page") ?? 1);
    res.writeHead(list ? 200 : 404, { "content-type": "application/json" });
    res.end(JSON.stringify(list
      ? { success: true, data: list.slice((page - 1) * limit, page * limit), meta: { total: list.length, page, limit, pages: Math.ceil(list.length / limit) } }
      : { success: false, requestId: "mock", error: { code: "NOT_FOUND", message: "Not found", statusCode: 404 } }));
  });
}
