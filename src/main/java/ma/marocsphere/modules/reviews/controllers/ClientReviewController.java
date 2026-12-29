package ma.marocsphere.modules.reviews.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.reviews.dto.ReviewDtos;
import ma.marocsphere.modules.reviews.models.Review;
import ma.marocsphere.modules.reviews.services.ReviewService;
import ma.marocsphere.modules.reviews.services.ReviewViewer;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

/** The client's reviews of the artisans and guides they had a completed booking with (3.6, D-56). */
@RestController
@RequestMapping("/api/client/reviews")
@PreAuthorize("hasRole('CLIENT')")
public class ClientReviewController {

	private final ReviewService reviews;
	private final ReviewViewer viewer;

	public ClientReviewController(ReviewService reviews, ReviewViewer viewer) {
		this.reviews = reviews;
		this.viewer = viewer;
	}

	/** Writes the review: 201 the first time, 200 when it replaces the client's earlier one. */
	@PostMapping
	public ResponseEntity<ApiResponse<ReviewDtos.OwnReview>> write(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ReviewDtos.WriteRequest body) {
		ReviewService.Written written = reviews.write(jwt.getSubject(), body);
		return ResponseEntity.status(written.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(ApiResponse.ok(viewer.own(written.review()), written.created() ? "Review published" : "Review updated"));
	}

	/** Newest first; with {@code targetType} and {@code targetId}, only the review of that artisan or guide. */
	@GetMapping
	public ApiResponse<List<ReviewDtos.OwnReview>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) ProviderType targetType, @RequestParam(required = false) String targetId) {
		Page<Review> page = reviews.clientPage(jwt.getSubject(), targetType, targetId,
				paging.pageable(ReviewService.sort(null)));
		return ApiResponse.page(viewer.owns(page.getContent()), PageMeta.from(page));
	}

	/** The artisans and guides the client may review and has not yet, the most recent session first. */
	@GetMapping("/to-write")
	public ApiResponse<List<ReviewDtos.ToWrite>> toWrite(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(viewer.toWrite(reviews.toWrite(jwt.getSubject())));
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		reviews.delete(jwt.getSubject(), id);
		return ApiResponse.message("Review deleted");
	}
}
