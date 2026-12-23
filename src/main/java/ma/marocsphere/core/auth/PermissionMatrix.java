package ma.marocsphere.core.auth;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * A staff member's effective permissions (3.10, D-64): their level's defaults, plus what was
 * granted, minus what was revoked. Only grants the role may hold count, so a stored grant that
 * a later rule forbids is simply ignored. A DEVELOPER holds everything, always. Codes no longer
 * in {@link Permission} are ignored.
 */
public final class PermissionMatrix {

	private PermissionMatrix() {
	}

	public static Set<Permission> effective(Role role, Collection<String> grants, Collection<String> revocations) {
		if (role == null || !role.isStaff()) {
			return EnumSet.noneOf(Permission.class);
		}
		if (role == Role.DEVELOPER) {
			return EnumSet.allOf(Permission.class);
		}
		Set<Permission> out = Permission.defaultsFor(role);
		if (grants != null) {
			grants.stream()
				.map(Permission::of)
				.flatMap(java.util.Optional::stream)
				.filter(p -> p.isGrantableTo(role))
				.forEach(out::add);
		}
		if (revocations != null) {
			revocations.stream().map(Permission::of).flatMap(java.util.Optional::stream).forEach(out::remove);
		}
		return out;
	}
}
