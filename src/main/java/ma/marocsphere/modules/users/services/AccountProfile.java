package ma.marocsphere.modules.users.services;

import java.util.Optional;

import ma.marocsphere.core.auth.Role;

/**
 * The profile collection of one role (ADR-001 D-2), as the users module sees it. Each profile
 * module (clients, artisans, guides, …) implements it, so {@code users} never depends on them.
 */
public interface AccountProfile {

	/** The role whose accounts have this kind of profile. */
	Role role();

	/** The id of this user's profile, if they have one. */
	Optional<String> profileId(String userId);

	/**
	 * Removes the personal data from this user's profile when the account is closed (D-38). The
	 * profile itself stays: orders, bookings and reviews point to it.
	 */
	void anonymise(String userId);
}
