package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * The counts of the limits against abuse (launch plan P1.10, D-82) are deleted by MongoDB once their
 * time is over: TTL indexes on {@code rate_limits.expiresAt} and {@code login_attempts.expiresAt}.
 */
@Component
public class M0018RateLimits implements Migration {

	@Override
	public String id() {
		return "0018-rate-limits";
	}

	@Override
	public String description() {
		return "the counts of the limits and of the wrong passwords would stay for good";
	}

	@Override
	public void apply(Context ctx) {
		Index ttl = new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl");
		for (String collection : List.of(Collections.RATE_LIMITS, Collections.LOGIN_ATTEMPTS)) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} on {}", ttl.getIndexOptions(), collection);
				continue;
			}
			ctx.mongo().indexOps(collection).createIndex(ttl);
		}
	}
}
