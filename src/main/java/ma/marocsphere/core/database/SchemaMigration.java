package ma.marocsphere.core.database;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One row of the migration ledger = one attempt to apply one migration (same design as
 * jovi-mall's {@code schema_migrations}).
 *
 * <ul>
 *   <li><b>Append-only</b>: a run never overwrites the previous one, so the collection is the
 *       history (who ran what, when, how long, success or failure). A migration's status is its
 *       newest row for this environment.</li>
 *   <li>{@code checksum}: fingerprint of the compiled migration. If the code changed since it
 *       last ran, {@code status} reports {@code CHANGED} instead of hiding it as applied.</li>
 *   <li>{@code environment}: {@code APP_ENV} at the time of the run.</li>
 * </ul>
 */
@Document(Collections.SCHEMA_MIGRATIONS)
public record SchemaMigration(
		@Id String id,
		String name,
		String checksum,
		String environment,
		Instant appliedAt,
		String appliedBy,
		long durationMs,
		Outcome outcome,
		String error) {

	public enum Outcome {
		SUCCESS, FAILED
	}
}
