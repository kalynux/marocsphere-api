package ma.marocsphere.modules.reviews.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.reviews.dto.ReviewDtos;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.reviews.services.ReviewService;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every review, for moderation (3.6). Hiding replaces the legacy delete: the review stays, stops
 * showing and stops counting; its author sees why.
 */
@RestController
@RequestMapping("/api/admin/reviews")
@StaffOnly
public class AdminReviewController {

	private final ReviewService reviews;
	private final ReviewViewer viewer;

	public AdminReviewController(ReviewService reviews, ReviewViewer viewer) {
		this.reviews = reviews;
		this.viewer = viewer;
	}

	/** {@code hidden}: true or false (both when absent). {@code sort} as on the public list. */
	@RequiresPermission(Permission.REVIEWS_VIEW)
	@GetMapping
	public ApiResponse<List<ReviewDtos.AdminReview>> list(@Valid PageQuery paging,
			@RequestParam(required = false) ProviderType targetType, @RequestParam(required = false) String targetId,
			@RequestParam(required = false) String clientId, @RequestParam(required = false) Boolean hidden,
			@RequestParam(required = false) Integer rating, @RequestParam(required = false) String sort) {
		ReviewService.Filter filter = new ReviewService.Filter(targetType, targetId, clientId, hidden, rating);
		Page<Review> page = reviews.adminPage(filter, paging.pageable(ReviewService.sort(sort)));
		return ApiResponse.page(viewer.admins(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.REVIEWS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ReviewDtos.AdminReview> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.admin(reviews.require(id)));
	}

	/** {@code reason} required: the author reads it. */
	@RequiresPermission(Permission.REVIEWS_MODERATE)
	@PostMapping("/{id}/hide")
	public ApiResponse<ReviewDtos.AdminReview> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) ReviewDtos.HideRequest body) {
		return ApiResponse.ok(viewer.admin(reviews.hide(jwt.getSubject(), id, body == null ? null : body.reason())),
				"Review hidden");
	}

	@RequiresPermission(Permission.REVIEWS_MODERATE)
	@PostMapping("/{id}/unhide")
	public ApiResponse<ReviewDtos.AdminReview> unhide(@PathVariable String id) {
		return ApiResponse.ok(viewer.admin(reviews.unhide(id)), "Review shown again");
	}
}
