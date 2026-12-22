package ma.marocsphere.modules.bookings.controllers;

import java.util.List;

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

/**
 * What the artisan's and the guide's booking routes share (3.5, inventory #132, #134, #135):
 * both controllers are this, for their own provider type.
 */
class ProviderReservations {

	private final ProviderType type;
	private final ReservationService reservations;
	private final ReservationViewer viewer;

	ProviderReservations(ProviderType type, ReservationService reservations, ReservationViewer viewer) {
		this.type = type;
		this.reservations = reservations;
		this.viewer = viewer;
	}

	ApiResponse<List<ReservationViews.ProviderReservation>> list(String userId, PageQuery paging,
			ReservationStatus status, OfferingType offeringType, String offeringId, String sort) {
		ReservationService.Filter filter = new ReservationService.Filter(status, offeringType, offeringId, null, null,
				null, null, null, null);
		Page<Reservation> page = reservations.providerPage(type, userId, filter, paging.pageable(ReservationSorts.of(sort)));
		return ApiResponse.page(viewer.providers(page.getContent()), PageMeta.from(page));
	}

	ApiResponse<ReservationViews.ProviderReservation> get(String userId, String id) {
		return view(reservations.providerReservation(type, userId, id));
	}

	ApiResponse<ReservationViews.ProviderReservation> accept(String userId, String id) {
		return view(reservations.accept(type, userId, id));
	}

	ApiResponse<ReservationViews.ProviderReservation> reject(String userId, String id, BookingDtos.ReasonRequest body) {
		return view(reservations.reject(type, userId, id, body == null ? null : body.reason()));
	}

	ApiResponse<ReservationViews.ProviderReservation> cancel(String userId, String id, BookingDtos.ReasonRequest body) {
		return view(reservations.providerCancel(type, userId, id, body == null ? null : body.reason()));
	}

	ApiResponse<ReservationViews.ProviderReservation> complete(String userId, String id) {
		return view(reservations.complete(type, userId, id));
	}

	ApiResponse<ReservationViews.ProviderReservation> noShow(String userId, String id) {
		return view(reservations.noShow(type, userId, id));
	}

	private ApiResponse<ReservationViews.ProviderReservation> view(Reservation r) {
		return ApiResponse.ok(viewer.provider(r));
	}
}
