package ma.marocsphere.core.database;

import org.slf4j.Logger;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * One database change: indexes, a new field on existing documents, a renamed value…
 * Replaces Flyway's {@code V1__*.sql} files. Rules (same as jovi-mall's {@code scripts/migrate.ts}):
 *
 * <ol>
 *   <li><b>Forward-only.</b> No "down". A mistake is fixed by a new migration.</li>
 *   <li><b>Idempotent.</b> Running it twice must change nothing the second time — check before
 *       you write ({@code createIndex} is already idempotent; updates filter on "not done yet").</li>
 *   <li><b>Honours dry-run.</b> When {@code ctx.dryRun()} is true, log what would change and
 *       write nothing.</li>
 *   <li><b>Never renamed.</b> {@link #id()} is the ledger's key: a new id is a new migration.</li>
 * </ol>
 *
 * To add one: create a {@code @Component} implementing this interface in
 * {@code core/database/migrations/}, with the next number as its id. Order is the id's order.
 */
public interface Migration {

	/** Stable, ordered id: {@code 0001-token-blacklist-indexes}. */
	String id();

	/** One line for {@code migrate status}: what is broken while this has not run. */
	String description();

	void apply(Context ctx);

	record Context(MongoTemplate mongo, boolean dryRun, Logger log) {
	}
}
