package ma.marocsphere.core.database.migrations;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.TextIndexDefinition;
import org.springframework.stereotype.Component;

/**
 * Indexes for {@code products} (ADR-001 § 8, 3.3):
 * <ul>
 *   <li>{@code (artisanId, deletedAt, createdAt desc)}: the artisan's own list.</li>
 *   <li>{@code (status, artisanEnabled, deletedAt, publishedAt desc)}: the marketplace, newest
 *       first; with {@code category} before {@code publishedAt} for a category page.</li>
 *   <li>a text index on {@code name} (weight 3) and {@code description}: {@code ?q=}. Language
 *       {@code none}: names are French, English and Arabic, so no stemming and no stop words.</li>
 * </ul>
 */
@Component
public class M0004CatalogIndexes implements Migration {

	@Override
	public String id() {
		return "0004-catalog-indexes";
	}

	@Override
	public String description() {
		return "products have no indexes: marketplace lists and text search scan or fail";
	}

	@Override
	public void apply(Context ctx) {
		List<IndexDefinition> indexes = List.of(
				new Index().on("artisanId", Sort.Direction.ASC)
					.on("deletedAt", Sort.Direction.ASC)
					.on("createdAt", Sort.Direction.DESC)
					.named("artisan_own"),
				new Index().on("status", Sort.Direction.ASC)
					.on("artisanEnabled", Sort.Direction.ASC)
					.on("deletedAt", Sort.Direction.ASC)
					.on("publishedAt", Sort.Direction.DESC)
					.named("public_newest"),
				new Index().on("status", Sort.Direction.ASC)
					.on("artisanEnabled", Sort.Direction.ASC)
					.on("deletedAt", Sort.Direction.ASC)
					.on("category", Sort.Direction.ASC)
					.on("publishedAt", Sort.Direction.DESC)
					.named("public_category"),
				TextIndexDefinition.builder()
					.named("text_name_description")
					.withDefaultLanguage("none")
					.onField("name", 3F)
					.onField("description")
					.build());
		for (IndexDefinition index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(),
						Collections.PRODUCTS);
				continue;
			}
			ctx.mongo().indexOps(Collections.PRODUCTS).createIndex(index);
		}
	}
}
