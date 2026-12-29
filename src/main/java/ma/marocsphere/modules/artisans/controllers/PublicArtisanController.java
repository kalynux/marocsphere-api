package ma.marocsphere.modules.artisans.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.artisans.dto.ArtisanFilters;
import ma.marocsphere.modules.artisans.dto.PublicArtisanResponse;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/public/artisans}: the marketplace (inventory #19, #20). Suspended and closed accounts are hidden. */
@RestController
@RequestMapping("/api/public/artisans")
public class PublicArtisanController {

	static final Sort BEST_FIRST = Sort.by(Sort.Order.desc("ratingAverage"), Sort.Order.desc("createdAt"),
			Sort.Order.desc("id"));

	private final ArtisanService artisans;

	public PublicArtisanController(ArtisanService artisans) {
		this.artisans = artisans;
	}

	/** {@code ?city=Safi&craftCategory=POTTERY&cooperativeId=…&page=1&limit=20}. */
	@GetMapping
	public ApiResponse<List<PublicArtisanResponse>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String city, @RequestParam(required = false) Craft craftCategory,
			@RequestParam(required = false) String cooperativeId) {
		Page<PublicArtisanResponse> page = artisans.publicPage(city, craftCategory, cooperativeId,
				paging.pageable(BEST_FIRST));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}

	/** The cities, crafts and cooperatives to choose from, with the number of artisans of each (P2.8). */
	@GetMapping("/filters")
	public ApiResponse<ArtisanFilters> filters() {
		return ApiResponse.ok(artisans.publicFilters());
	}

	@GetMapping("/{id}")
	public ApiResponse<PublicArtisanResponse> get(@PathVariable String id) {
		return ApiResponse.ok(artisans.publicProfile(id));
	}
}
