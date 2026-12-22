package ma.marocsphere.core.seed.sets;

import java.util.Date;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * Conversations to look at in the inboxes (3.7). Messages are ordered by their id (they share the
 * run's time).
 *
 * <pre>
 *   1 DIRECT   client1 ↔ guide1, 3 messages, guide1 has 1 unread
 *   2 SUPPORT  client2, in the queue (no agent yet), 1 message unread by support
 * </pre>
 */
@Component
public class MessagingSeed implements SeedSet {

	@Override
	public String id() {
		return "08-messaging";
	}

	@Override
	public void apply(SeedContext ctx) {
		Date now = ctx.now();
		ObjectId direct = SeedIds.of(SeedIds.CONVERSATIONS, 1);
		message(ctx, 1, direct, "CLIENT", "CLIENT", 4,
				"Bonjour Hassan, la visite de la médina convient-elle à des enfants de 8 et 10 ans ?");
		message(ctx, 2, direct, "PROVIDER", "GUIDE", 9,
				"Bonjour Sophie, oui sans problème : le rythme est tranquille et il y a une pause thé.");
		String last = "Parfait, merci ! Je réserve pour samedi.";
		message(ctx, 3, direct, "CLIENT", "CLIENT", 4, last);
		ctx.insertIfAbsent(Collections.CONVERSATIONS, new Document("_id", direct)
			.append("type", "DIRECT")
			.append("clientId", SeedIds.of(SeedIds.CLIENTS, 1))
			.append("clientUserId", SeedIds.of(SeedIds.USERS, 4))
			.append("providerType", "GUIDE")
			.append("providerId", SeedIds.of(SeedIds.GUIDES, 1))
			.append("providerUserId", SeedIds.of(SeedIds.USERS, 9))
			.append("lastActivityAt", now)
			.append("lastMessageAt", now)
			.append("lastMessagePreview", last)
			.append("lastMessageSide", "CLIENT")
			.append("unread", new Document("CLIENT", 0).append("PROVIDER", 1)));

		ObjectId support = SeedIds.of(SeedIds.CONVERSATIONS, 2);
		String question = "Hello, I paid for a workshop but cannot find the confirmation.";
		message(ctx, 4, support, "REQUESTER", "CLIENT", 5, question);
		ctx.insertIfAbsent(Collections.CONVERSATIONS, new Document("_id", support)
			.append("type", "SUPPORT")
			.append("requesterUserId", SeedIds.of(SeedIds.USERS, 5))
			.append("requesterRole", "CLIENT")
			.append("open", true)
			.append("lastActivityAt", now)
			.append("lastMessageAt", now)
			.append("lastMessagePreview", question)
			.append("lastMessageSide", "REQUESTER")
			.append("unread", new Document("REQUESTER", 0).append("SUPPORT", 1)));
	}

	private static void message(SeedContext ctx, int n, ObjectId conversation, String side, String role, int user,
			String body) {
		ctx.insertIfAbsent(Collections.MESSAGES, new Document("_id", SeedIds.of(SeedIds.MESSAGES, n))
			.append("conversationId", conversation)
			.append("senderSide", side)
			.append("senderRole", role)
			.append("senderUserId", SeedIds.of(SeedIds.USERS, user))
			.append("body", body));
	}
}
