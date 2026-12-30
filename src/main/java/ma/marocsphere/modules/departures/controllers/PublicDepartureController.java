package ma.marocsphere.modules.departures.controllers;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The departures to join, for everybody (D-213). */
@RestController
@RequestMapping("/api/public/departures")
public class PublicDepartureController {

	private final DepartureService departures;
	private final DepartureViewer viewer;

	public PublicDepartureController(DepartureService departures, DepartureViewer viewer) {
		this.departures = departures;
		this.viewer = viewer;
	}

	/** The first to leave comes first. {@code from} and {@code to}: one day at least is in between. */
	@GetMapping
	public ApiResponse<List<DepartureDtos.DepartureView>> departures(@Valid PageQuery paging,
			@RequestParam(required = false) String city,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String language, @RequestParam(required = false) String guideId,
			@RequestParam(required = false) String cooperativeId) {
		Page<Departure> page = departures.page(
				new DepartureService.Filter(city, from, to, language, guideId, cooperativeId),
				paging.pageable(DepartureService.SOONEST));
		return ApiResponse.page(viewer.views(null, page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<DepartureDtos.DepartureView> departure(@PathVariable String id) {
		return ApiResponse.ok(viewer.view(null, departures.requireVisible(null, id)));
	}
}
