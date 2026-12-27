package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The links that replace a forgotten password (launch plan P1.3, D-83): found by the fingerprint of their
 * token, deleted by MongoDB once expired.
 */
@Component
public class M0019PasswordResets implements Migration {

	@Override
	public String id() {
		return "0019-password-resets";
	}

	@Override
	public String description() {
		return "password reset links would be searched one by one, and stay for good";
	}

	@Override
	public void apply(Context ctx) {
		List<Index> indexes = List.of(
				new Index().on("tokenHash", Sort.Direction.ASC).unique().named("tokenHash_unique"),
				new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl"));
		for (Index index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} on {}", index.getIndexOptions(), Collections.PASSWORD_RESETS);
				continue;
			}
			ctx.mongo().indexOps(Collections.PASSWORD_RESETS).createIndex(index);
		}
	}
}
