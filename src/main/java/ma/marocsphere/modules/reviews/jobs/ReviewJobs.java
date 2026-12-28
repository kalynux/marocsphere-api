package ma.marocsphere.modules.reviews.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.reviews.services.ReviewInvitations;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** The invitations to review (P2.6), run like the booking jobs ({@code JobsConfig}, ADR-002 D-10). */
@Component
public class ReviewJobs {

	private static final Logger log = LoggerFactory.getLogger(ReviewJobs.class);

	private final ReviewInvitations invitations;
	private final JobRuns runs;
	private final Clock clock;

	public ReviewJobs(ReviewInvitations invitations, JobRuns runs, Clock clock) {
		this.invitations = invitations;
		this.runs = runs;
		this.clock = clock;
	}

	/** Every hour: whose session or delivery is a day old. */
	@Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT6M")
	@SchedulerLock(name = "reviews-invite", lockAtMostFor = "PT30M")
	public void invite() {
		runs.run(Job.REVIEWS_INVITE, () -> {
			int done = invitations.send(clock.instant());
			if (done > 0) {
				log.info("reviews: {} invitations", done);
			}
		});
	}
}
