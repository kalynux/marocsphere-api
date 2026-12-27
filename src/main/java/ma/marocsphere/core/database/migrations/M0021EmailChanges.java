package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The changes of address that wait for their link (launch plan P1.5, D-86): one token, one change; deleted by
 * MongoDB once expired.
 */
@Component
public class M0021EmailChanges implements Migration {

	@Override
	public String id() {
		return "0021-email-changes";
	}

	@Override
	public String description() {
		return "changes of address that were never confirmed would stay for good";
	}

	@Override
	public void apply(Context ctx) {
		List<Index> indexes = List.of(
				new Index().on("tokenHash", Sort.Direction.ASC).unique().named("tokenHash_unique"),
				new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl"));
		for (Index index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} on {}", index.getIndexOptions(), Collections.EMAIL_CHANGES);
				continue;
			}
			ctx.mongo().indexOps(Collections.EMAIL_CHANGES).createIndex(index);
		}
	}
}
