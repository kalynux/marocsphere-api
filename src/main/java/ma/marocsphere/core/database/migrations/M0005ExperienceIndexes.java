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
 * Indexes for {@code experiences} (ADR-001 § 9, 3.4), shaped like the products' (0004):
 * <ul>
 *   <li>{@code (guideId, deletedAt, createdAt desc)}: the guide's own list.</li>
 *   <li>{@code (status, guideListed, deletedAt, publishedAt desc)}: the marketplace, newest
 *       first; with {@code cityKey} or {@code category} before {@code publishedAt} for a city or
 *       category page.</li>
 *   <li>a text index on {@code title} (weight 3) and {@code description}, language {@code none}.</li>
 * </ul>
 */
@Component
public class M0005ExperienceIndexes implements Migration {

	@Override
	public String id() {
		return "0005-experience-indexes";
	}

	@Override
	public String description() {
		return "experiences have no indexes: marketplace lists and text search scan or fail";
	}

	@Override
	public void apply(Context ctx) {
		List<IndexDefinition> indexes = List.of(
				new Index().on("guideId", Sort.Direction.ASC)
					.on("deletedAt", Sort.Direction.ASC)
					.on("createdAt", Sort.Direction.DESC)
					.named("guide_own"),
				publicIndex(null, "public_newest"),
				publicIndex("cityKey", "public_city"),
				publicIndex("category", "public_category"),
				TextIndexDefinition.builder()
					.named("text_title_description")
					.withDefaultLanguage("none")
					.onField("title", 3F)
					.onField("description")
					.build());
		for (IndexDefinition index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(),
						Collections.EXPERIENCES);
				continue;
			}
			ctx.mongo().indexOps(Collections.EXPERIENCES).createIndex(index);
		}
	}

	private static Index publicIndex(String filter, String name) {
		Index index = new Index().on("status", Sort.Direction.ASC)
			.on("guideListed", Sort.Direction.ASC)
			.on("deletedAt", Sort.Direction.ASC);
		if (filter != null) {
			index.on(filter, Sort.Direction.ASC);
		}
		return index.on("publishedAt", Sort.Direction.DESC).named(name);
	}
}
