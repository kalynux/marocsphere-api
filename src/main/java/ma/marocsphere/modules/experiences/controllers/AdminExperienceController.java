package ma.marocsphere.modules.experiences.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.common.HideListingRequest;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.experiences.dto.ExperienceViews;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.experiences.services.ExperienceViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Every experience, for moderation (P1.9, D-80): staff see them all, hide one with a reason, show it again. */
@RestController
@RequestMapping("/api/admin/experiences")
@StaffOnly
public class AdminExperienceController {

	private final ExperienceService experiences;
	private final ExperienceViewer viewer;
	private final StaffAccess staff;

	public AdminExperienceController(ExperienceService experiences, ExperienceViewer viewer, StaffAccess staff) {
		this.experiences = experiences;
		this.viewer = viewer;
		this.staff = staff;
	}

	/** Newest first, drafts included, deleted ones left out. {@code hidden}: both when absent. */
	@RequiresPermission(Permission.CATALOG_VIEW)
	@GetMapping
	public ApiResponse<List<ExperienceViews.StaffExperienceRow>> list(@Valid PageQuery paging,
			@RequestParam(required = false) PublicationStatus status, @RequestParam(required = false) String guideId,
			@RequestParam(required = false) ExperienceCategory category, @RequestParam(required = false) String q,
			@RequestParam(required = false) Boolean hidden) {
		Page<Experience> page = experiences.staffPage(new ExperienceService.StaffFilter(status, guideId, category, q, hidden),
				paging.pageable(Sort.by(Sort.Direction.DESC, "createdAt", "_id")));
		return ApiResponse.page(viewer.staffRows(page.getContent()), PageMeta.from(page));
	}

	/** Deleted ones too. */
	@RequiresPermission(Permission.CATALOG_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ExperienceViews.StaffExperience> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(experiences.require(id)));
	}

	@RequiresPermission(Permission.CATALOG_MODERATE)
	@PostMapping("/{id}/hide")
	public ApiResponse<ExperienceViews.StaffExperience> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody HideListingRequest body) {
		Experience experience = experiences.hide(jwt.getSubject(), id, body.reason());
		staff.note("experience", Map.of("title", experience.getTitle(), "reason", experience.getHiddenReason()));
		return ApiResponse.ok(viewer.staff(experience), "Experience hidden");
	}

	@RequiresPermission(Permission.CATALOG_MODERATE)
	@PostMapping("/{id}/unhide")
	public ApiResponse<ExperienceViews.StaffExperience> unhide(@PathVariable String id) {
		Experience experience = experiences.unhide(id);
		staff.note("experience", Map.of("title", experience.getTitle()));
		return ApiResponse.ok(viewer.staff(experience), "Experience shown again");
	}
}
