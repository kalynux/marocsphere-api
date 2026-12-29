package ma.marocsphere.core.database.migrations;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/**
 * Report cases (launch plan P3.4, D-94): at most one open per item (unique, partial on the open ones), the queue, the
 * decided ones, the cases about one account, and those whose texts are to be erased.
 */
@Component
public class M0027Reports implements Migration {

	@Override
	public String id() {
		return "0027-reports";
	}

	@Override
	public String description() {
		return "report_cases has no indexes: two people reporting the same item at once would open two cases";
	}

	@Override
	public void apply(Context ctx) {
		PartialIndexFilter open = PartialIndexFilter.of(Criteria.where("open").is(true));
		List<Index> indexes = List.of(
				new Index().on("itemType", Sort.Direction.ASC)
					.on("itemId", Sort.Direction.ASC)
					.unique()
					.partial(open)
					.named("open_item_unique"),
				new Index().on("firstReportedAt", Sort.Direction.ASC)
					.on("_id", Sort.Direction.ASC)
					.partial(open)
					.named("queue"),
				new Index().on("decision.at", Sort.Direction.DESC).on("_id", Sort.Direction.DESC).named("decided"),
				new Index().on("ownerUserId", Sort.Direction.ASC).named("owner"),
				new Index().on("erasedAt", Sort.Direction.ASC).on("decision.at", Sort.Direction.ASC).named("job_erase"));
		for (Index index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", index.getIndexKeys(), index.getIndexOptions(),
						Collections.REPORT_CASES);
				continue;
			}
			ctx.mongo().indexOps(Collections.REPORT_CASES).createIndex(index);
		}
	}
}
