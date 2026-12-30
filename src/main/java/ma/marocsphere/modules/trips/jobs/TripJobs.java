package ma.marocsphere.modules.trips.jobs;

import java.time.Clock;
import java.time.LocalDate;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.bookings.services.SlotCalculator;
import ma.marocsphere.modules.trips.services.TripDiscussionService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Erases what travellers wrote to each other once their trip is long over (D-214). */
@Component
public class TripJobs {

	private static final Logger log = LoggerFactory.getLogger(TripJobs.class);

	private final TripDiscussionService discussions;
	private final JobRuns runs;
	private final Clock clock;

	public TripJobs(TripDiscussionService discussions, JobRuns runs, Clock clock) {
		this.discussions = discussions;
		this.runs = runs;
		this.clock = clock;
	}

	/** Once a day, and soon after each start. */
	@Scheduled(fixedDelayString = "PT24H", initialDelayString = "PT9M")
	@SchedulerLock(name = "trips-erase", lockAtMostFor = "PT30M")
	public void erase() {
		runs.run(Job.TRIPS_ERASE, () -> {
			long done = discussions.erase(LocalDate.ofInstant(clock.instant(), SlotCalculator.ZONE));
			if (done > 0) {
				log.info("travel groups: {} old messages erased", done);
			}
		});
	}
}
