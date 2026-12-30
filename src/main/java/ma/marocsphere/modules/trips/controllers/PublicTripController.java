package ma.marocsphere.modules.trips.controllers;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.services.TripService;
import ma.marocsphere.modules.trips.services.TripViewer;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The travel groups to join, for everybody, without who organises them (D-212). */
@RestController
@RequestMapping("/api/public/community/trips")
public class PublicTripController {

	private final TripService trips;
	private final TripViewer viewer;

	public PublicTripController(TripService trips, TripViewer viewer) {
		this.trips = trips;
		this.viewer = viewer;
	}

	/** The first to leave comes first. {@code from} and {@code to}: one day at least of the trip is in between. */
	@GetMapping
	public ApiResponse<List<TripDtos.TripView>> trips(@Valid PageQuery paging,
			@RequestParam(required = false) String city,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String language, @RequestParam(required = false) String interestGroupId) {
		Page<TripGroup> page = trips.page(null, new TripService.Filter(city, from, to, language, interestGroupId),
				paging.pageable(TripService.SOONEST));
		return ApiResponse.page(viewer.views(null, page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<TripDtos.TripView> trip(@PathVariable String id) {
		return ApiResponse.ok(viewer.view(null, trips.requireVisible(null, id)));
	}
}
