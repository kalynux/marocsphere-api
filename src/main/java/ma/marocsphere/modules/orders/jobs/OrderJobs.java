package ma.marocsphere.modules.orders.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.orders.services.OrderService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** The order jobs (3.13), run like the booking jobs ({@code JobsConfig}, ADR-002 D-10). */
@Component
public class OrderJobs {

	private static final Logger log = LoggerFactory.getLogger(OrderJobs.class);

	private final OrderService orders;
	private final JobRuns runs;
	private final Clock clock;

	public OrderJobs(OrderService orders, JobRuns runs, Clock clock) {
		this.orders = orders;
		this.runs = runs;
		this.clock = clock;
	}

	/** Every 5 minutes: checkouts not paid in time are cancelled, their stock returns. */
	@Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT2M")
	@SchedulerLock(name = "orders-expire-unpaid", lockAtMostFor = "PT4M")
	public void expireUnpaid() {
		runs.run(Job.ORDERS_EXPIRE_UNPAID, () -> {
			int done = orders.expireUnpaid(clock.instant());
			if (done > 0) {
				log.info("orders: cancelled {} not paid in time", done);
			}
		});
	}

	/** Every hour: whose order must be shipped soon (P2.6). */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT4M")
	@SchedulerLock(name = "orders-remind", lockAtMostFor = "PT30M")
	public void remind() {
		runs.run(Job.ORDERS_REMIND, () -> {
			int done = orders.remindToShip(clock.instant());
			if (done > 0) {
				log.info("orders: {} reminders to ship", done);
			}
		});
	}

	/** Every hour: paid orders not shipped by their deadline are cancelled and refunded. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
	@SchedulerLock(name = "orders-cancel-unshipped", lockAtMostFor = "PT30M")
	public void cancelUnshipped() {
		runs.run(Job.ORDERS_CANCEL_UNSHIPPED, () -> {
			int done = orders.cancelUnshipped(clock.instant());
			if (done > 0) {
				log.warn("orders: cancelled {} not shipped in time", done);
			}
		});
	}
}
