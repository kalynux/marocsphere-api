package ma.marocsphere.core.seed.sets;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.migrations.M0028Community;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * Two travel groups of the two clients (D-212): one they are both in, with a discussion and proposals, and one that
 * waits for its organiser's answer.
 */
@Component
public class TripGroupsSeed implements SeedSet {

	private static final int CLIENT1 = 4;
	private static final int CLIENT2 = 5;

	@Override
	public String id() {
		return "17-travel-groups";
	}

	@Override
	public void apply(SeedContext ctx) {
		trip(ctx, 1, CLIENT1, "Fès par ses artisans", "Trois jours dans les ateliers de la médina, sans se presser.", "Fès",
				60, 3, 6, 2, List.of("fr", "en"), 3);
		member(ctx, 1, 1, CLIENT1, "MEMBER", true, null);
		member(ctx, 2, 1, CLIENT2, "MEMBER", false, "I love pottery, and I have never been to Fès.");
		message(ctx, 1, 1, 1, CLIENT1, 20, "Bienvenue ! On commence par la médina le premier matin ?");
		message(ctx, 2, 1, 2, CLIENT2, 19, "Yes, with a guide if we can find one we all like.");
		proposal(ctx, 1, 1, CLIENT1, 1, "LANDMARK", SeedIds.LANDMARKS, 7, "Université Al Quaraouiyine",
				List.of(CLIENT1, CLIENT2), true);
		proposal(ctx, 2, 1, CLIENT2, null, "GUIDE", SeedIds.GUIDES, 2, "Leila Tazi", List.of(CLIENT2), false);

		trip(ctx, 2, CLIENT2, "Marrakech food weekend", "Street food, a cooking class and as many markets as we can.",
				"Marrakech", 45, 2, 4, 1, List.of("en"), 2);
		member(ctx, 3, 2, CLIENT2, "MEMBER", true, null);
		member(ctx, 4, 2, CLIENT1, "REQUESTED", false, "Je connais bien les marchés de Marrakech.");
	}

	private static void trip(SeedContext ctx, int n, int organiser, String title, String description, String city,
			int inDays, int days, int places, int members, List<String> languages, int interest) {
		LocalDate start = LocalDate.ofInstant(ctx.now().toInstant(), ZoneId.systemDefault()).plusDays(inDays);
		ctx.insertIfAbsent(Collections.TRIP_GROUPS, new Document("_id", SeedIds.of(SeedIds.TRIP_GROUPS, n))
			.append("version", 0L)
			.append("organiserUserId", SeedIds.of(SeedIds.USERS, organiser))
			.append("organiserEnabled", true)
			.append("status", "OPEN")
			.append("title", title)
			.append("description", description)
			.append("city", city)
			.append("cityKey", NameKey.of(city))
			.append("startDate", date(start))
			.append("endDate", date(start.plusDays(days - 1L)))
			.append("places", places)
			.append("memberCount", members)
			.append("languages", languages)
			.append("interestGroupId", M0028Community.groupId(interest)));
	}

	/** As the API stores a day without an hour. */
	private static Date date(LocalDate day) {
		return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}

	private static void member(SeedContext ctx, int n, int trip, int user, String status, boolean organiser,
			String note) {
		ctx.insertIfAbsent(Collections.TRIP_MEMBERS, new Document("_id", SeedIds.of(SeedIds.TRIP_MEMBERS, n))
			.append("tripId", SeedIds.of(SeedIds.TRIP_GROUPS, trip))
			.append("userId", SeedIds.of(SeedIds.USERS, user))
			.append("status", status)
			.append("organiser", organiser)
			.append("note", note)
			.append("adultConfirmedAt", ctx.now())
			.append("unread", 0)
			.append("statusAt", ctx.now()));
	}

	private static void message(SeedContext ctx, int n, int trip, int member, int user, int hoursAgo, String body) {
		Date at = Date.from(ctx.now().toInstant().minus(Duration.ofHours(hoursAgo)));
		ctx.insertIfAbsent(Collections.TRIP_MESSAGES, new Document("_id", SeedIds.of(SeedIds.TRIP_MESSAGES, n))
			.append("tripId", SeedIds.of(SeedIds.TRIP_GROUPS, trip))
			.append("memberId", SeedIds.of(SeedIds.TRIP_MEMBERS, member))
			.append("senderUserId", SeedIds.of(SeedIds.USERS, user))
			.append("body", body), at);
	}

	private static void proposal(SeedContext ctx, int n, int trip, int user, Integer day, String kind, int group,
			int ref, String title, List<Integer> voters, boolean kept) {
		List<String> votes = new ArrayList<>();
		voters.forEach(v -> votes.add(SeedIds.of(SeedIds.USERS, v).toHexString()));
		ctx.insertIfAbsent(Collections.TRIP_PROPOSALS, new Document("_id", SeedIds.of(SeedIds.TRIP_PROPOSALS, n))
			.append("tripId", SeedIds.of(SeedIds.TRIP_GROUPS, trip))
			.append("userId", SeedIds.of(SeedIds.USERS, user))
			.append("day", day)
			.append("kind", kind)
			.append("refId", SeedIds.of(group, ref))
			.append("title", title)
			.append("voterUserIds", votes)
			.append("kept", kept));
	}
}
