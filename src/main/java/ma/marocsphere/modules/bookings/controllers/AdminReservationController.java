package ma.marocsphere.modules.bookings.controllers;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import ma.marocsphere.core.auth.Permission;
import ma.marocsphere.core.auth.RequiresPermission;
import ma.marocsphere.core.auth.StaffOnly;
import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.core.responses.PageMeta;
import ma.marocsphere.core.responses.PageQuery;
import ma.marocsphere.modules.bookings.dto.BookingDtos;
import ma.marocsphere.modules.bookings.dto.ReservationViews;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.bookings.services.ReservationViewer;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Every booking, for the back office (3.5, inventory #129, #140, #141). Cancelling replaces the
 * legacy hard delete: the booking stays, the client is refunded in full. A closed booking can be
 * refunded in part or in full (3.12).
 */
@RestController
@RequestMapping("/api/admin/reservations")
@StaffOnly
public class AdminReservationController {

	private final ReservationService reservations;
	private final ReservationViewer viewer;

	public AdminReservationController(ReservationService reservations, ReservationViewer viewer) {
		this.reservations = reservations;
		this.viewer = viewer;
	}

	/** {@code from} / {@code to} filter on the start ({@code from} included, {@code to} not). */
	@RequiresPermission(Permission.BOOKINGS_VIEW)
	@GetMapping
	public ApiResponse<List<ReservationViews.AdminReservation>> list(@Valid PageQuery paging,
			@RequestParam(required = false) ReservationStatus status,
			@RequestParam(required = false) OfferingType offeringType,
			@RequestParam(required = false) String offeringId,
			@RequestParam(required = false) ProviderType providerType,
			@RequestParam(required = false) String providerId, @RequestParam(required = false) String clientId,
			@RequestParam(required = false) String reference, @RequestParam(required = false) Instant from,
			@RequestParam(required = false) Instant to, @RequestParam(required = false) String sort) {
		ReservationService.Filter filter = new ReservationService.Filter(status, offeringType, offeringId, providerType,
				providerId, clientId, reference, from, to);
		Page<Reservation> page = reservations.adminPage(filter, paging.pageable(ReservationSorts.of(sort)));
		return ApiResponse.page(viewer.admins(page.getContent()), PageMeta.from(page));
	}

	@RequiresPermission(Permission.BOOKINGS_VIEW)
	@GetMapping("/{id}")
	public ApiResponse<ReservationViews.AdminReservation> get(@PathVariable String id) {
		return ApiResponse.ok(viewer.admin(reservations.require(id)));
	}

	/** Any active booking; {@code reason} required. */
	@RequiresPermission(Permission.BOOKINGS_CANCEL)
	@PostMapping("/{id}/cancel")
	public ApiResponse<ReservationViews.AdminReservation> cancel(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody(required = false) BookingDtos.ReasonRequest body) {
		return ApiResponse.ok(viewer.admin(reservations.adminCancel(jwt.getSubject(), id,
				body == null ? null : body.reason())));
	}

	/**
	 * Money back on a completed, no-show or cancelled booking that was charged (3.12): at most
	 * what is left; the client is told and the provider's earning follows.
	 */
	@RequiresPermission(Permission.BOOKINGS_REFUND)
	@PostMapping("/{id}/refund")
	public ApiResponse<ReservationViews.AdminReservation> refund(@AuthenticationPrincipal Jwt jwt,
			@PathVariable String id, @Valid @RequestBody BookingDtos.RefundRequest body) {
		return ApiResponse.ok(viewer.admin(reservations.adminRefund(jwt.getSubject(), id, body.amount(), body.reason())));
	}
}
