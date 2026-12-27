package ma.marocsphere.config;

import java.time.Clock;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.jobs.JobCheck;
import ma.marocsphere.core.jobs.JobCheckTimer;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.mongo.MongoLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Background jobs (ADR-002 D-10). They run in the HTTP API only, never in a {@code migrate} /
 * {@code seed} / {@code admin} command (no web server there), and not when
 * {@code JOBS_ENABLED=false} (the tests call the jobs themselves). Each job holds a lock in
 * MongoDB ({@code shedlock}), so a second copy of the API never runs it at the same time.
 */
@Configuration
public class JobsConfig {

	/** The time every rule reads. One bean, so a test can reason about "now". */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Configuration
	@ConditionalOnWebApplication
	@ConditionalOnBooleanProperty(name = "marocsphere.jobs.enabled", matchIfMissing = true)
	@EnableScheduling
	@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
	static class Scheduling {

		@Bean
		LockProvider lockProvider(MongoTemplate mongo) {
			return new MongoLockProvider(mongo.getCollection(Collections.JOB_LOCKS));
		}

		/** Warns of a job that is late (launch plan P1.13, D-85). */
		@Bean
		JobCheckTimer jobCheckTimer(JobCheck check, Clock clock) {
			return new JobCheckTimer(check, clock);
		}
	}
}
