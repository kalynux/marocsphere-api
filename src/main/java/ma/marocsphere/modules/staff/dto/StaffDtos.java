package ma.marocsphere.modules.staff.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.staff.models.AuditEntry;
import ma.marocsphere.modules.users.dto.AccountSummary;
import ma.marocsphere.modules.users.dto.NewAccountFields;
import ma.marocsphere.modules.users.models.User;

/** What {@code /api/admin/staff}, {@code /api/admin/audit} and {@code /api/account/permissions} use (3.10). */
public final class StaffDtos {

	private StaffDtos() {
	}

	/** {@code role}: SUPER_ADMIN, ADMIN or ADMIN_DATA. The password is at least 12 characters. */
	public record Create(@NotNull(message = "role is required") Role role,
			@NotNull(message = "account is required") @Valid NewAccountFields account) {
	}

	/** The whole matrix as it should be: codes granted beyond the defaults, and defaults revoked. */
	public record PermissionsRequest(
			@Size(max = 100, message = "At most 100 grants") List<String> grants,
			@Size(max = 100, message = "At most 100 revocations") List<String> revocations) {
	}

	/** {@code level}: 0 to 3, null for ADMIN_DATA. */
	public record StaffView(String id, Role role, Integer level, AccountSummary account) {

		public static StaffView of(User u) {
			return new StaffView(u.getId(), u.getRole(), u.getRole().level(), AccountSummary.of(u));
		}
	}

	/**
	 * One row of a matrix. {@code byDefault}: the level has it. {@code granted} / {@code revoked}:
	 * changed for this person. {@code grantable}: it may be given to this person's level.
	 */
	public record PermissionRow(Permission code, Permission.Group group, boolean write, boolean byDefault,
			boolean granted, boolean revoked, boolean effective, boolean grantable) {
	}

	/** {@code editable}: the caller may change this matrix. */
	public record MatrixView(StaffView member, boolean editable, List<PermissionRow> permissions) {
	}

	/** The caller's own: what the dashboard shows or hides. */
	public record MyPermissions(Role role, Integer level, boolean staff, List<Permission> permissions) {
	}

	public record Actor(String id, Role role, String firstName, String lastName, String email) {
	}

	public record AuditView(String id, Instant at, Actor actor, String method, String route, String targetId,
			Map<String, String> pathVariables, List<String> permissions, int status, String requestId,
			Map<String, Object> details) {

		public static AuditView of(AuditEntry e, User actor) {
			Actor a = actor == null ? new Actor(e.getActorUserId(), e.getActorRole(), null, null, null)
					: new Actor(e.getActorUserId(), e.getActorRole(), actor.getFirstName(), actor.getLastName(),
							actor.getEmail());
			return new AuditView(e.getId(), e.getAt(), a, e.getMethod(), e.getRoute(), e.getTargetId(),
					e.getPathVariables(), e.getPermissions(), e.getStatus(), e.getRequestId(), e.getDetails());
		}
	}
}
