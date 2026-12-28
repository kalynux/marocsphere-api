package ma.marocsphere.core.database.migrations;

import java.util.ArrayList;
import java.util.List;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import ma.marocsphere.core.text.NameKey;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The marketplace's filters (launch plan P2.8, D-88):
 *
 * <ol>
 *   <li>Fills {@code cityKey} on artisans and guides, and {@code craftKey} on artisans: the filters
 *       ignore case and accents, as they already do on experiences. Only where the key is not the
 *       right one, so a re-run changes nothing.</li>
 *   <li>Removes {@code ratingAverage} and {@code ratingCount} from products and experiences: nothing
 *       ever wrote them (D-56).</li>
 *   <li>Replaces the two indexes on {@code city}, which no query reads any more, by the same on
 *       {@code cityKey}.</li>
 * </ol>
 */
@Component
public class M0022MarketplaceFilters implements Migration {

	@Override
	public String id() {
		return "0022-marketplace-filters";
	}

	@Override
	public String description() {
		return "the city and craft filters find no artisan and no guide saved before; dead ratings stay stored";
	}

	@Override
	public void apply(Context ctx) {
		fillKey(ctx, Collections.ARTISANS, "city", "cityKey");
		fillKey(ctx, Collections.ARTISANS, "craftCategory", "craftKey");
		fillKey(ctx, Collections.GUIDES, "city", "cityKey");

		for (String name : List.of(Collections.PRODUCTS, Collections.EXPERIENCES)) {
			MongoCollection<Document> listings = ctx.mongo().getCollection(name);
			Bson rated = Filters.or(Filters.exists("ratingAverage"), Filters.exists("ratingCount"));
			if (ctx.dryRun()) {
				ctx.log().info("would remove the unused rating from {} {}", listings.countDocuments(rated), name);
				continue;
			}
			listings.updateMany(rated, Updates.combine(Updates.unset("ratingAverage"), Updates.unset("ratingCount")));
		}

		replaceIndex(ctx, Collections.ARTISANS, "accountEnabled_city", new Index().on("accountEnabled", Sort.Direction.ASC)
			.on("cityKey", Sort.Direction.ASC)
			.named("accountEnabled_cityKey"));
		replaceIndex(ctx, Collections.GUIDES, "listed_city", new Index().on("accountEnabled", Sort.Direction.ASC)
			.on("available", Sort.Direction.ASC)
			.on("certificationStatus", Sort.Direction.ASC)
			.on("cityKey", Sort.Direction.ASC)
			.named("listed_cityKey"));
	}

	private static void fillKey(Context ctx, String name, String field, String keyField) {
		MongoCollection<Document> profiles = ctx.mongo().getCollection(name);
		List<String> values = profiles.distinct(field, Filters.type(field, "string"), String.class).into(new ArrayList<>());
		long missing = 0;
		for (String value : values) {
			String key = NameKey.of(value);
			Bson wrong = Filters.and(Filters.eq(field, value), Filters.ne(keyField, key));
			if (ctx.dryRun()) {
				missing += profiles.countDocuments(wrong);
				continue;
			}
			profiles.updateMany(wrong, Updates.set(keyField, key));
		}
		if (ctx.dryRun()) {
			ctx.log().info("would set {} on {} {}", keyField, missing, name);
		}
	}

	/** The new one first: the lists always have an index to read. */
	private static void replaceIndex(Context ctx, String name, String old, Index index) {
		MongoCollection<Document> collection = ctx.mongo().getCollection(name);
		boolean oldThere = collection.listIndexes().map(d -> d.getString("name")).into(new ArrayList<>()).contains(old);
		if (ctx.dryRun()) {
			ctx.log().info("would create {} on {}{}", index.getIndexKeys(), name, oldThere ? " and drop " + old : "");
			return;
		}
		ctx.mongo().indexOps(name).createIndex(index);
		if (oldThere) {
			collection.dropIndex(old);
		}
	}
}
