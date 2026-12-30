package ma.marocsphere.modules.departures.jobs;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.services.DepartureService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cancels the departures too few people joined in time, and tells those who did (D-213); asks the travellers of those
 * that leave whether they still come (D-214).
 */
@Component
public class DepartureJobs {

	private static final Logger log = LoggerFactory.getLogger(DepartureJobs.class);

	private final DepartureService departures;
	private final JobRuns runs;

	public DepartureJobs(DepartureService departures, JobRuns runs) {
		this.departures = departures;
		this.runs = runs;
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
	@SchedulerLock(name = "departures-decide", lockAtMostFor = "PT30M")
	public void decide() {
		runs.run(Job.DEPARTURES_DECIDE, () -> {
			cancelTheUndecided();
			departures.eraseNotes();
		});
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT6M")
	@SchedulerLock(name = "departures-remind", lockAtMostFor = "PT30M")
	public void remind() {
		runs.run(Job.DEPARTURES_REMIND, () -> {
			int sent = departures.askWhoStillComes();
			if (sent > 0) {
				log.info("departures: {} travellers asked whether they still come", sent);
			}
		});
	}

	public void cancelTheUndecided() {
		int done = 0;
		for (Departure late : departures.undecided()) {
			try {
				departures.cancelUndecided(late.getId());
				done++;
			}
			catch (RuntimeException ex) {
				log.warn("could not cancel the departure {}: {}", late.getId(), ex.toString());
				JobRuns.itemFailed(late.getId(), ex);
			}
		}
		if (done > 0) {
			log.info("departures: {} cancelled, too few people", done);
		}
	}
}
