package ma.marocsphere.modules.staff.web;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.staff.models.AuditEntry;
import ma.marocsphere.modules.staff.services.AuditService;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.users.models.User;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * The permission check and the audit log of every {@code /api/admin} route (3.10, D-64, D-65).
 *
 * <ul>
 *   <li>Before: the route's {@link RequiresPermission} must be held. A route without one is
 *       refused (deny by default).</li>
 *   <li>After a successful write, or a read marked {@code auditRead}: one {@link AuditEntry}.</li>
 * </ul>
 */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

	private static final Set<String> READS = Set.of("GET", "HEAD", "OPTIONS");

	private final StaffAccess access;
	private final AuditService audit;

	public PermissionInterceptor(StaffAccess access, AuditService audit) {
		this.access = access;
		this.audit = audit;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!(handler instanceof HandlerMethod method)) {
			return true;
		}
		RequiresPermission rule = method.getMethodAnnotation(RequiresPermission.class);
		if (rule == null) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "This route has no permission rule");
		}
		if (rule.value().length > 0) {
			access.require(rule.value());
		}
		else if (!rule.inService()) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "This route has no permission rule");
		}
		return true;
	}

	@Override
	@SuppressWarnings("unchecked")
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception ex) {
		if (ex != null || response.getStatus() / 100 != 2 || !(handler instanceof HandlerMethod method)
				|| (READS.contains(request.getMethod()) && !isAuditedRead(method))) {
			return;
		}
		User caller = access.caller();
		Map<String, String> vars = (Map<String, String>) request
			.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		String route = (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
		audit.record(new AuditEntry(Instant.now(), caller.getId(), caller.getRole(), request.getMethod(),
				route == null ? request.getRequestURI() : route, vars == null ? null : vars.get("id"),
				vars == null || vars.isEmpty() ? null : Map.copyOf(vars), access.usedPermissions(),
				response.getStatus(), MDC.get("requestId"), access.notesOfRequest()));
	}

	private static boolean isAuditedRead(HandlerMethod method) {
		RequiresPermission rule = method.getMethodAnnotation(RequiresPermission.class);
		return rule != null && rule.auditRead();
	}
}
