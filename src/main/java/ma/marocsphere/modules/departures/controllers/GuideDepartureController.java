package ma.marocsphere.modules.departures.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.CancelCause;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A certified guide's own departures (D-213). */
@RestController
@RequestMapping("/api/guide/departures")
@PreAuthorize("hasRole('GUIDE')")
public class GuideDepartureController {

	private final DepartureService departures;
	private final DepartureViewer viewer;

	public GuideDepartureController(DepartureService departures, DepartureViewer viewer) {
		this.departures = departures;
		this.viewer = viewer;
	}

	/** The last to leave comes first. */
	@GetMapping
	public ApiResponse<List<DepartureDtos.DepartureView>> list(@AuthenticationPrincipal Jwt jwt, @Valid PageQuery paging) {
		Page<Departure> page = departures.ofGuide(jwt.getSubject(),
				paging.pageable(DepartureService.SOONEST.descending()));
		return ApiResponse.page(viewer.views(null, page.getContent()), PageMeta.from(page));
	}

	/** On the site at once, except the first one, which staff read before. 409 DEPARTURE_HOST_NOT_LISTED unless the guide is certified and available. */
	@PostMapping
	public ResponseEntity<ApiResponse<DepartureDtos.DepartureView>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody DepartureDtos.DepartureRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.view(null, departures.createAsGuide(jwt.getSubject(), body))));
	}

	@GetMapping("/{id}")
	public ApiResponse<DepartureDtos.DepartureView> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(null, departures.requireOwn(jwt.getSubject(), id)));
	}

	/** Once someone is in, the dates, the city, the price and the minimum stay as they are: 409 DEPARTURE_LOCKED. */
	@PutMapping("/{id}")
	public ApiResponse<DepartureDtos.DepartureView> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody DepartureDtos.DepartureRequest body) {
		return ApiResponse
			.ok(viewer.view(null, departures.update(departures.requireOwn(jwt.getSubject(), id), body)));
	}

	/** Who comes: their name, how many they are, what they wrote. */
	@GetMapping("/{id}/seats")
	public ApiResponse<List<DepartureDtos.SeatView>> seats(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.seats(departures.seats(departures.requireOwn(jwt.getSubject(), id).getId(), false)));
	}

	/** Leaves even with fewer people than the minimum. */
	@PostMapping("/{id}/confirm")
	public ApiResponse<DepartureDtos.DepartureView> confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse
			.ok(viewer.view(null, departures.confirmAsHost(departures.requireOwn(jwt.getSubject(), id))));
	}

	/** For good. The travellers read the reason. */
	@PostMapping("/{id}/cancel")
	public ApiResponse<DepartureDtos.DepartureView> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody DepartureDtos.ReasonRequest body) {
		return ApiResponse.ok(viewer.view(null,
				departures.cancel(departures.requireOwn(jwt.getSubject(), id), CancelCause.HOST, body.reason())));
	}
}
