package ma.marocsphere.modules.shipping.jobs;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.shipping.services.ShipmentService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tracking (3.13): asks the carrier about every parcel still moving, every 2 hours (ADR-002 D-10). */
@Component
public class ShippingJobs {

	private static final Logger log = LoggerFactory.getLogger(ShippingJobs.class);

	private final ShipmentService shipments;
	private final JobRuns runs;

	public ShippingJobs(ShipmentService shipments, JobRuns runs) {
		this.shipments = shipments;
		this.runs = runs;
	}

	@Scheduled(fixedDelayString = "PT2H", initialDelayString = "PT6M")
	@SchedulerLock(name = "shipments-track", lockAtMostFor = "PT1H")
	public void track() {
		runs.run(Job.SHIPMENTS_TRACK, () -> {
			int done = shipments.refreshMoving();
			if (done > 0) {
				log.info("shipments: tracked {}", done);
			}
		});
	}
}
