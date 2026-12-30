package ma.marocsphere.core.database.migrations;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** The passports of the objects (D-215): their indexes. */
@Component
public class M0031Passports implements Migration {

	@Override
	public String id() {
		return "0031-passports";
	}

	@Override
	public String description() {
		return "the passports have no indexes: two objects could get the same number";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<Index>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.PASSPORTS, List.of(
				new Index().on("number", Sort.Direction.DESC).unique().named("number_unique"),
				new Index().on("productId", Sort.Direction.ASC).named("product"),
				new Index().on("artisanId", Sort.Direction.ASC).named("artisan")));
		indexes.forEach((collection, list) -> list.forEach(index -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}));
	}
}
