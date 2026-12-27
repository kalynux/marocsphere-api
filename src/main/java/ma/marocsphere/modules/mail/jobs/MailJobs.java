package ma.marocsphere.modules.mail.jobs;

import java.time.Clock;

import ma.marocsphere.core.jobs.Job;
import ma.marocsphere.core.jobs.JobRuns;
import ma.marocsphere.modules.mail.services.MailSender;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** The mail job (launch plan P1.1), run like the booking jobs ({@code JobsConfig}, ADR-002 D-10). */
@Component
public class MailJobs {

	private static final Logger log = LoggerFactory.getLogger(MailJobs.class);

	private final MailSender sender;
	private final JobRuns runs;
	private final Clock clock;

	public MailJobs(MailSender sender, JobRuns runs, Clock clock) {
		this.sender = sender;
		this.runs = runs;
		this.clock = clock;
	}

	/** Every 10 seconds: a person waits for a sign-in or a verification mail. */
	@Scheduled(fixedDelayString = "PT10S", initialDelayString = "PT20S")
	@SchedulerLock(name = "mail-send", lockAtMostFor = "PT10M")
	public void send() {
		runs.run(Job.MAIL_SEND, () -> {
			int sent = sender.sendDue(clock);
			if (sent > 0) {
				log.info("mail: sent {}", sent);
			}
		});
	}
}
