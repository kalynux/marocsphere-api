package ma.marocsphere.modules.users.dto;

import java.time.Instant;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.users.models.User;

/**
 * The signed-in user, as login, sign-up and {@code GET /api/account/me} return it. The frontends
 * pick the dashboard from {@code role} (D-36). Never carries the password hash or the token.
 *
 * @param emailVerifiedAt since when the address is confirmed (P1.4); null: not yet, some actions are refused
 * @param profileId the id in the role's profile collection, null for roles without one
 */
public record AccountResponse(
		String id,
		String email,
		Instant emailVerifiedAt,
		Role role,
		String firstName,
		String lastName,
		String phone,
		String nationality,
		String preferredLanguage,
		String profileId,
		Instant createdAt) {

	public static AccountResponse of(User user, String profileId) {
		return new AccountResponse(user.getId(), user.getEmail(), user.getEmailVerifiedAt(), user.getRole(), user.getFirstName(),
				user.getLastName(), user.getPhone(), user.getNationality(), user.getPreferredLanguage(), profileId,
				user.getCreatedAt());
	}
}
