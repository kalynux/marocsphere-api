package ma.marocsphere.core.database.migrations;

import java.time.Duration;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Indexes for the two collections the skeleton owns:
 * <ul>
 *   <li>{@code token_blacklist.expiresAt}: TTL index, so MongoDB deletes a revoked token once it
 *       would have expired anyway.</li>
 *   <li>{@code schema_migrations (name, environment, appliedAt)}: how the runner reads the ledger.</li>
 * </ul>
 * {@code createIndex} does nothing when the same index already exists, so this is idempotent.
 */
@Component
public class M0001TokenBlacklistIndexes implements Migration {

	@Override
	public String id() {
		return "0001-token-blacklist-indexes";
	}

	@Override
	public String description() {
		return "revoked tokens are never deleted; the ledger is read without an index";
	}

	@Override
	public void apply(Context ctx) {
		Index ttl = new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl");
		Index ledger = new Index().on("name", Sort.Direction.ASC)
			.on("environment", Sort.Direction.ASC)
			.on("appliedAt", Sort.Direction.DESC)
			.named("name_environment_appliedAt");
		if (ctx.dryRun()) {
			ctx.log().info("would create {} on {}", ttl.getIndexOptions(), Collections.TOKEN_BLACKLIST);
			ctx.log().info("would create {} on {}", ledger.getIndexKeys(), Collections.SCHEMA_MIGRATIONS);
			return;
		}
		ctx.mongo().indexOps(Collections.TOKEN_BLACKLIST).createIndex(ttl);
		ctx.mongo().indexOps(Collections.SCHEMA_MIGRATIONS).createIndex(ledger);
	}
}
