package ma.marocsphere.modules.departures.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.models.CancelCause;
import ma.marocsphere.modules.departures.models.Departure;
import ma.marocsphere.modules.departures.models.DepartureStatus;
import ma.marocsphere.modules.departures.models.HostType;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import ma.marocsphere.modules.staff.services.StaffAccess;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff see every departure, keep those of the cooperatives, and cancel any (D-213). */
@RestController
@RequestMapping("/api/admin/departures")
@StaffOnly
public class AdminDepartureController {

	private final DepartureService departures;
	private final DepartureViewer viewer;
	private final StaffAccess staff;

	public AdminDepartureController(DepartureService departures, DepartureViewer viewer, StaffAccess staff) {
		this.departures = departures;
		this.viewer = viewer;
		this.staff = staff;
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping
	public ApiResponse<List<DepartureDtos.StaffDeparture>> departures(@Valid PageQuery paging,
			@RequestParam(required = false) String q, @RequestParam(required = false) HostType hostType,
			@RequestParam(required = false) DepartureStatus status, @RequestParam(required = false) String cooperativeId) {
		Page<Departure> page = departures.staffPage(
				new DepartureService.StaffFilter(q, hostType, status, cooperativeId),
				paging.pageable(DepartureService.SOONEST.descending()));
		return ApiResponse.page(viewer.staff(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/summary")
	public ApiResponse<DepartureDtos.StaffSummary> summary() {
		return ApiResponse.ok(departures.summary());
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<DepartureDtos.StaffDeparture> departure(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(departures.require(id)));
	}

	/** Those who left too. */
	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/{id}/seats")
	public ApiResponse<List<DepartureDtos.StaffSeat>> seats(@PathVariable String id) {
		return ApiResponse.ok(viewer.staffSeats(departures.seats(departures.require(id).getId(), true)));
	}

	/** For a cooperative whose page is on the site. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping
	public ResponseEntity<ApiResponse<DepartureDtos.StaffDeparture>> create(
			@Valid @RequestBody DepartureDtos.StaffRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.staff(departures.createForCooperative(body))));
	}

	/** A cooperative's, never a guide's: 409 DEPARTURE_GUIDE_ONLY. */
	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PutMapping("/{id}")
	public ApiResponse<DepartureDtos.StaffDeparture> update(@PathVariable String id,
			@Valid @RequestBody DepartureDtos.DepartureRequest body) {
		return ApiResponse.ok(viewer.staff(departures.update(departures.requireOfCooperative(id), body)));
	}

	@RequiresPermission(Permission.COOPERATIVES_EDIT)
	@PostMapping("/{id}/confirm")
	public ApiResponse<DepartureDtos.StaffDeparture> confirm(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(departures.confirmAsHost(departures.requireOfCooperative(id))));
	}

	/** A guide's first one, once staff read it. To refuse it, cancel it with a reason. */
	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/approve")
	public ApiResponse<DepartureDtos.StaffDeparture> approve(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(departures.approve(id)), "Departure on the site");
	}

	/** Any departure, for good. The travellers and the guide read the reason. */
	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/cancel")
	public ApiResponse<DepartureDtos.StaffDeparture> cancel(@PathVariable String id,
			@Valid @RequestBody DepartureDtos.ReasonRequest body) {
		Departure cancelled = departures.cancel(departures.require(id), CancelCause.STAFF, body.reason());
		staff.note("departure", Map.of("title", cancelled.getTitle(), "reason", body.reason().strip()));
		return ApiResponse.ok(viewer.staff(cancelled), "Departure cancelled");
	}

	/** Nobody finds or joins it while staff look at something; who is in it stays in it (D-216). */
	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/pause")
	public ApiResponse<DepartureDtos.StaffDeparture> pause(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(departures.pause(id)), "Departure off the site");
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/resume")
	public ApiResponse<DepartureDtos.StaffDeparture> resume(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(departures.resume(id)), "Departure on the site again");
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@DeleteMapping("/{id}/seats/{seatId}")
	public ApiResponse<List<DepartureDtos.StaffSeat>> remove(@PathVariable String id, @PathVariable String seatId) {
		departures.remove(id, seatId);
		return ApiResponse.ok(viewer.staffSeats(departures.seats(id, true)), "Traveller taken out");
	}
}
