package ma.marocsphere.modules.bookings.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.dto.ReservationViews;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.bookings.services.ReservationViewer;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Bookings of the artisan's offerings: answer them, cancel, close them after the session (3.5). */
@RestController
@RequestMapping("/api/artisan/reservations")
@PreAuthorize("hasRole('ARTISAN')")
public class ArtisanReservationController {

	private final ProviderReservations routes;

	public ArtisanReservationController(ReservationService reservations, ReservationViewer viewer) {
		this.routes = new ProviderReservations(ProviderType.ARTISAN, reservations, viewer);
	}

	/** {@code sort}: {@code newest} (default), {@code start_asc} or {@code start_desc}. */
	@GetMapping
	public ApiResponse<List<ReservationViews.ProviderReservation>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging, @RequestParam(required = false) ReservationStatus status,
			@RequestParam(required = false) OfferingType offeringType,
			@RequestParam(required = false) String offeringId, @RequestParam(required = false) String sort) {
		return routes.list(jwt.getSubject(), paging, status, offeringType, offeringId, sort);
	}

	@GetMapping("/{id}")
	public ApiResponse<ReservationViews.ProviderReservation> get(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return routes.get(jwt.getSubject(), id);
	}

	/** The client's card is charged. */
	@PostMapping("/{id}/accept")
	public ApiResponse<ReservationViews.ProviderReservation> accept(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return routes.accept(jwt.getSubject(), id);
	}

	/** {@code reason} required: the client reads it. */
	@PostMapping("/{id}/reject")
	public ApiResponse<ReservationViews.ProviderReservation> reject(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody(required = false) BookingDtos.ReasonRequest body) {
		return routes.reject(jwt.getSubject(), id, body);
	}

	/** A confirmed booking: the client is refunded in full. {@code reason} required. */
	@PostMapping("/{id}/cancel")
	public ApiResponse<ReservationViews.ProviderReservation> cancel(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody(required = false) BookingDtos.ReasonRequest body) {
		return routes.cancel(jwt.getSubject(), id, body);
	}

	@PostMapping("/{id}/complete")
	public ApiResponse<ReservationViews.ProviderReservation> complete(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return routes.complete(jwt.getSubject(), id);
	}

	@PostMapping("/{id}/no-show")
	public ApiResponse<ReservationViews.ProviderReservation> noShow(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id) {
		return routes.noShow(jwt.getSubject(), id);
	}
}
