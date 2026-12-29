package ma.marocsphere.core.seed.sets;

import java.time.Duration;
import java.util.Date;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.migrations.M0028Community;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * The community (P6.1): five posts of the two clients, one of them a draft, with their likes, and the groups each is
 * in. The groups themselves come with the migration.
 */
@Component
public class CommunitySeed implements SeedSet {

	private static final int CLIENT1 = 4;
	private static final int CLIENT2 = 5;

	@Override
	public String id() {
		return "16-community";
	}

	@Override
	public void apply(SeedContext ctx) {
		member(ctx, 1, 1, CLIENT1);
		member(ctx, 2, 3, CLIENT1);
		member(ctx, 3, 2, CLIENT2);
		member(ctx, 4, 3, CLIENT2);

		post(ctx, 1, CLIENT1, 3, 6,
				"Une matinée au tour de potier à Fès. On repart avec un bol un peu tordu et beaucoup de respect pour le métier.",
				List.of(tag("ARTISAN", SeedIds.ARTISANS, 1)), List.of(CLIENT2));
		post(ctx, 2, CLIENT2, 2, 30,
				"Street food tip: go hungry, go early, and follow the queue of locals. The harira was the best of the trip.",
				List.of(), List.of(CLIENT1));
		post(ctx, 3, CLIENT1, null, 54,
				"Visite de la médina avec un guide passionnant : on ne voit plus les portes de la même façon.",
				List.of(tag("EXPERIENCE", SeedIds.EXPERIENCES, 1), tag("GUIDE", SeedIds.GUIDES, 1)),
				List.of(CLIENT1, CLIENT2));
		post(ctx, 4, CLIENT2, null, 100, "First sunset of the trip. Nobody on the terrace said a word.",
				List.of(tag("LANDMARK", SeedIds.LANDMARKS, 1)), List.of());
		post(ctx, 5, CLIENT1, 1, null, "Brouillon : notre marche dans la vallée, photos à ajouter.", List.of(), List.of());
	}

	/** {@code group}: its number in the migration. */
	private static void member(SeedContext ctx, int n, int group, int user) {
		ctx.insertIfAbsent(Collections.GROUP_MEMBERS, new Document("_id", SeedIds.of(SeedIds.GROUP_MEMBERS, n))
			.append("groupId", M0028Community.groupId(group))
			.append("userId", SeedIds.of(SeedIds.USERS, user)));
	}

	/** {@code hoursAgo} null: a draft. */
	private static void post(SeedContext ctx, int n, int author, Integer group, Integer hoursAgo, String text,
			List<Document> tags, List<Integer> likedBy) {
		Date at = hoursAgo == null ? ctx.now() : Date.from(ctx.now().toInstant().minus(Duration.ofHours(hoursAgo)));
		Document post = new Document("_id", SeedIds.of(SeedIds.POSTS, n)).append("version", 0L)
			.append("authorUserId", SeedIds.of(SeedIds.USERS, author))
			.append("authorEnabled", true)
			.append("status", hoursAgo == null ? "DRAFT" : "PUBLISHED")
			.append("text", text)
			.append("images", List.of())
			.append("tags", tags)
			.append("likeCount", likedBy.size())
			.append("hiddenAutomatically", false);
		if (group != null) {
			post.append("groupId", M0028Community.groupId(group));
		}
		if (hoursAgo != null) {
			post.append("publishedAt", at);
		}
		if (!ctx.insertIfAbsent(Collections.POSTS, post, at)) {
			return; // Its likes were written with it; its counter may have moved since.
		}
		for (int user : likedBy) {
			ctx.insertIfAbsent(Collections.POST_LIKES,
					new Document("_id", SeedIds.of(SeedIds.POST_LIKES, n * 100 + user))
						.append("postId", SeedIds.of(SeedIds.POSTS, n))
						.append("userId", SeedIds.of(SeedIds.USERS, user)));
		}
	}

	private static Document tag(String type, int group, int n) {
		return new Document("type", type).append("itemId", SeedIds.of(group, n));
	}
}
