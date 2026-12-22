package ma.marocsphere.core.database;

/**
 * The physical name of every MongoDB collection, in one place — like wi-mall's
 * {@code core/database/collections.ts}. {@code @Document(Collections.X)} and every migration use
 * these constants, so a collection is never named by a free-typed string.
 *
 * <p>Each module adds its collections here when it is ported (Step 3).
 */
public final class Collections {

	/** The migration ledger. Written only by {@link MigrationRunner}. */
	public static final String SCHEMA_MIGRATIONS = "schema_migrations";

	/** Logged-out (revoked) JWTs, until they would have expired anyway. TTL index. */
	public static final String TOKEN_BLACKLIST = "token_blacklist";

	private Collections() {
	}
}
