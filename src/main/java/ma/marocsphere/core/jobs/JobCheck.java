package ma.marocsphere.core.jobs;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import ma.marocsphere.config.AppProperties;
import ma.marocsphere.core.monitoring.ErrorTracking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Warns of a job that did not run to its end in time (one that failed has told so itself, except the backup, which runs
 * outside the API: P1.12, D-87), then tells Better Stack that somebody is watching (launch plan
 * P1.13, D-85). The call to Better Stack is left out when this check fails or GlitchTip does not answer: its silence is the
 * alert.
 */
@Component
@ConditionalOnWebApplication
public class JobCheck {

	private static final Logger log = LoggerFactory.getLogger(JobCheck.class);

	/** A job that stays late is told again. */
	static final Duration AGAIN = Duration.ofDays(1);

	/** After a start, what the backup container has to make up for a night it missed. */
	static final Duration TO_CATCH_UP = Duration.ofHours(1);

	private final MongoTemplate mongo;
	private final ErrorTracking errors;
	private final Instant startedAt;
	private final boolean onAServer;
	private final Map<Job, Instant> told = new EnumMap<>(Job.class);

	public JobCheck(MongoTemplate mongo, ErrorTracking errors, Clock clock, AppProperties app) {
		this.mongo = mongo;
		this.errors = errors;
		this.startedAt = clock.instant();
		this.onAServer = app.isHosted();
	}

	public synchronized void check(Instant now) {
		boolean canTell = errors.answers();
		for (Job job : Job.values()) {
			if (onAServer || !job.outsideTheApi()) {
				checkOne(job, now, canTell);
			}
		}
		if (!canTell) {
			log.warn("the error service does not take our errors: no sign of life is sent");
		}
		else if (!errors.sendHeartbeat()) {
			log.warn("the sign of life could not be sent");
		}
	}

	/** @param canTell when false, a late job is only told once the error service is back */
	private void checkOne(Job job, Instant now, boolean canTell) {
		JobRun run = mongo.findAndModify(Query.query(Criteria.where("_id").is(job.lock())),
				new Update().setOnInsert("watchedSince", now), FindAndModifyOptions.options().upsert(true).returnNew(true),
				JobRun.class);
		boolean failed = job.outsideTheApi() && run.lastOneFailed();
		Instant since = run.lastEndedAt() != null ? run.lastEndedAt()
				: run.watchedSince() != null ? run.watchedSince() : startedAt;
		if (job.catchesUp() && since.isBefore(startedAt)) {
			since = startedAt;
		}
		Instant lateAt = job.lateAt(since);
		if (job.outsideTheApi() && lateAt.isBefore(startedAt.plus(TO_CATCH_UP))) {
			lateAt = startedAt.plus(TO_CATCH_UP);
		}
		if (!failed && now.isBefore(lateAt)) {
			told.remove(job);
			return;
		}
		Instant last = told.get(job);
		if (!canTell || last != null && now.isBefore(last.plus(AGAIN))) {
			return;
		}
		told.put(job, now);
		MDC.put("job", job.lock());
		try {
			if (failed) {
				log.error("a job outside the API failed at {}: the log of its container says why", run.lastFailureAt());
			}
			else {
				log.error("a job is late: last ended {}, expected again before {}",
						run.lastEndedAt() == null ? "never" : run.lastEndedAt(), lateAt);
			}
		}
		finally {
			MDC.remove("job");
		}
	}
}
