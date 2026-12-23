package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * One assistant conversation of client1 (3.9): two exchanges, the second reply with a two-day trip
 * draft in Marrakech that the client has not saved yet.
 */
@Component
public class AssistantSeed implements SeedSet {

	private static final ObjectId CONVERSATION = SeedIds.of(SeedIds.ASSISTANT_CONVERSATIONS, 1);

	private static final ObjectId CLIENT = SeedIds.of(SeedIds.CLIENTS, 1);

	@Override
	public String id() {
		return "10-assistant";
	}

	@Override
	public void apply(SeedContext ctx) {
		Instant start = Instant.parse("2026-12-01T09:00:00Z");
		Instant last = start.plusSeconds(190);
		String lastReply = "Voici une proposition sur deux jours : la médina et la Koutoubia le premier jour, "
				+ "le jardin Majorelle le second. Vous pouvez l'enregistrer comme itinéraire.";
		ctx.insertIfAbsent(Collections.ASSISTANT_CONVERSATIONS, new Document("_id", CONVERSATION)
			.append("clientId", CLIENT)
			.append("title", "Deux jours à Marrakech")
			.append("messageCount", 4)
			.append("lastActivityAt", last)
			.append("lastMessageAt", last)
			.append("lastMessagePreview", lastReply.substring(0, 119) + "…")
			.append("createdAt", start));
		message(ctx, 1, "USER", "Que voir à Marrakech en deux jours ?", null, null, start);
		message(ctx, 2, "ASSISTANT",
				"La place Jemaa el-Fna, la Koutoubia, le jardin Majorelle et les souks sont incontournables.",
				"recommendation", null, start.plusSeconds(4));
		message(ctx, 3, "USER", "Peux-tu m'en faire un itinéraire ?", null, null, start.plusSeconds(180));
		message(ctx, 4, "ASSISTANT", lastReply, "itinerary", new Document("title", "Deux jours à Marrakech")
			.append("startDate", null)
			.append("notes", null)
			.append("days", List.of(
					new Document("city", "Marrakech").append("note", "La médina.").append("stops", List.of(
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 1), "Place Jemaa el-Fna", "10:00"),
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 2), "Mosquée Koutoubia", "16:00"))),
					new Document("city", "Marrakech").append("note", null).append("stops", List.of(
							stop("LANDMARK", SeedIds.of(SeedIds.LANDMARKS, 4), "Jardin Majorelle", "09:30"),
							stop("NOTE", null, "Thé à la menthe dans les souks", "15:00"))))), last);
	}

	private static void message(SeedContext ctx, int n, String role, String body, String intent, Document itinerary,
			Instant at) {
		ctx.insertIfAbsent(Collections.ASSISTANT_MESSAGES, new Document("_id", SeedIds.of(SeedIds.ASSISTANT_MESSAGES, n))
			.append("conversationId", CONVERSATION)
			.append("clientId", CLIENT)
			.append("role", role)
			.append("body", body)
			.append("sources", "ASSISTANT".equals(role) ? List.of("MarocSphere") : null)
			.append("intent", intent)
			.append("itinerary", itinerary)
			.append("savedItineraryId", null)
			.append("createdAt", at));
	}

	/** {@code refId} as text: the draft keeps the request's shape. */
	private static Document stop(String kind, ObjectId refId, String title, String time) {
		return new Document("kind", kind).append("refId", refId == null ? null : refId.toHexString())
			.append("title", title).append("time", time).append("note", null);
	}
}
