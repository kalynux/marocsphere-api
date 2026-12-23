package ma.marocsphere.core.database.migrations;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** Carts (3.11, ADR-002 D-4): one per client, found by the client on every call. */
@Component
public class M0012Carts implements Migration {

	@Override
	public String id() {
		return "0012-carts";
	}

	@Override
	public String description() {
		return "carts have no unique client index: two first items at once could make two carts";
	}

	@Override
	public void apply(Context ctx) {
		Index index = new Index().on("clientId", Sort.Direction.ASC).unique().named("client");
		if (ctx.dryRun()) {
			ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(), Collections.CARTS);
			return;
		}
		ctx.mongo().indexOps(Collections.CARTS).createIndex(index);
	}
}
