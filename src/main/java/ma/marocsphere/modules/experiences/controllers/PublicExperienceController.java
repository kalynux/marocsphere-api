package ma.marocsphere.modules.experiences.controllers;

import java.util.List;
import java.util.Locale;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.experiences.dto.ExperienceViews;
import ma.marocsphere.modules.experiences.models.Experience;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.experiences.services.ExperienceService;
import ma.marocsphere.modules.experiences.services.ExperienceService.PublicFilter;
import ma.marocsphere.modules.experiences.services.ExperienceViewer;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The marketplace: published experiences of listed guides, without signing in (D-25). */
@RestController
public class PublicExperienceController {

	private final ExperienceService experiences;
	private final GuideService guides;
	private final ExperienceViewer viewer;

	public PublicExperienceController(ExperienceService experiences, GuideService guides, ExperienceViewer viewer) {
		this.experiences = experiences;
		this.guides = guides;
		this.viewer = viewer;
	}

	/**
	 * Inventory #60. {@code sort}: {@code newest} (default), {@code price_asc}, {@code price_desc}.
	 * With {@code q} and no {@code sort}, the best matches come first.
	 */
	@GetMapping("/api/public/experiences")
	public ApiResponse<List<ExperienceViews.ExperienceCard>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) ExperienceCategory category,
			@RequestParam(required = false) String city, @RequestParam(required = false) String language,
			@RequestParam(required = false) Long minPrice, @RequestParam(required = false) Long maxPrice,
			@RequestParam(required = false) String sort) {
		boolean byRelevance = sort == null && q != null && !q.isBlank();
		Sort order = byRelevance ? Sort.unsorted() : sortOf(sort);
		PublicFilter filter = new PublicFilter(q, category, city, language, null, minPrice, maxPrice);
		Page<Experience> page = experiences.publicPage(filter, paging.pageable(order), byRelevance);
		return ApiResponse.page(viewer.cards(page.getContent()), PageMeta.from(page));
	}

	/** The cities, languages and categories to choose from, with the number of experiences of each (P2.8). */
	@GetMapping("/api/public/experiences/filters")
	public ApiResponse<ExperienceViews.Filters> filters() {
		return ApiResponse.ok(experiences.publicFilters());
	}

	/** New (inventory #61 was dropped): the page a booking starts from (3.5). */
	@GetMapping("/api/public/experiences/{id}")
	public ApiResponse<ExperienceViews.PublicExperience> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.publicExperience(experiences.publicExperience(id)));
	}

	/** Inventory #78: a listed guide's published experiences. */
	@GetMapping("/api/public/guides/{id}/experiences")
	public ApiResponse<List<ExperienceViews.ExperienceCard>> ofGuide(@PathVariable String id, @Valid PageQuery paging,
			@RequestParam(required = false) String sort) {
		String guideId = guides.requireListed(id).getId();
		Page<Experience> page = experiences.publicPage(new PublicFilter(null, null, null, null, guideId, null, null),
				paging.pageable(sortOf(sort)), false);
		return ApiResponse.page(viewer.cards(page.getContent()), PageMeta.from(page));
	}

	static Sort sortOf(String sort) {
		String s = sort == null ? "newest" : sort.toLowerCase(Locale.ROOT);
		return switch (s) {
			case "newest" -> Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
			case "price_asc" -> Sort.by(Sort.Order.asc("pricePerPerson"), Sort.Order.desc("id"));
			case "price_desc" -> Sort.by(Sort.Order.desc("pricePerPerson"), Sort.Order.desc("id"));
			default -> throw UserService.invalidField("sort", "sort is newest, price_asc or price_desc");
		};
	}
}
