package ma.marocsphere.core.database.migrations;

import java.util.List;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.Migration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Indexes for accounts and profiles (ADR-001 § 1–5):
 * <ul>
 *   <li>{@code users.email} unique: one account per email; login reads by it.</li>
 *   <li>{@code users (role, status, createdAt desc)}: the admin user lists (3.10).</li>
 *   <li>{@code userId} unique on every profile collection: one profile per account (D-2).</li>
 *   <li>{@code cooperatives.nameKey} unique: one cooperative per normalised name (D-37).</li>
 *   <li>{@code artisans.cooperativeId}: the artisans of a cooperative.</li>
 * </ul>
 * Run it before the app takes sign-ups: without the unique indexes two sign-ups racing on the
 * same email could both succeed.
 */
@Component
public class M0002AccountsIndexes implements Migration {

	private record Target(String collection, Index index) {
	}

	@Override
	public String id() {
		return "0002-accounts-indexes";
	}

	@Override
	public String description() {
		return "emails and profiles are not unique; login and admin lists scan users";
	}

	@Override
	public void apply(Context ctx) {
		List<Target> targets = List.of(
				new Target(Collections.USERS, new Index().on("email", Sort.Direction.ASC).unique().named("email_unique")),
				new Target(Collections.USERS, new Index().on("role", Sort.Direction.ASC)
					.on("status", Sort.Direction.ASC)
					.on("createdAt", Sort.Direction.DESC)
					.named("role_status_createdAt")),
				userIdUnique(Collections.CLIENTS),
				userIdUnique(Collections.ARTISANS),
				userIdUnique(Collections.GUIDES),
				userIdUnique(Collections.DMCS),
				userIdUnique(Collections.SUPPORT_AGENTS),
				new Target(Collections.COOPERATIVES,
						new Index().on("nameKey", Sort.Direction.ASC).unique().named("nameKey_unique")),
				new Target(Collections.ARTISANS,
						new Index().on("cooperativeId", Sort.Direction.ASC).named("cooperativeId")));
		for (Target t : targets) {
			if (ctx.dryRun()) {
				ctx.log().info("would create {} {} on {}", t.index().getIndexKeys(), t.index().getIndexOptions(),
						t.collection());
				continue;
			}
			ctx.mongo().indexOps(t.collection()).createIndex(t.index());
		}
	}

	private static Target userIdUnique(String collection) {
		return new Target(collection, new Index().on("userId", Sort.Direction.ASC).unique().named("userId_unique"));
	}
}
