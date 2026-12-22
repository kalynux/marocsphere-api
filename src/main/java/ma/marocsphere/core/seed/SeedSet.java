package ma.marocsphere.core.seed;

/**
 * One group of development / test data: the accounts, the cooperatives, the landmarks… Run by
 * {@link SeedRunner} through {@code java -jar app.jar seed} (plan task 2.3), never in production
 * (D-33). Rules:
 *
 * <ol>
 *   <li><b>Idempotent.</b> Every document has a fixed id ({@link SeedIds}) and is written with
 *       {@link SeedContext#insertIfAbsent}: a second run changes nothing, and it never overwrites
 *       a document a developer has edited since.</li>
 *   <li><b>Same shapes as the app.</b> Fields follow ADR-001 / ADR-002. When a module lands in
 *       Step 3, its tests read the seeded documents back through its repository, so a shape
 *       mismatch fails a test instead of a screen.</li>
 *   <li><b>One set per module.</b> A module that needs seed data adds its own set, as it adds its
 *       own migration. Order is the id's order.</li>
 * </ol>
 */
public interface SeedSet {

	/** Stable, ordered id: {@code 01-accounts}. */
	String id();

	void apply(SeedContext ctx);
}
