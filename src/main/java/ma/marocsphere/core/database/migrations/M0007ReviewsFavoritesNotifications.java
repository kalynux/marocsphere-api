package ma.marocsphere.core.database.migrations;

import java.util.List;
import java.util.Map;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.stereotype.Component;

/**
 * Reviews, platform reviews, favorites and notifications (3.6):
 * <ol>
 *   <li>Artisans and guides get a {@code version} (optimistic locking, so a profile edit and a
 *       rating update cannot undo each other). Spring Data treats a document with no version as
 *       new and would insert it again, so profiles written before 3.6 get {@code version: 0}.
 *       Only where it is missing, so a re-run changes nothing.</li>
 *   <li>Indexes:
 *     <ul>
 *       <li>{@code reviews}: one per client and provider (unique); a provider's list, newest
 *           first; the provider's rating is aggregated over the same index.</li>
 *       <li>{@code platform_reviews}: one per user (unique); the public and admin lists by status.</li>
 *       <li>{@code favorites}: one per client and item (unique); the client's list, newest first.</li>
 *       <li>{@code notifications}: the user's list, newest first; their unread ones.</li>
 *     </ul>
 *   </li>
 * </ol>
 */
@Component
public class M0007ReviewsFavoritesNotifications implements Migration {

	@Override
	public String id() {
		return "0007-reviews-favorites-notifications";
	}

	@Override
	public String description() {
		return "artisans and guides lack a version (saves would insert); reviews, favorites and notifications have no indexes";
	}

	@Override
	public void apply(Context ctx) {
		Bson missing = Filters.exists("version", false);
		for (String name : List.of(Collections.ARTISANS, Collections.GUIDES)) {
			MongoCollection<Document> profiles = ctx.mongo().getCollection(name);
			if (ctx.dryRun()) {
				ctx.log().info("would set version 0 on {} {}", profiles.countDocuments(missing), name);
				continue;
			}
			profiles.updateMany(missing, Updates.set("version", 0L));
		}

		Map<String, List<IndexDefinition>> indexes = Map.of(
				Collections.REVIEWS, List.of(
						new Index().on("clientId", Sort.Direction.ASC).on("targetType", Sort.Direction.ASC)
							.on("targetId", Sort.Direction.ASC).unique().named("client_target_unique"),
						new Index().on("targetType", Sort.Direction.ASC).on("targetId", Sort.Direction.ASC)
							.on("createdAt", Sort.Direction.DESC).named("target"),
						new Index().on("hiddenAt", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("admin")),
				Collections.PLATFORM_REVIEWS, List.of(
						new Index().on("userId", Sort.Direction.ASC).unique().named("user_unique"),
						new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("status")),
				Collections.FAVORITES, List.of(
						new Index().on("clientId", Sort.Direction.ASC).on("itemType", Sort.Direction.ASC)
							.on("itemId", Sort.Direction.ASC).unique().named("client_item_unique"),
						new Index().on("clientId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("client_own")),
				Collections.NOTIFICATIONS, List.of(
						new Index().on("userId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
							.named("user_own"),
						new Index().on("userId", Sort.Direction.ASC).on("readAt", Sort.Direction.ASC)
							.named("user_unread")));
		for (String collection : List.of(Collections.REVIEWS, Collections.PLATFORM_REVIEWS, Collections.FAVORITES,
				Collections.NOTIFICATIONS)) {
			for (IndexDefinition index : indexes.get(collection)) {
				if (ctx.dryRun()) {
					ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
					continue;
				}
				ctx.mongo().indexOps(collection).createIndex(index);
			}
		}
	}
}
