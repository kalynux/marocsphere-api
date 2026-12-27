package ma.marocsphere.modules.fx.jobs;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.fx.services.FxService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every hour, fetches the display rates if they are a day old (3.13): at most once a day. */
@Component
public class FxJobs {

	private final FxService fx;
	private final JobRuns runs;

	public FxJobs(FxService fx, JobRuns runs) {
		this.fx = fx;
		this.runs = runs;
	}

	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
	@SchedulerLock(name = "fx-rates-refresh", lockAtMostFor = "PT10M")
	public void refresh() {
		runs.run(Job.FX_RATES_REFRESH, fx::refreshIfDue);
	}
}
