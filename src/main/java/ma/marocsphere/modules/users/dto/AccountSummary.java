package ma.marocsphere.modules.users.dto;

import java.time.Instant;

import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;

/**
 * The account behind a profile, as its owner and the admins see it (never the public). Nested as
 * {@code account} in the client / artisan / guide / DMC responses.
 */
public record AccountSummary(
		String userId,
		String email,
		String firstName,
		String lastName,
		String phone,
		String nationality,
		String preferredLanguage,
		UserStatus status,
		Instant suspendedAt,
		String suspendedReason,
		Instant lastLoginAt,
		Instant createdAt) {

	public static AccountSummary of(User user) {
		return new AccountSummary(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
				user.getPhone(), user.getNationality(), user.getPreferredLanguage(), user.getStatus(),
				user.getSuspendedAt(), user.getSuspendedReason(), user.getLastLoginAt(), user.getCreatedAt());
	}
}
