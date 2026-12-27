package ma.marocsphere.modules.auth.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The link an account may use now to replace its password (D-83). One per account: a new request
 * replaces the one before, so only the newest link works. Deleted when it is used, when the password
 * changes another way, or by MongoDB at {@code expiresAt} (migration 0019).
 *
 * @param userId the account, and the document's id
 * @param tokenHash the SHA-256 of the link's token: the token itself is only in the mail
 */
@Document(Collections.PASSWORD_RESETS)
public record PasswordReset(@Id String userId, String tokenHash, Instant createdAt, Instant expiresAt) {
}
