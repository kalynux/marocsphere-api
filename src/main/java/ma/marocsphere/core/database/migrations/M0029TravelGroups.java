package ma.marocsphere.core.database.migrations;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** The travel groups (D-212): their indexes. */
@Component
public class M0029TravelGroups implements Migration {

	@Override
	public String id() {
		return "0029-travel-groups";
	}

	@Override
	public String description() {
		return "the travel groups have no indexes: one person could be in a group twice";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<Index>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.TRIP_GROUPS, List.of(
				new Index().on("status", Sort.Direction.ASC).on("startDate", Sort.Direction.ASC)
					.on("_id", Sort.Direction.ASC).named("soonest"),
				new Index().on("cityKey", Sort.Direction.ASC).on("startDate", Sort.Direction.ASC)
					.on("_id", Sort.Direction.ASC).named("city"),
				new Index().on("organiserUserId", Sort.Direction.ASC).named("organiser"),
				new Index().on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC).named("newest")));
		indexes.put(Collections.TRIP_MEMBERS, List.of(
				new Index().on("tripId", Sort.Direction.ASC).on("userId", Sort.Direction.ASC).unique()
					.named("trip_user_unique"),
				new Index().on("userId", Sort.Direction.ASC).on("status", Sort.Direction.ASC).named("user"),
				new Index().on("status", Sort.Direction.ASC).on("statusAt", Sort.Direction.ASC).named("waiting")));
		indexes.put(Collections.TRIP_MESSAGES, List.of(
				new Index().on("tripId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
					.on("_id", Sort.Direction.DESC).named("discussion"),
				new Index().on("senderUserId", Sort.Direction.ASC).named("sender")));
		indexes.put(Collections.TRIP_PROPOSALS, List.of(
				new Index().on("tripId", Sort.Direction.ASC).named("trip"),
				new Index().on("userId", Sort.Direction.ASC).named("user"),
				new Index().on("voterUserIds", Sort.Direction.ASC).named("voters")));
		indexes.forEach((collection, list) -> list.forEach(index -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}));
	}
}
