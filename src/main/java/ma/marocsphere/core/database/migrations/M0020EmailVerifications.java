package ma.marocsphere.core.database.migrations;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import ma.marocsphere.core.seed.SeedIds;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The links that confirm an address (launch plan P1.4, D-84): found by the fingerprint of their token or by
 * their account, deleted by MongoDB once expired. The staff accounts and the seeded ones made before count
 * as confirmed; anyone else asks for a link from their app.
 */
@Component
public class M0020EmailVerifications implements Migration {

	@Override
	public String id() {
		return "0020-email-verifications";
	}

	@Override
	public String description() {
		return "the staff and seeded accounts made before look unconfirmed, and confirmation links stay for good";
	}

	@Override
	public void apply(Context ctx) {
		List<Index> indexes = List.of(
				new Index().on("tokenHash", Sort.Direction.ASC).unique().named("tokenHash_unique"),
				new Index().on("userId", Sort.Direction.ASC).named("userId"),
				new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO).named("expiresAt_ttl"));
		for (Index index : indexes) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} on {}", index.getIndexOptions(), Collections.EMAIL_VERIFICATIONS);
				continue;
			}
			ctx.mongo().indexOps(Collections.EMAIL_VERIFICATIONS).createIndex(index);
		}

		List<String> staff = Arrays.stream(Role.values()).filter(Role::isStaff).map(Role::name).toList();
		Query unmarked = Query.query(Criteria.where("emailVerifiedAt").is(null)
			.and("status").ne("CLOSED")
			.orOperator(Criteria.where("role").in(staff),
					Criteria.where("_id").gte(SeedIds.of(SeedIds.USERS, 0)).lt(SeedIds.of(SeedIds.USERS + 1, 0))));
		if (ctx.dryRun()) {
			ctx.log().info("would mark {} accounts as confirmed", ctx.mongo().count(unmarked, Collections.USERS));
			return;
		}
		long marked = ctx.mongo()
			.updateMulti(unmarked, Update.update("emailVerifiedAt", Instant.now()), Collections.USERS)
			.getModifiedCount();
		ctx.log().info("marked {} accounts as confirmed", marked);
	}
}
