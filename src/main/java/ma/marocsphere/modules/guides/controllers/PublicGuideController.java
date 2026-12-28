package ma.marocsphere.modules.guides.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.guides.dto.GuideDtos;
import ma.marocsphere.modules.guides.dto.GuideDtos.PublicGuideResponse;
import ma.marocsphere.modules.guides.services.GuideService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/public/guides}: the marketplace (inventory #74, #77). Only certified, available
 * guides with an enabled account. Their experiences (#78) come with 3.4, their reviews (#79) with 3.6.
 */
@RestController
@RequestMapping("/api/public/guides")
public class PublicGuideController {

	static final Sort BEST_FIRST = Sort.by(Sort.Order.desc("ratingAverage"), Sort.Order.desc("createdAt"),
			Sort.Order.desc("id"));

	private final GuideService guides;

	public PublicGuideController(GuideService guides) {
		this.guides = guides;
	}

	/** {@code ?city=Fès&language=en&page=1&limit=20}. */
	@GetMapping
	public ApiResponse<List<PublicGuideResponse>> list(@Valid PageQuery paging, @RequestParam(required = false) String city,
			@RequestParam(required = false) String language) {
		Page<PublicGuideResponse> page = guides.publicPage(city, language, paging.pageable(BEST_FIRST));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}

	/** The cities and languages to choose from, with the number of guides of each (P2.8). */
	@GetMapping("/filters")
	public ApiResponse<GuideDtos.Filters> filters() {
		return ApiResponse.ok(guides.publicFilters());
	}

	@GetMapping("/{id}")
	public ApiResponse<PublicGuideResponse> get(@PathVariable String id) {
		return ApiResponse.ok(guides.publicProfile(id));
	}
}
