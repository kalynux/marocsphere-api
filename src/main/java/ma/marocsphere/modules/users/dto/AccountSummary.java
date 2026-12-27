package ma.marocsphere.modules.users.dto;

import java.time.Instant;

import ma.marocsphere.modules.users.models.UndeliverableReason;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;

/**
 * The account behind a profile, as its owner and the admins see it (never the public). Nested as
 * {@code account} in the client / artisan / guide / DMC responses.
 *
 * @param emailVerifiedAt since when the address is confirmed (P1.4); null: not yet
 * @param emailUndeliverableAt since when no mail is sent to this address (P1.1); null: mail is sent
 */
public record AccountSummary(
		String userId,
		String email,
		Instant emailVerifiedAt,
		String firstName,
		String lastName,
		String phone,
		String nationality,
		String preferredLanguage,
		UserStatus status,
		Instant suspendedAt,
		String suspendedReason,
		Instant emailUndeliverableAt,
		UndeliverableReason emailUndeliverableReason,
		Instant lastLoginAt,
		Instant createdAt) {

	public static AccountSummary of(User user) {
		return new AccountSummary(user.getId(), user.getEmail(), user.getEmailVerifiedAt(), user.getFirstName(), user.getLastName(),
				user.getPhone(), user.getNationality(), user.getPreferredLanguage(), user.getStatus(),
				user.getSuspendedAt(), user.getSuspendedReason(), user.getEmailUndeliverableAt(),
				user.getEmailUndeliverableReason(), user.getLastLoginAt(), user.getCreatedAt());
	}
}
