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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The visible reviews of an artisan or a guide on the marketplace, without signing in (3.6,
 * inventory #27, #28). 404 when the artisan is suspended or the guide is not listed.
 */
@RestController
public class PublicReviewController {

	private final ReviewService reviews;
	private final ReviewViewer viewer;

	public PublicReviewController(ReviewService reviews, ReviewViewer viewer) {
		this.reviews = reviews;
		this.viewer = viewer;
	}

	/** {@code sort}: {@code newest} (default), {@code rating_desc} or {@code rating_asc}. */
	@GetMapping("/api/public/artisans/{id}/reviews")
	public ApiResponse<List<ReviewDtos.PublicReview>> artisan(@PathVariable String id, @Valid PageQuery paging,
			@RequestParam(required = false) String sort) {
		return list(ProviderType.ARTISAN, id, paging, sort);
	}

	@GetMapping("/api/public/guides/{id}/reviews")
	public ApiResponse<List<ReviewDtos.PublicReview>> guide(@PathVariable String id, @Valid PageQuery paging,
			@RequestParam(required = false) String sort) {
		return list(ProviderType.GUIDE, id, paging, sort);
	}

	private ApiResponse<List<ReviewDtos.PublicReview>> list(ProviderType type, String id, PageQuery paging,
			String sort) {
		Page<Review> page = reviews.publicPage(type, id, paging.pageable(ReviewService.sort(sort)));
		return ApiResponse.page(viewer.publics(page.getContent()), PageMeta.from(page));
	}
}
