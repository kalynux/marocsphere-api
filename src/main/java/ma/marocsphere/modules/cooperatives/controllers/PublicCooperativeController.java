package ma.marocsphere.modules.cooperatives.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.cooperatives.dto.CooperativePageDtos;
import ma.marocsphere.modules.cooperatives.dto.CooperativeSummary;
import ma.marocsphere.modules.cooperatives.services.CooperativePageService;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/public/cooperatives}: open to anyone. The search is called by sign-up, before login (inventory #49). */
@RestController
@RequestMapping("/api/public/cooperatives")
public class PublicCooperativeController {

	private final CooperativeService cooperatives;
	private final CooperativePageService pages;

	public PublicCooperativeController(CooperativeService cooperatives, CooperativePageService pages) {
		this.cooperatives = cooperatives;
		this.pages = pages;
	}

	/** Those with a page (D-211), by name: {@code ?craft=POTTERY&q=safi&page=1&limit=20}. */
	@GetMapping
	public ApiResponse<List<CooperativePageDtos.Card>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) Craft craft) {
		Page<CooperativePageDtos.Card> page = pages.publicPage(q, craft, paging.pageable(Sort.by("nameKey", "id")));
		return ApiResponse.page(page.getContent(), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<CooperativePageDtos.Page> get(@PathVariable String id) {
		return ApiResponse.ok(pages.publicView(id));
	}

	/** {@code ?q=saf}: at most 20, names starting with {@code q} first. */
	@GetMapping("/search")
	public ApiResponse<List<CooperativeSummary>> search(@RequestParam(required = false) String q) {
		return ApiResponse.ok(cooperatives.search(q).stream().map(CooperativeSummary::of).toList());
	}
}
