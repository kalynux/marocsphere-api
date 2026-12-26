package ma.marocsphere.modules.auth.models;

import java.time.Duration;
import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The wrong passwords in a row on one email address, whether an account has it or not (D-82).
 * Written only by {@code LoginGuard}; deleted by MongoDB at {@code expiresAt} (migration 0018).
 *
 * @param id the address's fingerprint, never the address
 * @param waitUntil no password is read before it; null when the next try is free
 * @param alertedAt when the account's owner last got the mail
 */
@Document(Collections.LOGIN_ATTEMPTS)
public record LoginAttempts(@Id String id, @Version Long version, int wrong, Instant lastWrongAt,
		Instant waitUntil, Instant alertedAt, Instant expiresAt) {

	/** Without a wrong password for this long, the count starts again from zero. */
	public static final Duration MEMORY = Duration.ofHours(24);

	public static LoginAttempts none(String id) {
		return new LoginAttempts(id, null, 0, null, null, null, null);
	}

	public boolean waitingAt(Instant now) {
		return waitUntil != null && waitUntil.isAfter(now);
	}

	/** The wrong passwords in a row, one more included. */
	public int withOneMoreAt(Instant now) {
		return lastWrongAt == null || !lastWrongAt.plus(MEMORY).isAfter(now) ? 1 : wrong + 1;
	}

	/** After one more wrong password, followed by this wait. */
	public LoginAttempts oneMoreAt(Instant now, Duration wait) {
		return new LoginAttempts(id, version, withOneMoreAt(now), now, wait.isZero() ? null : now.plus(wait), alertedAt,
				now.plus(MEMORY));
	}
}
