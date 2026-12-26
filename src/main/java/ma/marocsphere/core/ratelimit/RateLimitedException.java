package ma.marocsphere.core.ratelimit;

import java.time.Duration;
import java.util.Map;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;

/**
 * Too many calls or wrong passwords (D-82): {@code 429 RATE_LIMITED}, with the seconds to wait in
 * {@code details.retryAfterSeconds} and in the {@code Retry-After} header.
 */
public class RateLimitedException extends AppException {

	private final long retryAfterSeconds;

	public RateLimitedException(Duration wait) {
		this(Math.max(1, wait.plusMillis(999).toSeconds()));
	}

	private RateLimitedException(long seconds) {
		super(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(), Map.of("retryAfterSeconds", seconds));
		this.retryAfterSeconds = seconds;
	}

	public long retryAfterSeconds() {
		return retryAfterSeconds;
	}
}
