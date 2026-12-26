package ma.marocsphere.core.database.migrations;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Indexes for the staff lists of {@code products} and {@code experiences} (launch plan P1.9, D-80):
 * <ul>
 *   <li>{@code (deletedAt, createdAt desc, _id desc)}: every listing, in the order of the list.</li>
 *   <li>{@code (hiddenAt)}: the hidden ones, a few among many, so sorting them costs little.</li>
 * </ul>
 */
@Component
public class M0016CatalogModeration implements Migration {

	@Override
	public String id() {
		return "0016-catalog-moderation";
	}

	@Override
	public String description() {
		return "the staff lists of products and experiences have no index: they would scan every one";
	}

	@Override
	public void apply(Context ctx) {
		List<Index> indexes = List.of(
				new Index().on("deletedAt", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("staff_newest"),
				new Index().on("hiddenAt", Sort.Direction.ASC).named("staff_hidden"));
		for (String collection : List.of(Collections.PRODUCTS, Collections.EXPERIENCES)) {
			for (Index index : indexes) {
				if (ctx.dryRun()) {
					ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
					continue;
				}
				ctx.mongo().indexOps(collection).createIndex(index);
			}
		}
	}
}
