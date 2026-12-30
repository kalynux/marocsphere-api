package ma.marocsphere.modules.departures.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.departures.dto.DepartureDtos;
import ma.marocsphere.modules.departures.services.DepartureService;
import ma.marocsphere.modules.departures.services.DepartureViewer;
import ma.marocsphere.modules.network.dto.NetworkDtos;
import ma.marocsphere.modules.network.services.DealService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A traveller joins a departure, or gives their places back (D-213). */
@RestController
@RequestMapping("/api/client/departures")
@PreAuthorize("hasRole('CLIENT')")
public class ClientDepartureController {

	private final DepartureService departures;
	private final DepartureViewer viewer;
	private final DealService deals;

	public ClientDepartureController(DepartureService departures, DepartureViewer viewer,
			DealService deals) {
		this.departures = departures;
		this.viewer = viewer;
		this.deals = deals;
	}

	/** Those they are in, the ended and cancelled ones too. */
	@GetMapping
	public ApiResponse<List<DepartureDtos.DepartureView>> mine(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(viewer.views(jwt.getSubject(), departures.joinedBy(jwt.getSubject())));
	}

	/** The public one, with the reader's own places. */
	@GetMapping("/{id}")
	public ApiResponse<DepartureDtos.DepartureView> departure(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.view(jwt.getSubject(), departures.requireVisible(jwt.getSubject(), id)));
	}

	/** Nothing is paid here: the price is paid to the host on the spot. */
	@PostMapping("/{id}/seat")
	public ApiResponse<DepartureDtos.DepartureView> join(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody DepartureDtos.JoinRequest body) {
		departures.join(jwt.getSubject(), id, body);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), departures.require(id)));
	}

	/** Asked three days before: yes. To say no, give the places back. */
	@PostMapping("/{id}/seat/coming")
	public ApiResponse<DepartureDtos.DepartureView> coming(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		departures.stillComes(jwt.getSubject(), id);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), departures.require(id)));
	}

	/** After the outing, once. */
	@PostMapping("/{id}/review")
	public ApiResponse<DepartureDtos.DepartureView> review(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody DepartureDtos.ReviewRequest body) {
		departures.review(jwt.getSubject(), id, body);
		return ApiResponse.ok(viewer.view(jwt.getSubject(), departures.require(id)));
	}

	/** What the agency wrote that they paid (D-216). */
	@GetMapping("/{id}/receipt")
	public ApiResponse<NetworkDtos.ReceiptView> receipt(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(deals.receiptOf(jwt.getSubject(), departures.require(id)));
	}

	@DeleteMapping("/{id}/seat")
	public ApiResponse<Void> leave(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		departures.leave(jwt.getSubject(), id);
		return ApiResponse.message("You are not in this departure");
	}
}
