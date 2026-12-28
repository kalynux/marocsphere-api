package ma.marocsphere.core.jobs;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * What is known of a job's runs: one document per job (D-85).
 *
 * <p>The last start is for whoever looks in the database.
 *
 * @param watchedSince when a check first looked for it: what "late" counts from until it first ended
 */
@Document(Collections.JOB_RUNS)
public record JobRun(@Id String job, Instant watchedSince, Instant lastStartedAt, Instant lastSuccessAt,
		Instant lastFailureAt) {

	/** Whether the last run that ended is one that failed. */
	boolean lastOneFailed() {
		return lastFailureAt != null && (lastSuccessAt == null || lastFailureAt.isAfter(lastSuccessAt));
	}

	/**
	 * When a run last went to its end, well or not; null if none did. A failure was told by the run itself, or by
	 * {@link JobCheck} for the backup.
	 */
	Instant lastEndedAt() {
		if (lastSuccessAt == null || lastFailureAt == null) {
			return lastSuccessAt == null ? lastFailureAt : lastSuccessAt;
		}
		return lastSuccessAt.isAfter(lastFailureAt) ? lastSuccessAt : lastFailureAt;
	}
}
