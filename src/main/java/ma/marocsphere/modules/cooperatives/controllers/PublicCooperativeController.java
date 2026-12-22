package ma.marocsphere.modules.cooperatives.controllers;

import java.util.List;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.cooperatives.dto.CooperativeSummary;
import ma.marocsphere.modules.cooperatives.services.CooperativeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/public/cooperatives}: open to anyone, because sign-up calls it before login (inventory #49). */
@RestController
@RequestMapping("/api/public/cooperatives")
public class PublicCooperativeController {

	private final CooperativeService cooperatives;

	public PublicCooperativeController(CooperativeService cooperatives) {
		this.cooperatives = cooperatives;
	}

	/** {@code ?q=saf}: at most 20, names starting with {@code q} first. */
	@GetMapping("/search")
	public ApiResponse<List<CooperativeSummary>> search(@RequestParam(required = false) String q) {
		return ApiResponse.ok(cooperatives.search(q).stream().map(CooperativeSummary::of).toList());
	}
}
