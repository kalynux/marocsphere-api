package ma.marocsphere.modules.landmarks.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.landmarks.dto.LandmarkDtos;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.models.LandmarkCategory;
import ma.marocsphere.modules.landmarks.services.LandmarkService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Landmarks for everyone, without signing in (D-25, inventory #101). */
@RestController
@RequestMapping("/api/public/landmarks")
public class PublicLandmarkController {

	private final LandmarkService landmarks;

	public PublicLandmarkController(LandmarkService landmarks) {
		this.landmarks = landmarks;
	}

	/** {@code sort}: {@code name} (default) or {@code newest}; with {@code q} and no sort, the best matches first. */
	@GetMapping
	public ApiResponse<List<LandmarkDtos.LandmarkView>> list(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) LandmarkCategory category,
			@RequestParam(required = false) String zone, @RequestParam(required = false) Boolean unesco,
			@RequestParam(required = false) String near, @RequestParam(required = false) Double radiusKm,
			@RequestParam(required = false) String sort) {
		boolean byRelevance = LandmarkParams.byRelevance(q, sort);
		Page<Landmark> page = landmarks.page(LandmarkParams.filter(q, category, zone, unesco, near, radiusKm),
				paging.pageable(byRelevance ? Sort.unsorted() : LandmarkParams.sortOf(sort)), byRelevance);
		return ApiResponse.page(page.getContent().stream().map(LandmarkDtos.LandmarkView::of).toList(),
				PageMeta.from(page));
	}

	/** Every match as a marker, unpaged (at most 2000): the client map. */
	@GetMapping("/map")
	public ApiResponse<List<LandmarkDtos.Pin>> map(@RequestParam(required = false) String q,
			@RequestParam(required = false) LandmarkCategory category, @RequestParam(required = false) String zone,
			@RequestParam(required = false) Boolean unesco, @RequestParam(required = false) String near,
			@RequestParam(required = false) Double radiusKm) {
		return ApiResponse.ok(landmarks.pins(LandmarkParams.filter(q, category, zone, unesco, near, radiusKm))
			.stream().map(LandmarkDtos.Pin::of).toList());
	}

	/** The zone filter's choices. */
	@GetMapping("/zones")
	public ApiResponse<List<LandmarkDtos.ZoneCount>> zones() {
		return ApiResponse.ok(landmarks.zones());
	}

	/** New (inventory #102 was dropped): an itinerary stop and the map's detail open it. */
	@GetMapping("/{id}")
	public ApiResponse<LandmarkDtos.LandmarkView> get(@PathVariable String id) {
		return ApiResponse.ok(LandmarkDtos.LandmarkView.of(landmarks.require(id)));
	}
}
