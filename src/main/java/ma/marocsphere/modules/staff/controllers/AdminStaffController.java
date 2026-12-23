package ma.marocsphere.modules.staff.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.staff.dto.StaffDtos;
import ma.marocsphere.modules.staff.services.StaffService;
import ma.marocsphere.modules.users.dto.AccountFields;
import ma.marocsphere.modules.users.dto.SuspendRequest;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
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
 * Staff accounts and their permissions (3.10, inventory #1, #4–#6; D-64, D-65). Which permission
 * each call needs depends on the target's role, so {@link StaffService} checks it.
 */
@RestController
@RequestMapping("/api/admin/staff")
@StaffOnly
public class AdminStaffController {

	private final StaffService staff;

	public AdminStaffController(StaffService staff) {
		this.staff = staff;
	}

	/** {@code ?role=ADMIN&status=&q=}. Without {@code role}: every staff role the caller may see. */
	@GetMapping
	@RequiresPermission(inService = true)
	public ApiResponse<List<StaffDtos.StaffView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) Role role, @RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q) {
		Page<User> page = staff.page(role, status, q, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().map(StaffDtos.StaffView::of).toList(), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.StaffView> get(@PathVariable String id) {
		return ApiResponse.ok(StaffDtos.StaffView.of(staff.view(id)));
	}

	@PostMapping
	@RequiresPermission(inService = true)
	public ResponseEntity<ApiResponse<StaffDtos.StaffView>> create(@Valid @RequestBody StaffDtos.Create body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(StaffDtos.StaffView.of(staff.create(body))));
	}

	/** The identity; the role is fixed at creation. */
	@PutMapping("/{id}")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.StaffView> update(@PathVariable String id, @Valid @RequestBody AccountFields body) {
		return ApiResponse.ok(StaffDtos.StaffView.of(staff.update(id, body)));
	}

	@PostMapping("/{id}/suspend")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.StaffView> suspend(@PathVariable String id,
			@Valid @RequestBody(required = false) SuspendRequest body) {
		return ApiResponse.ok(StaffDtos.StaffView.of(staff.suspend(id, body == null ? null : body.reason())));
	}

	@PostMapping("/{id}/reactivate")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.StaffView> reactivate(@PathVariable String id) {
		return ApiResponse.ok(StaffDtos.StaffView.of(staff.reactivate(id)));
	}

	/** Closes and anonymises the account (D-38); what they did stays in the audit log. */
	@DeleteMapping("/{id}")
	@RequiresPermission(inService = true)
	public ApiResponse<Void> close(@PathVariable String id) {
		staff.close(id);
		return ApiResponse.message("Account closed");
	}

	@GetMapping("/{id}/permissions")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.MatrixView> permissions(@PathVariable String id) {
		return ApiResponse.ok(staff.matrix(id));
	}

	/** The person's whole matrix: grants beyond their level's defaults, and defaults revoked. */
	@PutMapping("/{id}/permissions")
	@RequiresPermission(inService = true)
	public ApiResponse<StaffDtos.MatrixView> setPermissions(@PathVariable String id,
			@Valid @RequestBody StaffDtos.PermissionsRequest body) {
		return ApiResponse.ok(staff.setMatrix(id, body));
	}
}
