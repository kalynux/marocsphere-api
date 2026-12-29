package ma.marocsphere.modules.community.jobs;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.community.models.Post;
import ma.marocsphere.modules.community.services.PostService;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes the drafts their authors forgot, with their photos (P6.1, D-103). */
@Component
public class CommunityJobs {

	static final Duration DRAFTS_KEPT = Duration.ofDays(7);

	private static final Logger log = LoggerFactory.getLogger(CommunityJobs.class);

	private final PostService posts;
	private final JobRuns runs;
	private final Clock clock;

	public CommunityJobs(PostService posts, JobRuns runs, Clock clock) {
		this.posts = posts;
		this.runs = runs;
		this.clock = clock;
	}

	/** Once a day, and soon after each start. */
	@Scheduled(fixedDelayString = "PT24H", initialDelayString = "PT9M")
	@SchedulerLock(name = "posts-delete-drafts", lockAtMostFor = "PT30M")
	public void deleteForgottenDrafts() {
		runs.run(Job.POSTS_DELETE_DRAFTS, () -> deleteForgottenDrafts(clock.instant()));
	}

	public void deleteForgottenDrafts(Instant now) {
		Instant before = now.minus(DRAFTS_KEPT);
		int done = 0;
		for (Post draft : posts.draftsUntouchedSince(before)) {
			try {
				posts.deleteDraft(draft, before);
				done++;
			}
			catch (RuntimeException ex) {
				log.warn("could not delete the draft {}: {}", draft.getId(), ex.toString());
				JobRuns.itemFailed(draft.getId(), ex);
			}
		}
		if (done > 0) {
			log.info("community: {} forgotten drafts deleted", done);
		}
	}
}
