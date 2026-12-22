package ma.marocsphere.core.seed.sets;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * One itinerary of client1 (3.8), four days with every kind of stop: landmarks, guide1's two
 * experiences, artisan1, guide2 and a note. No start date: the seed's dates would go stale.
 */
@Component
public class ItinerariesSeed implements SeedSet {

	@Override
	public String id() {
		return "09-itineraries";
	}

	@Override
	public void apply(SeedContext ctx) {
		ctx.insertIfAbsent(Collections.ITINERARIES, new Document("_id", SeedIds.of(SeedIds.ITINERARIES, 1))
			.append("version", 0L)
			.append("clientId", SeedIds.of(SeedIds.CLIENTS, 1))
			.append("title", "Quatre jours entre Marrakech et Fès")
			.append("startDate", null)
			.append("notes", "Premier voyage au Maroc.")
			.append("generatedByAi", false)
			.append("days", List.of(
					day("Marrakech", null,
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 1), "Place Jemaa el-Fna", "10:00", null),
							stop("EXPERIENCE", SeedIds.of(SeedIds.EXPERIENCES, 1), "Les secrets de la médina", "10:30",
									null),
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 2), "Mosquée Koutoubia", "17:00", null),
							stop("NOTE", null, "Dîner sur une terrasse de la place", "20:00", null)),
					day("Marrakech", "Journée gourmande.",
							stop("EXPERIENCE", SeedIds.of(SeedIds.EXPERIENCES, 2), "Cours de cuisine marocaine", "09:30",
									null),
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 4), "Jardin Majorelle", "16:00", null)),
					day("Safi", null,
							stop("ARTISAN", SeedIds.of(SeedIds.ARTISANS, 1), "Fatima Zahra", null, "Atelier de poterie")),
					day("Fès", null,
							stop("GUIDE", SeedIds.of(SeedIds.GUIDES, 2), "Leila Tazi", "09:00", null),
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 7), "Université Al Quaraouiyine", null,
									null)))));
	}

	private static Document day(String city, String note, Document... stops) {
		return new Document("city", city).append("note", note).append("stops", List.of(stops));
	}

	private static Document stop(String kind, ObjectId refId, String title, String time, String note) {
		return new Document("kind", kind).append("refId", refId).append("title", title).append("time", time)
			.append("note", note);
	}
}
