package ma.marocsphere.modules.staff.services;

import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.staff.dto.StaffDtos;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Staff accounts and their permission matrices (3.10, D-64, D-65, {@code docs/ADMIN-PERMISSIONS.md}).
 * Which permission an action needs depends on the target's role, so it is checked here.
 * The two actions on an account of any role, about its email address, are here too.
 * Besides the permission, two rules hold whatever the matrix says: nobody acts on their own
 * account, and nobody acts on their own level or above (the one exception: a SUPER_ADMIN creates
 * another SUPER_ADMIN).
 */
@Service
public class StaffService {

	/** Created through {@code /api/admin/staff}. SUPPORT has a profile (support-agents); DEVELOPER only on the server. */
	static final Set<Role> CREATABLE = EnumSet.of(Role.SUPER_ADMIN, Role.ADMIN, Role.ADMIN_DATA);

	private final UserService users;
	private final StaffAccess access;

	private final Clock clock;

	public StaffService(UserService users, StaffAccess access, Clock clock) {
		this.users = users;
		this.access = access;
		this.clock = clock;
	}

	enum Action {
		VIEW, EDIT, SUSPEND, CLOSE
	}

	/** The permission an action on an account of {@code role} needs; empty when no one may do it here. */
	static Optional<Permission> needed(Role role, Action action) {
		return Optional.ofNullable(switch (role) {
			case DEVELOPER -> action == Action.VIEW ? Permission.DEVELOPER_STAFF_VIEW : null;
			case SUPER_ADMIN -> action == Action.VIEW ? Permission.SUPER_ADMIN_STAFF_VIEW
					: Permission.SUPER_ADMIN_STAFF_MANAGE;
			case ADMIN -> switch (action) {
				case VIEW -> Permission.ADMIN_STAFF_VIEW;
				case EDIT -> Permission.ADMIN_STAFF_EDIT;
				case SUSPEND -> Permission.ADMIN_STAFF_SUSPEND;
				case CLOSE -> Permission.ADMIN_STAFF_CLOSE;
			};
			case ADMIN_DATA -> switch (action) {
				case VIEW -> Permission.DATA_STAFF_VIEW;
				case EDIT -> Permission.DATA_STAFF_EDIT;
				case SUSPEND -> Permission.DATA_STAFF_SUSPEND;
				case CLOSE -> Permission.DATA_STAFF_CLOSE;
			};
			case SUPPORT -> switch (action) {
				case VIEW -> Permission.SUPPORT_STAFF_VIEW;
				case EDIT -> Permission.SUPPORT_STAFF_EDIT;
				case SUSPEND -> Permission.SUPPORT_STAFF_SUSPEND;
				case CLOSE -> Permission.SUPPORT_STAFF_CLOSE;
			};
			case CLIENT, ARTISAN, GUIDE, DMC -> null;
		});
	}

	// ── Reading ──────────────────────────────────────────────────────────────

	/** Staff of {@code role}, or of every staff role the caller may see. Newest first. */
	public Page<User> page(Role role, UserStatus status, String q, Pageable pageable) {
		List<Role> roles;
		if (role != null) {
			if (!role.isStaff()) {
				throw UserService.invalidField("role", "Not a staff role");
			}
			access.require(needed(role, Action.VIEW).orElseThrow());
			roles = List.of(role);
		}
		else {
			roles = Role.STAFF.stream().filter(r -> access.has(needed(r, Action.VIEW).orElseThrow())).toList();
			if (roles.isEmpty()) {
				throw new AppException(ErrorCode.AUTH_FORBIDDEN, "You may not see any staff accounts");
			}
		}
		return users.page(roles, status, q, pageable);
	}

	public User view(String id) {
		User target = staff(id);
		if (!target.getId().equals(access.caller().getId())) {
			access.require(needed(target.getRole(), Action.VIEW).orElseThrow());
		}
		return target;
	}

	// ── Changing accounts ────────────────────────────────────────────────────

	public User create(StaffDtos.Create req) {
		Role role = req.role();
		if (!CREATABLE.contains(role)) {
			throw UserService.invalidField("role", role == Role.SUPPORT
					? "Support agents are created at /api/admin/support-agents"
					: "role is SUPER_ADMIN, ADMIN or ADMIN_DATA");
		}
		access.require(role == Role.SUPER_ADMIN ? Permission.SUPER_ADMIN_STAFF_CREATE
				: needed(role, Action.EDIT).orElseThrow());
		User user = users.newUserByAdmin(req.account(), role);
		users.insertWithProfile(user, () -> {
		});
		access.note("createdUserId", user.getId());
		access.note("role", role.name());
		return user;
	}

	public User update(String id, AccountFields fields) {
		User target = changeable(id, Action.EDIT);
		return users.updateIdentity(target.getId(), fields);
	}

	public User suspend(String id, String reason) {
		User target = changeable(id, Action.SUSPEND);
		return users.suspend(target.getId(), reason);
	}

	public User reactivate(String id) {
		User target = changeable(id, Action.SUSPEND);
		return users.reactivate(target.getId());
	}

	public void close(String id) {
		User target = changeable(id, Action.CLOSE);
		users.closeAndAnonymise(target.getId());
	}

	/**
	 * Mail is sent to an account again (launch plan P1.1, D-79), for whoever may edit that account: a
	 * marketplace account by {@code ACCOUNTS_EDIT}, a staff account by its level's rule.
	 */
	public User clearEmailUndeliverable(String userId) {
		User target = editableAccount(userId);
		if (target.getEmailUndeliverableAt() != null) {
			access.note("emailUndeliverableAt", target.getEmailUndeliverableAt().toString());
		}
		return users.clearEmailUndeliverable(userId);
	}

	/** Confirms the address of someone who never receives the link (launch plan P1.4, D-84), by the same rule. */
	public User confirmEmail(String userId) {
		User target = editableAccount(userId);
		access.note("alreadyConfirmed", target.getEmailVerifiedAt() != null);
		return users.confirmEmailByHand(userId, clock.instant());
	}

	/** Any account the caller may edit: a marketplace one by {@code ACCOUNTS_EDIT}, a staff one by its level's rule. */
	private User editableAccount(String userId) {
		Optional<User> target = users.findById(userId);
		if (target.isPresent() && target.get().getRole().isStaff()) {
			changeable(userId, Action.EDIT);
		}
		else {
			access.require(Permission.ACCOUNTS_EDIT);
			if (target.isEmpty()) {
				throw new AppException(ErrorCode.NOT_FOUND, "Account not found");
			}
		}
		return target.get();
	}

	/** The target, once the caller may do {@code action} to it. */
	private User changeable(String id, Action action) {
		User target = staff(id);
		User caller = access.caller();
		if (target.getId().equals(caller.getId())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN,
					"Not on your own account: your profile and password are under /api/account");
		}
		Permission needed = needed(target.getRole(), action)
			.orElseThrow(() -> new AppException(ErrorCode.AUTH_FORBIDDEN,
					target.getRole() + " accounts are managed on the server only"));
		access.require(needed);
		if (!caller.getRole().outranks(target.getRole())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "Only someone above " + target.getRole()
					+ " may do this", Map.of("permission", needed.name()));
		}
		return target;
	}

	// ── Permission matrices ──────────────────────────────────────────────────

	public StaffDtos.MatrixView matrix(String id) {
		User target = staff(id);
		User caller = access.caller();
		if (!target.getId().equals(caller.getId())) {
			access.require(Permission.PERMISSIONS_VIEW);
			if (target.getRole().outranks(caller.getRole())) {
				throw new AppException(ErrorCode.AUTH_FORBIDDEN, "Only someone at or above " + target.getRole()
						+ " may see this", Map.of("permission", Permission.PERMISSIONS_VIEW.name()));
			}
		}
		return matrixView(target, editable(caller, target));
	}

	/**
	 * Replaces the person's grants and revocations. A grant must be possible for their level and
	 * held by the caller; what their level has anyway is not stored as a grant, and revoking what
	 * it does not have is ignored.
	 */
	public StaffDtos.MatrixView setMatrix(String id, StaffDtos.PermissionsRequest req) {
		User target = staff(id);
		User caller = access.caller();
		access.require(Permission.PERMISSIONS_MANAGE);
		if (!editable(caller, target)) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, target.getId().equals(caller.getId())
					? "You cannot change your own permissions"
					: "Only someone above " + target.getRole() + " may change these permissions",
					Map.of("permission", Permission.PERMISSIONS_MANAGE.name()));
		}
		Role role = target.getRole();
		Set<Permission> defaults = Permission.defaultsFor(role);
		Set<Permission> callerHolds = StaffAccess.permissionsOf(caller);
		Set<Permission> grants = EnumSet.noneOf(Permission.class);
		List<String> requested = req.grants() == null ? List.of() : req.grants();
		for (int i = 0; i < requested.size(); i++) {
			String field = "grants[" + i + "]";
			Permission p = Permission.of(requested.get(i))
				.orElseThrow(() -> UserService.invalidField(field, "Not a permission"));
			if (!p.isGrantableTo(role)) {
				throw UserService.invalidField(field, p + " cannot be given to " + role);
			}
			if (!callerHolds.contains(p)) {
				throw new AppException(ErrorCode.AUTH_FORBIDDEN, "You can only give a permission you hold",
						Map.of("permission", p.name()));
			}
			if (!defaults.contains(p)) {
				grants.add(p);
			}
		}
		Set<Permission> revocations = EnumSet.noneOf(Permission.class);
		List<String> revoked = req.revocations() == null ? List.of() : req.revocations();
		for (int i = 0; i < revoked.size(); i++) {
			String field = "revocations[" + i + "]";
			Permission p = Permission.of(revoked.get(i))
				.orElseThrow(() -> UserService.invalidField(field, "Not a permission"));
			if (grants.contains(p)) {
				throw UserService.invalidField(field, p + " is both granted and revoked");
			}
			if (defaults.contains(p)) {
				revocations.add(p);
			}
		}
		access.note("before", Map.of("grants", target.getPermissionGrants(), "revocations",
				target.getPermissionRevocations()));
		List<String> g = grants.stream().map(Permission::name).toList();
		List<String> r = revocations.stream().map(Permission::name).toList();
		access.note("after", Map.of("grants", g, "revocations", r));
		User saved = users.setPermissions(target.getId(), new ArrayList<>(g), new ArrayList<>(r));
		return matrixView(saved, true);
	}

	private static boolean editable(User caller, User target) {
		return !target.getId().equals(caller.getId()) && target.getRole() != Role.DEVELOPER
				&& caller.getRole().outranks(target.getRole())
				&& StaffAccess.permissionsOf(caller).contains(Permission.PERMISSIONS_MANAGE);
	}

	private static StaffDtos.MatrixView matrixView(User u, boolean editable) {
		Role role = u.getRole();
		Set<Permission> effective = StaffAccess.permissionsOf(u);
		List<StaffDtos.PermissionRow> rows = new ArrayList<>();
		for (Permission p : Permission.values()) {
			boolean byDefault = p.isDefaultFor(role);
			rows.add(new StaffDtos.PermissionRow(p, p.group(), p.write(), byDefault,
					!byDefault && u.getPermissionGrants().contains(p.name()) && p.isGrantableTo(role),
					byDefault && u.getPermissionRevocations().contains(p.name()) && role != Role.DEVELOPER,
					effective.contains(p), p.isGrantableTo(role)));
		}
		return new StaffDtos.MatrixView(StaffDtos.StaffView.of(u), editable, rows);
	}

	/** A staff account, else 404 (a marketplace account is not found here). */
	private User staff(String id) {
		User u = users.findById(id).filter(x -> x.getRole().isStaff())
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Staff member not found"));
		if (u.getStatus() == UserStatus.CLOSED) {
			throw new AppException(ErrorCode.NOT_FOUND, "Staff member not found");
		}
		return u;
	}
}
