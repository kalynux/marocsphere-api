package ma.marocsphere.modules.trips.controllers;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.staff.services.StaffAccess;
import ma.marocsphere.modules.trips.dto.TripDtos;
import ma.marocsphere.modules.trips.models.TripGroup;
import ma.marocsphere.modules.trips.models.TripStatus;
import ma.marocsphere.modules.trips.services.TripService;
import ma.marocsphere.modules.trips.services.TripViewer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Support looks after the travel groups (D-212): who is in them, what is hidden, whom to invite. The discussions stay
 * private: staff read a message only when a member reported it.
 */
@RestController
@RequestMapping("/api/admin/community/trips")
@StaffOnly
public class AdminTripController {

	private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "createdAt", "_id");

	private final TripService trips;
	private final TripViewer viewer;
	private final StaffAccess staff;

	public AdminTripController(TripService trips, TripViewer viewer, StaffAccess staff) {
		this.trips = trips;
		this.viewer = viewer;
		this.staff = staff;
	}

	/** {@code waiting=true}: those with a request of more than two days. */
	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping
	public ApiResponse<List<TripDtos.StaffTrip>> trips(@Valid PageQuery paging, @RequestParam(required = false) String q,
			@RequestParam(required = false) Boolean hidden, @RequestParam(required = false) TripStatus status,
			@RequestParam(defaultValue = "false") boolean waiting) {
		Page<TripGroup> page = trips.staffPage(new TripService.StaffFilter(q, hidden, status, waiting),
				paging.pageable(NEWEST));
		return ApiResponse.page(viewer.staff(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/summary")
	public ApiResponse<TripDtos.StaffSummary> summary() {
		return ApiResponse.ok(trips.summary());
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<TripDtos.StaffTrip> trip(@PathVariable String id) {
		return ApiResponse.ok(viewer.staff(trips.require(id)));
	}

	@RequiresPermission(Permission.COMMUNITY_VIEW)
	@GetMapping("/{id}/members")
	public ApiResponse<List<TripDtos.StaffMember>> members(@PathVariable String id) {
		return ApiResponse.ok(viewer.staffMembers(trips.staffMembers(id)));
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/hide")
	public ApiResponse<TripDtos.StaffTrip> hide(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody TripDtos.ReasonRequest body) {
		TripGroup trip = trips.hide(jwt.getSubject(), id, body.reason());
		staff.note("trip", Map.of("organiserUserId", trip.getOrganiserUserId(), "reason", trip.getHiddenReason()));
		return ApiResponse.ok(viewer.staff(trip), "Group hidden");
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/unhide")
	public ApiResponse<TripDtos.StaffTrip> unhide(@PathVariable String id) {
		TripGroup trip = trips.unhide(id);
		staff.note("trip", Map.of("organiserUserId", trip.getOrganiserUserId()));
		return ApiResponse.ok(viewer.staff(trip), "Group shown again");
	}

	/** The traveller reads it and answers: nobody is put in a group. */
	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@PostMapping("/{id}/invitations")
	public ApiResponse<List<TripDtos.StaffMember>> invite(@PathVariable String id,
			@Valid @RequestBody TripDtos.InviteRequest body) {
		trips.invite(id, body.email());
		return ApiResponse.ok(viewer.staffMembers(trips.staffMembers(id)), "Traveller invited");
	}

	@RequiresPermission(Permission.COMMUNITY_MODERATE)
	@DeleteMapping("/{id}/members/{memberId}")
	public ApiResponse<List<TripDtos.StaffMember>> remove(@PathVariable String id, @PathVariable String memberId) {
		trips.staffRemove(id, memberId);
		return ApiResponse.ok(viewer.staffMembers(trips.staffMembers(id)), "Traveller taken out");
	}
}
