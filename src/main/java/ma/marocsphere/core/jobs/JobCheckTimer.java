package ma.marocsphere.core.jobs;

import java.time.Clock;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/**
 * Runs {@link JobCheck} every two minutes on a thread of its own, not as one more scheduled job: it must still run when
 * what runs the jobs is stuck.
 */
public class JobCheckTimer implements SmartLifecycle {

	private static final Logger log = LoggerFactory.getLogger(JobCheckTimer.class);

	private static final int EVERY_MINUTES = 2;

	private final JobCheck check;
	private final Clock clock;
	private ScheduledExecutorService thread;

	public JobCheckTimer(JobCheck check, Clock clock) {
		this.check = check;
		this.clock = clock;
	}

	@Override
	public void start() {
		thread = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("job-check").factory());
		thread.scheduleWithFixedDelay(this::checkNow, 1, EVERY_MINUTES, TimeUnit.MINUTES);
	}

	private void checkNow() {
		try {
			check.check(clock.instant());
		}
		catch (RuntimeException ex) {
			// Thrown further, it would end the timer.
			log.error("the jobs could not be checked", ex);
		}
	}

	@Override
	public void stop() {
		thread.shutdownNow();
		thread = null;
	}

	@Override
	public boolean isRunning() {
		return thread != null;
	}
}
