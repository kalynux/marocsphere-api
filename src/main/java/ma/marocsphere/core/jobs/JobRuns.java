package ma.marocsphere.core.jobs;

import java.time.Clock;
import java.time.Instant;

import ma.marocsphere.core.errors.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Runs the background jobs and remembers how each run ended (launch plan P1.13, D-85). A run that threw, or that
 * could not do some of its items, is a failure: one {@code ERROR} line, which the owner is warned of.
 */
@Service
public class JobRuns {

	private static final Logger log = LoggerFactory.getLogger(JobRuns.class);

	private static final ThreadLocal<Failures> CURRENT = new ThreadLocal<>();

	private final MongoTemplate mongo;
	private final Clock clock;

	public JobRuns(MongoTemplate mongo, Clock clock) {
		this.mongo = mongo;
		this.clock = clock;
	}

	/** The body of a scheduled method, inside its lock. */
	public void run(Job job, Runnable work) {
		Failures failures = new Failures();
		CURRENT.set(failures);
		MDC.put("job", job.lock());
		try {
			record(job, "lastStartedAt");
			work.run();
			if (failures.count == 0) {
				if (!failures.onlyWaiting) {
					succeeded(job);
				}
			}
			else {
				record(job, "lastFailureAt");
				log.error("a job could not do {} of its items, the first one {}: {}", failures.count, failures.first,
						failures.why);
			}
		}
		catch (RuntimeException | Error ex) {
			// Told before it is recorded: the database may be what failed.
			log.error("a job stopped on an error", ex);
			record(job, "lastFailureAt");
		}
		finally {
			MDC.remove("job");
			CURRENT.remove();
		}
	}

	/** The work of the job is done, by itself or by a person who did it in its place. */
	public void succeeded(Job job) {
		record(job, "lastSuccessAt");
	}

	/**
	 * Called where a job skips an item and goes on. An item that somebody changed at the same moment is no
	 * failure. Outside a job (a person asked for the same work), nothing is counted.
	 *
	 * @param item its reference or id, never a name
	 */
	public static void itemFailed(String item, Exception ex) {
		Failures failures = CURRENT.get();
		if (failures == null || changedMeanwhile(ex)) {
			return;
		}
		if (failures.count++ == 0) {
			failures.first = item;
			failures.why = ex.toString();
		}
	}

	/** Called when the run does nothing because a service is away: that is no success, and it was told already. */
	public static void onlyWaiting() {
		Failures failures = CURRENT.get();
		if (failures != null) {
			failures.onlyWaiting = true;
		}
	}

	private static boolean changedMeanwhile(Exception ex) {
		return ex instanceof OptimisticLockingFailureException
				|| ex instanceof AppException app && app.code().status() == HttpStatus.CONFLICT;
	}

	private void record(Job job, String moment) {
		Instant now = clock.instant();
		mongo.upsert(Query.query(Criteria.where("_id").is(job.lock())),
				Update.update(moment, now).setOnInsert("watchedSince", now), JobRun.class);
	}

	private static final class Failures {

		private int count;
		private boolean onlyWaiting;
		private String first;
		private String why;
	}
}
