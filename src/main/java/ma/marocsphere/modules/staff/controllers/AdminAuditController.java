package ma.marocsphere.modules.staff.controllers;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.staff.dto.StaffDtos;
import ma.marocsphere.modules.staff.models.AuditEntry;
import ma.marocsphere.modules.staff.services.AuditService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The audit log (3.10, D-65): every change made by staff, newest first. */
@RestController
@RequestMapping("/api/admin/audit")
@StaffOnly
public class AdminAuditController {

	private final AuditService audit;
	private final UserService users;

	public AdminAuditController(AuditService audit, UserService users) {
		this.audit = audit;
		this.users = users;
	}

	/** {@code ?actorUserId=&targetId=&from=&to=} ({@code from} / {@code to}: ISO instants). */
	@GetMapping
	@RequiresPermission(Permission.AUDIT_VIEW)
	public ApiResponse<List<StaffDtos.AuditView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String actorUserId, @RequestParam(required = false) String targetId,
			@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
		Page<AuditEntry> page = audit.page(new AuditService.Filter(actorUserId, targetId, from, to),
				paging.pageable(Sort.by(Sort.Order.desc("at"), Sort.Order.desc("id"))));
		Map<String, User> actors = users.findByIds(page.getContent().stream().map(AuditEntry::getActorUserId).toList());
		return ApiResponse.page(page.getContent().stream()
			.map(e -> StaffDtos.AuditView.of(e, actors.get(e.getActorUserId())))
			.toList(), PageMeta.from(page));
	}
}
