package ma.marocsphere.core.auth;

/**
 * Every role a user can have. The JWT carries it in its {@code role} claim; Spring Security
 * sees it as the authority {@code ROLE_<name>}, which is what {@code hasRole('CLIENT')} checks.
 */
public enum Role {
	CLIENT,
	ARTISAN,
	GUIDE,
	DMC,
	SUPPORT,
	ADMIN,
	ADMIN_DATA
}
