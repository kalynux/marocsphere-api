package ma.marocsphere.modules.bookings.controllers;

import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.dto.ReservationViews;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.BookingService;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.bookings.services.ReservationViewer;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

/** The client's bookings (3.5, inventory #125, #127, #128). */
@RestController
@RequestMapping("/api/client/reservations")
@PreAuthorize("hasRole('CLIENT')")
public class ClientReservationController {

	private final BookingService bookings;
	private final ReservationService reservations;
	private final ReservationViewer viewer;

	public ClientReservationController(BookingService bookings, ReservationService reservations,
			ReservationViewer viewer) {
		this.bookings = bookings;
		this.reservations = reservations;
		this.viewer = viewer;
	}

	/** Holds the time while the client pays with {@code payment.clientSecret}. */
	@PostMapping
	public ResponseEntity<ApiResponse<ReservationViews.Created>> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody BookingDtos.BookingRequest body) {
		BookingService.Created created = bookings.create(jwt.getSubject(), body);
		return ResponseEntity.status(HttpStatus.CREATED)
			.body(ApiResponse.ok(viewer.created(created.reservation(), created.payment())));
	}

	/** {@code sort}: {@code newest} (default), {@code start_asc} or {@code start_desc}. */
	@GetMapping
	public ApiResponse<List<ReservationViews.ClientReservation>> list(@AuthenticationPrincipal Jwt jwt,
			@Valid PageQuery paging, @RequestParam(required = false) ReservationStatus status,
			@RequestParam(required = false) OfferingType offeringType,
			@RequestParam(required = false) String sort) {
		ReservationService.Filter filter = new ReservationService.Filter(status, offeringType, null, null, null, null,
				null, null, null);
		Page<Reservation> page = reservations.clientPage(jwt.getSubject(), filter, paging.pageable(ReservationSorts.of(sort)));
		return ApiResponse.page(viewer.clients(page.getContent()), PageMeta.from(page));
	}

	@GetMapping("/{id}")
	public ApiResponse<ReservationViews.ClientReservation> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
		return ApiResponse.ok(viewer.client(reservations.clientReservation(jwt.getSubject(), id)));
	}

	@PostMapping("/{id}/cancel")
	public ApiResponse<ReservationViews.ClientReservation> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
			@Valid @RequestBody(required = false) BookingDtos.ReasonRequest body) {
		return ApiResponse.ok(viewer.client(reservations.clientCancel(jwt.getSubject(), id,
				body == null ? null : body.reason())));
	}
}
