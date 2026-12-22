package ma.marocsphere.core.auth;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A JWT that was revoked before its expiry (logout). Keyed by the token's {@code jti}.
 * The TTL index on {@code expiresAt} (migration 0001) makes MongoDB delete the row once the
 * token would have expired anyway, so the collection never grows without bound.
 */
@Document(Collections.TOKEN_BLACKLIST)
public record RevokedToken(@Id String jti, Instant expiresAt) {
}
