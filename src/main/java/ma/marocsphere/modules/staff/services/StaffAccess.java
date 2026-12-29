package ma.marocsphere.modules.staff.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.PermissionMatrix;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Who is calling and what they may do (3.10, D-64). The account is read once per request, so a
 * change to someone's permissions applies on their next request. Also collects, for the audit
 * log, which permissions a request used and any notes the services add.
 */
@Component
public class StaffAccess {

	static final String CALLER = StaffAccess.class.getName() + ".caller";
	static final String USED = StaffAccess.class.getName() + ".used";
	static final String NOTES = StaffAccess.class.getName() + ".notes";
	static final String AUDITED = StaffAccess.class.getName() + ".audited";

	private final UserRepository users;

	public StaffAccess(UserRepository users) {
		this.users = users;
	}

	public static Set<Permission> permissionsOf(User user) {
		return PermissionMatrix.effective(user.getRole(), user.getPermissionGrants(), user.getPermissionRevocations());
	}

	/** The signed-in account of this request. */
	public User caller() {
		RequestAttributes attrs = RequestContextHolder.currentRequestAttributes();
		Object cached = attrs.getAttribute(CALLER, RequestAttributes.SCOPE_REQUEST);
		if (cached instanceof User user) {
			return user;
		}
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || auth.getName() == null) {
			throw new AppException(ErrorCode.AUTH_MISSING_TOKEN);
		}
		User user = users.findById(auth.getName()).orElseThrow(() -> new AppException(ErrorCode.AUTH_MISSING_TOKEN));
		attrs.setAttribute(CALLER, user, RequestAttributes.SCOPE_REQUEST);
		return user;
	}

	public boolean has(Permission permission) {
		return permissionsOf(caller()).contains(permission);
	}

	/** Passes when the caller holds one of {@code anyOf}; else 403 naming them. */
	public void require(Permission... anyOf) {
		Set<Permission> held = permissionsOf(caller());
		for (Permission p : anyOf) {
			if (held.contains(p)) {
				used().add(p.name());
				return;
			}
		}
		List<String> names = Arrays.stream(anyOf).map(Permission::name).toList();
		throw new AppException(ErrorCode.AUTH_FORBIDDEN, "You need the permission " + String.join(" or ", names),
				Map.of("permission", names.size() == 1 ? names.getFirst() : names));
	}

	/** For someone's private messages: needs {@code permission}, and this request goes in the audit log even if it only reads (P3.4). */
	public void requireAudited(Permission permission) {
		require(permission);
		RequestContextHolder.currentRequestAttributes().setAttribute(AUDITED, true, RequestAttributes.SCOPE_REQUEST);
	}

	public boolean isAuditedRead() {
		return RequestContextHolder.currentRequestAttributes()
			.getAttribute(AUDITED, RequestAttributes.SCOPE_REQUEST) != null;
	}

	/** Something the audit entry of this request should say (e.g. the permissions granted). */
	public void note(String key, Object value) {
		notes().put(key, value);
	}

	/** The permissions this request was let in with. */
	public List<String> usedPermissions() {
		return new ArrayList<>(used());
	}

	/** The notes of this request, or null when there are none. */
	public Map<String, Object> notesOfRequest() {
		Map<String, Object> n = notes();
		return n.isEmpty() ? null : Map.copyOf(n);
	}

	@SuppressWarnings("unchecked")
	private Set<String> used() {
		RequestAttributes attrs = RequestContextHolder.currentRequestAttributes();
		Object v = attrs.getAttribute(USED, RequestAttributes.SCOPE_REQUEST);
		if (v == null) {
			v = new LinkedHashSet<String>();
			attrs.setAttribute(USED, v, RequestAttributes.SCOPE_REQUEST);
		}
		return (Set<String>) v;
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> notes() {
		RequestAttributes attrs = RequestContextHolder.currentRequestAttributes();
		Object v = attrs.getAttribute(NOTES, RequestAttributes.SCOPE_REQUEST);
		if (v == null) {
			v = new LinkedHashMap<String, Object>();
			attrs.setAttribute(NOTES, v, RequestAttributes.SCOPE_REQUEST);
		}
		return (Map<String, Object>) v;
	}
}
