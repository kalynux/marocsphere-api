package ma.marocsphere.core.database.migrations;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** The partners around a departure (D-216): their indexes. */
@Component
public class M0032Network implements Migration {

	@Override
	public String id() {
		return "0032-network";
	}

	@Override
	public String description() {
		return "the partners have no indexes: two could get the same code";
	}

	@Override
	public void apply(Context ctx) {
		Map<String, List<Index>> indexes = new LinkedHashMap<>();
		indexes.put(Collections.NETWORK_PARTNERS, List.of(
				new Index().on("code", Sort.Direction.ASC).unique().named("code_unique"),
				new Index().on("keyHash", Sort.Direction.ASC).unique().sparse().named("key_unique")));
		indexes.put(Collections.DEPARTURE_DEALS, List.of(new Index().on("agencyId", Sort.Direction.ASC).named("agency"),
				new Index().on("animatorId", Sort.Direction.ASC).named("animator")));
		indexes.put(Collections.DEPARTURE_RECEIPTS, List.of(
				new Index().on("number", Sort.Direction.ASC).unique().named("number_unique"),
				new Index().on("departureId", Sort.Direction.ASC).named("departure"),
				// One that counts per traveller: a cancelled one leaves its place, having no liveSeatId.
				new Index().on("liveSeatId", Sort.Direction.ASC).unique().sparse().named("live_seat_unique"),
				new Index().on("userId", Sort.Direction.ASC).named("user")));
		indexes.put(Collections.PARTNER_REPORTS, List.of(new Index().on("createdAt", Sort.Direction.DESC).named("newest")));
		indexes.put(Collections.DEPARTURE_SEATS, List.of(new Index().on("proposerId", Sort.Direction.ASC).named("proposer")));
		indexes.forEach((collection, list) -> list.forEach(index -> {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), collection);
				return;
			}
			ctx.mongo().indexOps(collection).createIndex(index);
		}));
	}
}
