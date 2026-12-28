package ma.marocsphere.core.seed.sets;

import java.time.Instant;
import java.util.Date;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

/**
 * Reviews of MarocSphere and client 1's favorites (3.6). No reviews of artisans or guides: they
 * need a completed booking, and no bookings are seeded.
 *
 * <pre>
 *   platform reviews   client1 5/5 APPROVED · artisan1 4/5 APPROVED · client2 4/5 PENDING
 *   client1 favorites  product 1 (tajine) · experience 1 (médina) · guide 1 · artisan 2
 * </pre>
 */
@Component
public class FeedbackSeed implements SeedSet {

	static final Instant MODERATED = Instant.parse("2026-12-11T12:00:00Z");

	@Override
	public String id() {
		return "07-feedback";
	}

	@Override
	public void apply(SeedContext ctx) {
		platformReview(ctx, 1, 4, "CLIENT", 5, "Réservation simple et guide passionnant : je recommande !", true);
		platformReview(ctx, 2, 6, "ARTISAN", 4, "Mes ateliers de poterie sont enfin visibles par les voyageurs.", true);
		platformReview(ctx, 3, 5, "CLIENT", 4, "Great selection of crafts, delivery to London was quick.", false);

		favorite(ctx, 1, "PRODUCT", SeedIds.PRODUCTS, 1);
		favorite(ctx, 2, "EXPERIENCE", SeedIds.EXPERIENCES, 1);
		favorite(ctx, 3, "GUIDE", SeedIds.GUIDES, 1);
		favorite(ctx, 4, "ARTISAN", SeedIds.ARTISANS, 2);
	}

	private static void platformReview(SeedContext ctx, int n, int user, String role, int rating, String comment,
			boolean approved) {
		Document review = new Document("_id", SeedIds.of(SeedIds.PLATFORM_REVIEWS, n))
			.append("version", 0L)
			.append("userId", SeedIds.of(SeedIds.USERS, user))
			.append("role", role)
			.append("rating", rating)
			.append("comment", comment)
			.append("status", approved ? "APPROVED" : "PENDING");
		if (approved) {
			review.append("moderatedAt", Date.from(MODERATED));
			if (ctx.staff()) {
				review.append("moderatedBy", SeedIds.of(SeedIds.USERS, 1));
			}
		}
		ctx.insertIfAbsent(Collections.PLATFORM_REVIEWS, review);
	}

	/** Client 1's. */
	private static void favorite(SeedContext ctx, int n, String type, int group, int item) {
		ObjectId client1 = SeedIds.of(SeedIds.CLIENTS, 1);
		ctx.insertIfAbsent(Collections.FAVORITES, new Document("_id", SeedIds.of(SeedIds.FAVORITES, n))
			.append("clientId", client1)
			.append("itemType", type)
			.append("itemId", SeedIds.of(group, item)));
	}
}
