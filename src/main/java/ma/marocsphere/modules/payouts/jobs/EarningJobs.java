package ma.marocsphere.modules.payouts.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.payouts.services.EarningService;
import ma.marocsphere.modules.payouts.services.PayoutService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** The earnings and payout jobs (3.12, D-67), run like the booking jobs ({@code JobsConfig}). */
@Component
public class EarningJobs {

	private static final Logger log = LoggerFactory.getLogger(EarningJobs.class);

	private final EarningService earnings;
	private final PayoutService payouts;
	private final JobRuns runs;
	private final Clock clock;

	public EarningJobs(EarningService earnings, PayoutService payouts, JobRuns runs, Clock clock) {
		this.earnings = earnings;
		this.payouts = payouts;
		this.runs = runs;
		this.clock = clock;
	}

	/** Every hour: records an earning an event missed, then releases those whose hold is over. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT4M")
	@SchedulerLock(name = "earnings-release", lockAtMostFor = "PT30M")
	public void release() {
		runs.run(Job.EARNINGS_RELEASE, () -> {
			int caught = earnings.catchUp(clock.instant());
			if (caught > 0) {
				log.warn("earnings: recorded {} missed by their event", caught);
			}
			int released = earnings.release(clock.instant());
			if (released > 0) {
				log.info("earnings: released {}", released);
			}
		});
	}

	/**
	 * The 1st and the 15th of each month, 07:00 in Morocco (D-46): prepares a payout for everyone
	 * owed something who has a bank account. The team then makes the transfers and marks them paid.
	 */
	@Scheduled(cron = Job.PayoutDays.CRON, zone = Job.PayoutDays.ZONE)
	@SchedulerLock(name = "payouts-prepare", lockAtMostFor = "PT30M")
	public void preparePayouts() {
		runs.run(Job.PAYOUTS_PREPARE, () -> {
			PayoutService.Run run = payouts.run(null);
			log.info("payouts: prepared {}, skipped {} (no bank account or nothing due)", run.created().size(),
					run.skipped().size());
		});
	}
}
