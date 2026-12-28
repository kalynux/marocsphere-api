package ma.marocsphere.modules.bookings.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.bookings.services.ReservationService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The booking jobs (ADR-002 D-10). They run only in the HTTP API with {@code JOBS_ENABLED} on
 * ({@code JobsConfig}), each under a lock so a second copy of the API skips it. Each run does a
 * batch and the next run takes the rest; the rules live in {@link ReservationService}.
 */
@Component
public class BookingJobs {

	private static final Logger log = LoggerFactory.getLogger(BookingJobs.class);

	private final ReservationService reservations;
	private final JobRuns runs;
	private final Clock clock;

	public BookingJobs(ReservationService reservations, JobRuns runs, Clock clock) {
		this.reservations = reservations;
		this.runs = runs;
		this.clock = clock;
	}

	/** Every 5 minutes: unpaid bookings free their time. */
	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
	@SchedulerLock(name = "bookings-expire-unpaid", lockAtMostFor = "PT4M")
	public void expireUnpaid() {
		runs.run(Job.BOOKINGS_EXPIRE_UNPAID,
				() -> report("expired unpaid", reservations.expireUnpaid(clock.instant())));
	}

	/** Every 5 minutes: bookings the provider did not answer release the card. */
	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT2M")
	@SchedulerLock(name = "bookings-expire-unconfirmed", lockAtMostFor = "PT4M")
	public void expireUnconfirmed() {
		runs.run(Job.BOOKINGS_EXPIRE_UNCONFIRMED,
				() -> report("expired unconfirmed", reservations.expireUnconfirmed(clock.instant())));
	}

	/** Every hour: confirmed sessions long over are completed. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT3M")
	@SchedulerLock(name = "bookings-auto-complete", lockAtMostFor = "PT30M")
	public void autoComplete() {
		runs.run(Job.BOOKINGS_AUTO_COMPLETE,
				() -> report("auto-completed", reservations.autoComplete(clock.instant())));
	}

	/** Every 5 minutes: who has to answer soon, and whose session is tomorrow (P2.6). */
	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT3M")
	@SchedulerLock(name = "bookings-remind", lockAtMostFor = "PT4M")
	public void remind() {
		runs.run(Job.BOOKINGS_REMIND, () -> {
			report("reminders to answer", reservations.remindToAnswer(clock.instant()));
			report("reminders of a session", reservations.remindOfSession(clock.instant()));
		});
	}

	private static void report(String what, int count) {
		if (count > 0) {
			log.info("bookings: {} {}", what, count);
		}
	}
}
