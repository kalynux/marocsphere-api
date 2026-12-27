package ma.marocsphere.core.jobs;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * What is known of a job's runs: one document per job (D-85).
 *
 * @param watchedSince when a check first looked for it: what "late" counts from until its first success
 */
@Document(Collections.JOB_RUNS)
public record JobRun(@Id String job, Instant watchedSince, Instant lastStartedAt, Instant lastSuccessAt,
		Instant lastFailureAt) {
}
