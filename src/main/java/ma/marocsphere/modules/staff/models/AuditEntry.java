package ma.marocsphere.modules.staff.models;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One change made by a staff member (3.10, D-65): every successful write under {@code /api/admin},
 * and each reading of a reported message or its conversation (P3.4).
 * Never edited or deleted. {@code actorRole} is kept as it was then.
 */
@Document(Collections.AUDIT_LOG)
public class AuditEntry {

	@Id
	private String id;

	private Instant at;

	@Field(targetType = FieldType.OBJECT_ID)
	private String actorUserId;

	private Role actorRole;

	/** {@code POST}, {@code PUT}, {@code PATCH}, {@code DELETE}; {@code GET} for a reported message. */
	private String method;

	/** The route's pattern, e.g. {@code /api/admin/clients/{id}/suspend}. */
	private String route;

	/** The {@code {id}} of the route, when it has one. */
	private String targetId;

	private Map<String, String> pathVariables;

	/** The permissions the request was let in with. */
	private List<String> permissions;

	private int status;

	private String requestId;

	/** What the service added (e.g. the permissions granted, the new account's id). */
	private Map<String, Object> details;

	public AuditEntry() {
	}

	public AuditEntry(Instant at, String actorUserId, Role actorRole, String method, String route, String targetId,
			Map<String, String> pathVariables, List<String> permissions, int status, String requestId,
			Map<String, Object> details) {
		this.at = at;
		this.actorUserId = actorUserId;
		this.actorRole = actorRole;
		this.method = method;
		this.route = route;
		this.targetId = targetId;
		this.pathVariables = pathVariables;
		this.permissions = permissions;
		this.status = status;
		this.requestId = requestId;
		this.details = details;
	}

	public String getId() {
		return id;
	}

	public Instant getAt() {
		return at;
	}

	public String getActorUserId() {
		return actorUserId;
	}

	public Role getActorRole() {
		return actorRole;
	}

	public String getMethod() {
		return method;
	}

	public String getRoute() {
		return route;
	}

	public String getTargetId() {
		return targetId;
	}

	public Map<String, String> getPathVariables() {
		return pathVariables == null ? Map.of() : pathVariables;
	}

	public List<String> getPermissions() {
		return permissions == null ? List.of() : permissions;
	}

	public int getStatus() {
		return status;
	}

	public String getRequestId() {
		return requestId;
	}

	public Map<String, Object> getDetails() {
		return details == null ? Map.of() : details;
	}
}
