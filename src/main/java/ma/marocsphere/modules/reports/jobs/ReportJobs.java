package ma.marocsphere.modules.reports.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.reports.services.ReportCaseService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Erases what the reports no longer need (P3.4, D-94), run like the booking jobs ({@code JobsConfig}). */
@Component
public class ReportJobs {

	private static final Logger log = LoggerFactory.getLogger(ReportJobs.class);

	private final ReportCaseService cases;
	private final JobRuns runs;
	private final Clock clock;

	public ReportJobs(ReportCaseService cases, JobRuns runs, Clock clock) {
		this.cases = cases;
		this.runs = runs;
		this.clock = clock;
	}

	/** Once a day, and soon after each start. */
	@Scheduled(fixedDelayString = "PT24H", initialDelayString = "PT7M")
	@SchedulerLock(name = "reports-erase", lockAtMostFor = "PT30M")
	public void erase() {
		runs.run(Job.REPORTS_ERASE, () -> {
			long done = cases.erase(clock.instant());
			if (done > 0) {
				log.info("reports: the texts of {} cases erased", done);
			}
		});
	}
}
