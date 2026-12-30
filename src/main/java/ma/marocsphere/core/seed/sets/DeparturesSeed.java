package ma.marocsphere.core.seed.sets;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import org.bson.Document;
import org.springframework.stereotype.Component;

/** Two invented departures that say so (D-213): a guide's, and a cooperative's, whose page is only on a preview. */
@Component
public class DeparturesSeed implements SeedSet {

	private static final int CLIENT1 = 4;
	private static final int HASSAN = 1;
	private static final int HASSAN_USER = 9;

	@Override
	public String id() {
		return "18-departures";
	}

	@Override
	public void apply(SeedContext ctx) {
		departure(ctx, 1, new Document("hostType", "GUIDE").append("guideId", SeedIds.of(SeedIds.GUIDES, HASSAN))
			.append("hostUserId", SeedIds.of(SeedIds.USERS, HASSAN_USER)), "Deux jours dans les ateliers de Marrakech",
				"Départ fictif, pour la démonstration. On entre dans les ateliers de la médina, à petits pas, et on laisse du temps à ceux qui y travaillent.",
				"Marrakech", "Place Jemaa el-Fna, devant la poste", 40, 2, 4, 8, 2, 60_000L, List.of("fr", "en"),
				List.of("Le guide pendant les deux jours", "L'atelier de poterie"),
				List.of(step(1, "La médina par ses ateliers", "Dinandiers, tanneurs et menuisiers."),
						step(2, "Atelier de poterie", "Chacun repart avec sa pièce.")));
		ctx.insertIfAbsent(Collections.DEPARTURE_SEATS, new Document("_id", SeedIds.of(SeedIds.DEPARTURE_SEATS, 1))
			.append("departureId", SeedIds.of(SeedIds.DEPARTURES, 1))
			.append("userId", SeedIds.of(SeedIds.USERS, CLIENT1))
			.append("status", "JOINED")
			.append("people", 2)
			.append("note", "Nous venons à deux.")
			.append("adultConfirmedAt", ctx.now())
			.append("statusAt", ctx.now()));

		departure(ctx, 2, new Document("hostType", "COOPERATIVE")
			.append("cooperativeId", SeedIds.of(SeedIds.COOPERATIVES, CooperativesSeed.POTTERY_SAFI))
			.append("artisanId", SeedIds.of(SeedIds.ARTISANS, 1)),
				"Une journée chez les potiers de Safi",
				"Départ fictif, pour la démonstration. De la terre au four : une journée avec les potiers de la colline, repas partagé compris.",
				"Safi", "Colline des Potiers, à l'entrée", 25, 1, 3, 10, 0, 35_000L, List.of("fr", "ar"),
				List.of("L'atelier et l'argile", "Le repas de midi"),
				List.of(step(1, "Visite des fours", null), step(1, "Atelier de tournage", "Deux heures, avec un potier.")));
	}

	private static Document step(int day, String title, String details) {
		return new Document("day", day).append("title", title).append("details", details);
	}

	private static void departure(SeedContext ctx, int n, Document host, String title, String description, String city,
			String meetingPoint, int inDays, int days, int min, int max, int people, long price, List<String> languages,
			List<String> included, List<Document> programme) {
		LocalDate start = LocalDate.ofInstant(ctx.now().toInstant(), ZoneId.systemDefault()).plusDays(inDays);
		Document doc = new Document("_id", SeedIds.of(SeedIds.DEPARTURES, n)).append("version", 0L);
		doc.putAll(host);
		ctx.insertIfAbsent(Collections.DEPARTURES, doc.append("status", "OPEN")
			.append("approvedAt", ctx.now())
			.append("title", title)
			.append("description", description)
			.append("city", city)
			.append("cityKey", NameKey.of(city))
			.append("meetingPoint", meetingPoint)
			.append("startDate", date(start))
			.append("startTime", "09:00")
			.append("endDate", date(start.plusDays(days - 1L)))
			.append("decideBy", date(start.minusDays(7)))
			.append("minPeople", min)
			.append("maxPeople", max)
			.append("peopleCount", people)
			.append("pricePerPerson", price)
			.append("currency", "MAD")
			.append("included", included)
			.append("programme", programme)
			.append("languages", languages));
		// The days its guide or artisan keeps for it.
		boolean guide = host.containsKey("guideId");
		ctx.insertIfAbsent(Collections.PROVIDER_HOLDS, new Document("_id", SeedIds.of(SeedIds.DEPARTURES, n))
			.append("providerType", guide ? "GUIDE" : "ARTISAN")
			.append("providerId", host.get(guide ? "guideId" : "artisanId"))
			.append("startAt", Date.from(start.atTime(9, 0).atZone(SlotCalculator.ZONE).toInstant()))
			.append("endAt", Date.from(start.plusDays(days).atStartOfDay(SlotCalculator.ZONE).toInstant())));
	}

	/** As the API stores a day without an hour. */
	private static Date date(LocalDate day) {
		return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}
}
