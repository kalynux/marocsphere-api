package ma.marocsphere.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The limits against abuse (launch plan P1.10, D-82).
 *
 * @param loginDelay the wait after wrong passwords on one account
 */
@Validated
@ConfigurationProperties("marocsphere.limits")
public record RateLimitProperties(@NotNull @Valid LoginDelay loginDelay) {

	/**
	 * @param freeTries {@code LOGIN_FREE_TRIES} (3): wrong passwords in a row without a wait
	 * @param waits {@code LOGIN_WAITS}: the wait after each one more; the last is the longest
	 * @param alertAfter {@code LOGIN_ALERT_AFTER} (10): the wrong password that sends a mail to the
	 * account's owner
	 */
	public record LoginDelay(
			@NotNull(message = "LOGIN_FREE_TRIES must be set")
			@Min(value = 1, message = "LOGIN_FREE_TRIES must be at least 1") Integer freeTries,
			@NotEmpty(message = "LOGIN_WAITS must hold at least one duration, such as 1m,2m,4m") List<Duration> waits,
			@NotNull(message = "LOGIN_ALERT_AFTER must be set")
			@Min(value = 1, message = "LOGIN_ALERT_AFTER must be at least 1") Integer alertAfter) {

		@AssertTrue(message = "LOGIN_WAITS must hold durations between 1 second and 23 hours")
		public boolean isWaitsInRange() {
			return waits == null || waits.stream()
				.allMatch(w -> w.compareTo(Duration.ofSeconds(1)) >= 0 && w.compareTo(Duration.ofHours(23)) <= 0);
		}

		/** The wait that follows this many wrong passwords in a row; zero while they are free. */
		public Duration after(int wrong) {
			return wrong <= freeTries ? Duration.ZERO : waits.get(Math.min(wrong - freeTries, waits.size()) - 1);
		}
	}
}
