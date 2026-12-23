package ma.marocsphere.modules.support.controllers;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.support.dto.SupportAgentDtos.SupportAgentResponse;
import ma.marocsphere.modules.support.dto.SupportAgentDtos;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.support.services.SupportAgentService;
import ma.marocsphere.modules.users.dto.SuspendRequest;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/admin/support-agents} (3.7, inventory #151, #153–#155). The only way to
 * create a SUPPORT account. Each route's permission: docs/ADMIN-PERMISSIONS.md. Suspending or closing an agent puts their open conversations back in the shared queue.
 */
@RestController
@RequestMapping("/api/admin/support-agents")
@StaffOnly
public class AdminSupportAgentController {

	private final SupportAgentService agents;
	private final UserService users;

	public AdminSupportAgentController(SupportAgentService agents, UserService users) {
		this.agents = agents;
		this.users = users;
	}

	/** {@code ?status=SUSPENDED&q=salma&page=1&limit=20}. Newest first; CLOSED only when asked for. */
	@RequiresPermission(Permission.SUPPORT_STAFF_VIEW)
	@GetMapping
	public ApiResponse<List<SupportAgentResponse>> list(@Valid PageQuery paging,
			@RequestParam(required = false) UserStatus status, @RequestParam(required = false) String q) {
		Page<SupportAgentResponse> page = agents.adminPage(status, q,
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().filter(Objects::nonNull).toList(), PageMeta.from(page));
	}

	@RequiresPermission(Permission.SUPPORT_STAFF_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<SupportAgentResponse> get(@PathVariable String id) {
		return ApiResponse.ok(agents.view(agents.require(id)));
	}

	@RequiresPermission(Permission.SUPPORT_STAFF_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<SupportAgentResponse>> create(@Valid @RequestBody SupportAgentDtos.Create body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(agents.create(body)));
	}

	@RequiresPermission(Permission.SUPPORT_STAFF_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<SupportAgentResponse> update(@PathVariable String id,
			@Valid @RequestBody SupportAgentDtos.Update body) {
		return ApiResponse.ok(agents.update(id, body.account(), body.profile()));
	}

	@RequiresPermission(Permission.SUPPORT_STAFF_SUSPEND)
	@PostMapping("/{id}/suspend")
	public ApiResponse<SupportAgentResponse> suspend(@PathVariable String id,
			@Valid @RequestBody(required = false) SuspendRequest body) {
		SupportAgent agent = agents.require(id);
		return ApiResponse.ok(SupportAgentResponse.of(agent, users.suspend(agent.getUserId(),
				body == null ? null : body.reason())));
	}

	@RequiresPermission(Permission.SUPPORT_STAFF_SUSPEND)
	@PostMapping("/{id}/reactivate")
	public ApiResponse<SupportAgentResponse> reactivate(@PathVariable String id) {
		SupportAgent agent = agents.require(id);
		return ApiResponse.ok(SupportAgentResponse.of(agent, users.reactivate(agent.getUserId())));
	}

	/** Closes and anonymises the account, keeps the conversations it answered (D-38). */
	@RequiresPermission(Permission.SUPPORT_STAFF_CLOSE)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> close(@PathVariable String id) {
		users.closeAndAnonymise(agents.require(id).getUserId());
		return ApiResponse.message("Account closed");
	}
}
