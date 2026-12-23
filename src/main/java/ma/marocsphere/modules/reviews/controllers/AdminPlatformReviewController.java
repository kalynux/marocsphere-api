package ma.marocsphere.modules.reviews.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.reviews.models.PlatformReview;
import ma.marocsphere.modules.reviews.services.PlatformReviewService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Moderation of the reviews of MarocSphere (3.6, inventory #142, #143, #145, #146). */
@RestController
@RequestMapping("/api/admin/platform-reviews")
@StaffOnly
public class AdminPlatformReviewController {

	private final PlatformReviewService reviews;

	public AdminPlatformReviewController(PlatformReviewService reviews) {
		this.reviews = reviews;
	}

	/** {@code status}: PENDING, APPROVED or REJECTED (all when absent). Newest first. */
	@RequiresPermission(Permission.PLATFORM_REVIEWS_MODERATE)
	@GetMapping
	public ApiResponse<List<PlatformReviewDtos.AdminView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) PlatformReview.Status status) {
		Page<PlatformReview> page = reviews.adminPage(status, paging.pageable(Sort.by(Sort.Order.desc("createdAt"))));
		return ApiResponse.page(reviews.admins(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.PLATFORM_REVIEWS_MODERATE)
	@PostMapping("/{id}/approve")
	public ApiResponse<PlatformReviewDtos.AdminView> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(reviews.admin(reviews.approve(jwt.getSubject(), id)), "Review approved");
	}

	/** {@code reason} optional; the author reads it. */
	@RequiresPermission(Permission.PLATFORM_REVIEWS_MODERATE)
	@PostMapping("/{id}/reject")
	public ApiResponse<PlatformReviewDtos.AdminView> reject(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) PlatformReviewDtos.RejectRequest body) {
		return ApiResponse.ok(reviews.admin(reviews.reject(jwt.getSubject(), id, body == null ? null : body.reason())),
				"Review rejected");
	}

	@RequiresPermission(Permission.PLATFORM_REVIEWS_MODERATE)
	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@PathVariable String id) {
		reviews.delete(id);
		return ApiResponse.message("Review deleted");
	}
}
