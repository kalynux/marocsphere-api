package ma.marocsphere.modules.auth.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The change of address an account has waiting (D-86). One per account: a new request replaces the one
 * before, so only the newest link works. Deleted when it is used or cancelled, with a new password, when
 * the account closes, or by MongoDB at {@code expiresAt} (migration 0021).
 *
 * @param userId the account, and the document's id
 * @param newEmail where the link was sent
 * @param tokenHash the SHA-256 of the link's token: the token itself is only in the mail
 * @param passwordChangedAt the account's, when the change was asked: once it differs, the password that
 * allowed the change is no longer the account's
 */
@Document(Collections.EMAIL_CHANGES)
public record EmailChange(@Id String userId, String newEmail, String tokenHash, Instant passwordChangedAt,
		Instant createdAt, Instant expiresAt) {
}
