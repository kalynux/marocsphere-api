package ma.marocsphere.core.database.migrations;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** The departures (D-213): their indexes. */
@Component
public class M0030Departures implements Migration {

	@Override
	public String id() {
		return "0030-departures";
	}

	@Override
	public String description() {
		return "the departures have no indexes: one person could be in a departure twice";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<Index>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.DEPARTURES, List.of(
				new Index().on("startDate", Sort.Direction.ASC).on("_id", Sort.Direction.ASC).named("soonest"),
				new Index().on("status", Sort.Direction.ASC).on("decideBy", Sort.Direction.ASC).named("to_decide"),
				new Index().on("guideId", Sort.Direction.ASC).named("guide"),
				new Index().on("hostUserId", Sort.Direction.ASC).on("startDate", Sort.Direction.DESC).named("host"),
				new Index().on("cooperativeId", Sort.Direction.ASC).named("cooperative")));
		indexes.put(Collections.DEPARTURE_SEATS, List.of(
				new Index().on("departureId", Sort.Direction.ASC).on("userId", Sort.Direction.ASC).unique()
					.named("departure_user_unique"),
				new Index().on("userId", Sort.Direction.ASC).on("status", Sort.Direction.ASC).named("user")));
		indexes.put(Collections.PROVIDER_HOLDS, List.of(new Index().on("providerType", Sort.Direction.ASC)
			.on("providerId", Sort.Direction.ASC).on("startAt", Sort.Direction.ASC).named("provider")));
		indexes.forEach((collection, list) -> list.forEach(index -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}));
	}
}
