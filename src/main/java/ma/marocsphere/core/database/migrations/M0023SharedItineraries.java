package ma.marocsphere.core.database.migrations;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/** The public link of an itinerary (D-207): one trip a token. Private trips have none and stay out of the index. */
@Component
public class M0023SharedItineraries implements Migration {

	@Override
	public String id() {
		return "0023-shared-itineraries";
	}

	@Override
	public String description() {
		return "opening a shared trip reads every itinerary";
	}

	@Override
	public void apply(Context ctx) {
		Index index = new Index().on("shareToken", Sort.Direction.ASC)
			.unique()
			.partial(PartialIndexFilter.of(Criteria.where("shareToken").exists(true)))
			.named("share_token_unique");
		if (ctx.dryRun()) {
			ctx.log().info("would create {} on {}", index.getIndexKeys(), Collections.ITINERARIES);
			return;
		}
		ctx.mongo().indexOps(Collections.ITINERARIES).createIndex(index);
	}
}
