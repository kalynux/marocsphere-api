package ma.marocsphere.core.database.migrations;

import java.util.List;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The marketplace lists (3.2) read the profiles alone, so artisans and guides carry a copy of
 * "the account is enabled" ({@code accountEnabled}, kept in step by {@code UserService}).
 *
 * <ol>
 *   <li>Fills it on profiles written before it existed (the seed, early sign-ups): false when
 *       the account is suspended or closed, true otherwise. Only where it is missing, so a
 *       re-run changes nothing.</li>
 *   <li>Indexes the public filters: {@code artisans (accountEnabled, city)} and
 *       {@code guides (accountEnabled, available, certificationStatus, city)}.</li>
 * </ol>
 */
@Component
public class M0003PublicProfiles implements Migration {

	@Override
	public String id() {
		return "0003-public-profiles";
	}

	@Override
	public String description() {
		return "artisans and guides lack accountEnabled: the marketplace hides them; its filters scan";
	}

	@Override
	public void apply(Context ctx) {
		List<ObjectId> notEnabled = ctx.mongo()
			.getCollection(Collections.USERS)
			.find(Filters.and(Filters.in("role", "ARTISAN", "GUIDE"), Filters.ne("status", "ENABLED")))
			.projection(new Document("_id", 1))
			.map(d -> d.getObjectId("_id"))
			.into(new java.util.ArrayList<>());
		Bson missing = Filters.exists("accountEnabled", false);

		for (String name : List.of(Collections.ARTISANS, Collections.GUIDES)) {
			MongoCollection<Document> profiles = ctx.mongo().getCollection(name);
			Bson hidden = Filters.and(missing, Filters.in("userId", notEnabled));
			if (ctx.dryRun()) {
				ctx.log().info("would set accountEnabled on {} {} (false on {})", profiles.countDocuments(missing), name,
						profiles.countDocuments(hidden));
				continue;
			}
			profiles.updateMany(hidden, Updates.set("accountEnabled", false));
			profiles.updateMany(missing, Updates.set("accountEnabled", true));
		}

		Index artisans = new Index().on("accountEnabled", Sort.Direction.ASC)
			.on("city", Sort.Direction.ASC)
			.named("accountEnabled_city");
		Index guides = new Index().on("accountEnabled", Sort.Direction.ASC)
			.on("available", Sort.Direction.ASC)
			.on("certificationStatus", Sort.Direction.ASC)
			.on("city", Sort.Direction.ASC)
			.named("listed_city");
		if (ctx.dryRun()) {
			ctx.log().info("would create {} on {}", artisans.getIndexKeys(), Collections.ARTISANS);
			ctx.log().info("would create {} on {}", guides.getIndexKeys(), Collections.GUIDES);
			return;
		}
		ctx.mongo().indexOps(Collections.ARTISANS).createIndex(artisans);
		ctx.mongo().indexOps(Collections.GUIDES).createIndex(guides);
	}
}
