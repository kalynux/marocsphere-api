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

	// ── Accounts (ADR-001 D-2). First written by the seed (2.3); owned by 3.1 / 3.2 / 3.7. ──

	public static final String USERS = "users";

	public static final String CLIENTS = "clients";

	public static final String ARTISANS = "artisans";

	public static final String GUIDES = "guides";

	public static final String DMCS = "dmcs";

	public static final String SUPPORT_AGENTS = "support_agents";

	public static final String COOPERATIVES = "cooperatives";

	// ── Catalog (ADR-001 § 8). Owned by 3.3. ──

	public static final String PRODUCTS = "products";

	// ── Experiences (ADR-001 § 9). Owned by 3.4. ──

	public static final String EXPERIENCES = "experiences";

	// ── Places (ADR-001 § 12). Owned by 3.8. ──

	public static final String LANDMARKS = "landmarks";

	private Collections() {
	}
}
