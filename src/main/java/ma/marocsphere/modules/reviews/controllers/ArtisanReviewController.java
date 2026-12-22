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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in artisan's visible reviews (3.6). Their average is on their profile. */
@RestController
@RequestMapping("/api/artisan/reviews")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanReviewController {

	private final ReviewService reviews;
	private final ReviewViewer viewer;

	public ArtisanReviewController(ReviewService reviews, ReviewViewer viewer) {
		this.reviews = reviews;
		this.viewer = viewer;
	}

	/** {@code sort}: {@code newest} (default), {@code rating_desc} or {@code rating_asc}. */
	@GetMapping
	public ApiResponse<List<ReviewDtos.PublicReview>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging,
			@RequestParam(required = false) String sort) {
		Page<Review> page = reviews.providerPage(ProviderType.ARTISAN, jwt.getSubject(),
				paging.pageable(ReviewService.sort(sort)));
		return ApiResponse.page(viewer.publics(page.getContent()), PageMeta.from(page));
	}
}
