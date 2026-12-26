package ma.marocsphere.modules.auth.models;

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
 * @param blockedUntil no password is read before it; null when the next try is free
 * @param alertedAt when the account's owner last got the mail
 */
@Document(Collections.LOGIN_ATTEMPTS)
public record LoginAttempts(@Id String id, @Version Long version, int wrong, Instant lastWrongAt,
		Instant blockedUntil, Instant alertedAt, Instant expiresAt) {
}
