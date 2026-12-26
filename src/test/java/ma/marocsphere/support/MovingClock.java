package ma.marocsphere.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** The application's clock, moved by the test: {@code @Import(MovingClock.Config.class)}. */
public class MovingClock extends Clock {

	@TestConfiguration(proxyBeanMethods = false)
	public static class Config {

		@Bean
		@Primary
		MovingClock movingClock() {
			return new MovingClock();
		}
	}

	private volatile Instant now;

	public MovingClock() {
		reset();
	}

	/**
	 * An hour from now, where the clock then stands still. Not the real time: MongoDB deletes by the real
	 * one, and a slow test would lose a count of one minute.
	 */
	public void reset() {
		now = Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MILLIS);
	}

	public void forward(Duration by) {
		now = now.plus(by);
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}
}
