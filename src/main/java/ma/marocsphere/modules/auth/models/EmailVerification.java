package ma.marocsphere.modules.auth.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A link sent to confirm an address (D-84). An account may have several: each works until its own end.
 * Deleted by MongoDB at {@code expiresAt} (migration 0020), or when the account closes.
 *
 * @param email where it was sent: the link confirms this address and no other
 * @param tokenHash the SHA-256 of the link's token: the token itself is only in the mail
 */
@Document(Collections.EMAIL_VERIFICATIONS)
public record EmailVerification(@Id String id, @Field(targetType = FieldType.OBJECT_ID) String userId, String email,
		String tokenHash, Instant createdAt, Instant expiresAt) {
}
