package ma.marocsphere.modules.guides.controllers;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.guides.dto.GuideDtos.GuideResponse;
import ma.marocsphere.modules.guides.dto.GuideDtos;
import ma.marocsphere.modules.guides.models.CertificationStatus;
import ma.marocsphere.modules.guides.models.Guide;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.staff.services.StaffAccess;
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
 * {@code /api/admin/guides} (inventory #74, #75, #80, #81). Each route's permission:
 * docs/ADMIN-PERMISSIONS.md. Changing the certification also needs GUIDES_CERTIFY.
 */
@RestController
@RequestMapping("/api/admin/guides")
@StaffOnly
public class AdminGuideController {

	private final GuideService guides;
	private final UserService users;
	private final StaffAccess access;

	public AdminGuideController(GuideService guides, UserService users, StaffAccess access) {
		this.guides = guides;
		this.users = users;
		this.access = access;
	}

	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping
	public ApiResponse<List<GuideResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) String q) {
		Page<GuideResponse> page = guides.adminPage(status, q, paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt")));
		return ApiResponse.page(page.getContent().stream().filter(Objects::nonNull).toList(), PageMeta.from(page));
	}

	/** One account, for a page that is opened by its address or reloaded. Closed ones too. */
	@RequiresPermission(Permission.ACCOUNTS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<GuideResponse> get(@PathVariable String id) {
		return ApiResponse.ok(guides.view(guides.require(id)));
	}

	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<GuideResponse>> create(@Valid @RequestBody GuideDtos.Create body) {
		if ((body.certificationStatus() != null && body.certificationStatus() != CertificationStatus.PENDING)
				|| body.certificationScore() != null) {
			access.require(Permission.GUIDES_CERTIFY);
		}
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(guides.adminCreate(body)));
	}

	/**
	 * Includes the certification: CERTIFIED lets the guide become available. Changing it needs
	 * GUIDES_CERTIFY as well (D-65).
	 */
	@RequiresPermission(Permission.ACCOUNTS_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<GuideResponse> update(@PathVariable String id, @Valid @RequestBody GuideDtos.Update body) {
		Guide current = guides.require(id);
		if (current.getCertificationStatus() != body.certificationStatus()
				|| !Objects.equals(current.getCertificationScore(), body.certificationScore())) {
			access.require(Permission.GUIDES_CERTIFY);
		}
		return ApiResponse.ok(guides.adminUpdate(id, body));
	}

	@RequiresPermission(Permission.ACCOUNTS_SUSPEND)
	@PostMapping("/{id}/suspend")
	public ApiResponse<GuideResponse> suspend(@PathVariable String id, @Valid @RequestBody(required = false) SuspendRequest body) {
		users.suspend(guides.require(id).getUserId(), body == null ? null : body.reason());
		return ApiResponse.ok(guides.view(guides.require(id)));
	}

	@RequiresPermission(Permission.ACCOUNTS_SUSPEND)
	@PostMapping("/{id}/reactivate")
	public ApiResponse<GuideResponse> reactivate(@PathVariable String id) {
		users.reactivate(guides.require(id).getUserId());
		return ApiResponse.ok(guides.view(guides.require(id)));
	}

	/** Closes and anonymises the account, keeps its records (D-38). */
	@RequiresPermission(Permission.ACCOUNTS_CLOSE)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> close(@PathVariable String id) {
		users.closeAndAnonymise(guides.require(id).getUserId());
		return ApiResponse.message("Account closed");
	}
}
