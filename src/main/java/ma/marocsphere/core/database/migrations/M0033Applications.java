package ma.marocsphere.core.database.migrations;

import java.util.LinkedHashMap;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** Those who ask to work with MarocSphere, and the departures an artisan receives (D-217): their indexes. */
@Component
public class M0033Applications implements Migration {

	@Override
	public String id() {
		return "0033-applications";
	}

	@Override
	public String description() {
		return "the partners' applications and the departures of an artisan have no indexes";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, Index> indexes = new LinkedHashMap<>();
		indexes.put(Collections.PARTNER_APPLICATIONS, new Index().on("createdAt", Sort.Direction.ASC).named("oldest"));
		indexes.put(Collections.DEPARTURES, new Index().on("artisanId", Sort.Direction.ASC).named("artisan"));
		indexes.forEach((collection, index) -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		});
	}
}
