package ma.marocsphere.modules.reviews.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.reviews.dto.PlatformReviewDtos;
import ma.marocsphere.modules.reviews.models.PlatformReview;
import ma.marocsphere.modules.reviews.services.PlatformReviewService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The approved reviews of MarocSphere, newest first, without signing in (3.6). */
@RestController
public class PublicPlatformReviewController {

	private final PlatformReviewService reviews;

	public PublicPlatformReviewController(PlatformReviewService reviews) {
		this.reviews = reviews;
	}

	@GetMapping("/api/public/platform-reviews")
	public ApiResponse<List<PlatformReviewDtos.PublicView>> list(@Valid PageQuery paging) {
		Page<PlatformReview> page = reviews.approved(paging.pageable(Sort.by(Sort.Order.desc("createdAt"))));
		return ApiResponse.page(reviews.publics(page.getContent()), PageMeta.from(page));
	}
}
