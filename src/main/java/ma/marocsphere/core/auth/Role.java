package ma.marocsphere.core.auth;

import java.util.Arrays;
import java.util.List;

/**
 * Every role a user can have. The JWT carries it in its {@code role} claim; Spring Security
 * sees it as the authority {@code ROLE_<name>}, which is what {@code hasRole('CLIENT')} checks.
 *
 * <p>Staff roles form a ladder (3.10, D-64, {@code docs/ADMIN-PERMISSIONS.md}): a member acts only
 * on lower levels. {@link #rank()} orders them (lower is more powerful); ADMIN_DATA sits between
 * ADMIN and SUPPORT, outside the numbered levels.
 */
public enum Role {
	CLIENT(40, null),
	ARTISAN(40, null),
	GUIDE(40, null),
	DMC(40, null),
	SUPPORT(30, 3),
	ADMIN(20, 2),
	ADMIN_DATA(25, null),
	SUPER_ADMIN(10, 1),
	DEVELOPER(0, 0);

	private final int rank;
	private final Integer level;

	Role(int rank, Integer level) {
		this.rank = rank;
		this.level = level;
	}

	/** Lower is more powerful: DEVELOPER 0, SUPER_ADMIN 10, ADMIN 20, ADMIN_DATA 25, SUPPORT 30, users 40. */
	public int rank() {
		return rank;
	}

	/** The staff level (0 to 3); null for ADMIN_DATA (outside the ladder) and the marketplace's users. */
	public Integer level() {
		return level;
	}

	public boolean isStaff() {
		return rank < 40;
	}

	/** Whether this role sits strictly above {@code other}: only then may it act on it. */
	public boolean outranks(Role other) {
		return rank < other.rank;
	}

	public static final List<Role> STAFF = Arrays.stream(values()).filter(Role::isStaff).toList();
}
