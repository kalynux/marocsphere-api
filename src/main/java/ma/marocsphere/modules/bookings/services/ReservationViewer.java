package ma.marocsphere.modules.bookings.services;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import ma.marocsphere.config.BookingProperties;
import ma.marocsphere.modules.bookings.dto.ReservationViews;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Builds the booking views; a list costs one lookup of accounts and one of payments. */
@Component
public class ReservationViewer {

	private static final List<ReservationStatus> CONFIRMED_OR_AFTER = List.of(ReservationStatus.CONFIRMED,
			ReservationStatus.COMPLETED, ReservationStatus.NO_SHOW);

	private final UserService users;
	private final PaymentService payments;

	private final BookingProperties properties;

	public ReservationViewer(UserService users, PaymentService payments, BookingProperties properties) {
		this.users = users;
		this.payments = payments;
		this.properties = properties;
	}

	// ── The client ───────────────────────────────────────────────────────────

	public ReservationViews.Created created(Reservation r, Payment p) {
		return new ReservationViews.Created(client(r, p, users.findByIds(List.of(r.getProviderUserId()))), paymentRef(r, p));
	}

	public ReservationViews.ClientReservation client(Reservation r) {
		return clients(List.of(r)).getFirst();
	}

	public List<ReservationViews.ClientReservation> clients(List<Reservation> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Reservation::getProviderUserId).toList());
		Map<String, Payment> paid = payments.findByIds(list.stream().map(Reservation::getPaymentId).toList());
		return list.stream().map(r -> client(r, paid.get(r.getPaymentId()), people)).toList();
	}

	private ReservationViews.ClientReservation client(Reservation r, Payment p, Map<String, User> people) {
		Reservation.Snapshot s = r.getSnapshot();
		boolean confirmed = CONFIRMED_OR_AFTER.contains(r.getStatus());
		User provider = people.get(r.getProviderUserId());
		return new ReservationViews.ClientReservation(r.getId(), r.getReference(), r.getOfferingType(), r.getOfferingId(),
				r.getStatus(), r.getStartAt(), r.getEndAt(), r.getTimezone(), r.getParticipants(), r.getHours(), s.title(),
				s.unit(), s.unitPrice(), s.durationMinutes(), r.getAmount(), r.getCurrency(), s.city(), s.meetingPoint(),
				confirmed ? s.meetingAddress() : null,
				new ReservationViews.ProviderRef(r.getProviderType(), r.getProviderId(), name(provider),
						confirmed && provider != null ? provider.getPhone() : null),
				r.getClientMessage(), r.getPaymentDueBy(), r.getConfirmBy(), r.getRejectionReason(),
				r.getCancellationReason(), r.getCancelledBy(), r.getRefundAmount(), freeCancelBy(r), paymentRef(r, p),
				r.getCreatedAt(), r.getUpdatedAt());
	}

	private Instant freeCancelBy(Reservation r) {
		if (!r.getStatus().isActive()) {
			return null;
		}
		return r.getStartAt().minus(Duration.ofHours(properties.freeCancelHours()));
	}

	private static ReservationViews.PaymentRef paymentRef(Reservation r, Payment p) {
		if (p == null) {
			return null;
		}
		boolean waiting = r.getStatus() == ReservationStatus.PENDING_PAYMENT
				&& p.getStatus() == PaymentStatus.REQUIRES_PAYMENT;
		return new ReservationViews.PaymentRef(p.getId(), p.getProvider(), p.getStatus(),
				waiting ? p.getClientSecret() : null);
	}

	// ── The provider ─────────────────────────────────────────────────────────

	public ReservationViews.ProviderReservation provider(Reservation r) {
		return providers(List.of(r)).getFirst();
	}

	public List<ReservationViews.ProviderReservation> providers(List<Reservation> list) {
		Map<String, User> people = users.findByIds(list.stream().map(Reservation::getClientUserId).toList());
		return list.stream().map(r -> {
			Reservation.Snapshot s = r.getSnapshot();
			User c = people.get(r.getClientUserId());
			boolean confirmed = CONFIRMED_OR_AFTER.contains(r.getStatus());
			ReservationViews.ClientRef client = c == null ? null
					: new ReservationViews.ClientRef(r.getClientId(), c.getFirstName(), c.getLastName(),
							confirmed ? c.getPhone() : null);
			return new ReservationViews.ProviderReservation(r.getId(), r.getReference(), r.getOfferingType(),
					r.getOfferingId(), r.getStatus(), r.getStartAt(), r.getEndAt(), r.getTimezone(), r.getParticipants(),
					r.getHours(), s.title(), s.unit(), s.unitPrice(), r.getAmount(), r.getCurrency(),
					r.getCommissionPercent(), client, r.getClientMessage(), r.getConfirmBy(), r.getRejectionReason(),
					r.getCancellationReason(), r.getCancelledBy(), r.getRefundAmount(), r.getCreatedAt(), r.getUpdatedAt());
		}).toList();
	}

	// ── Admin ────────────────────────────────────────────────────────────────

	public ReservationViews.AdminReservation admin(Reservation r) {
		return admins(List.of(r)).getFirst();
	}

	public List<ReservationViews.AdminReservation> admins(List<Reservation> list) {
		Map<String, User> people = users.findByIds(
				list.stream().flatMap(r -> Stream.of(r.getClientUserId(), r.getProviderUserId())).toList());
		Map<String, Payment> paid = payments.findByIds(list.stream().map(Reservation::getPaymentId).toList());
		return list.stream().map(r -> {
			Payment p = paid.get(r.getPaymentId());
			ReservationViews.AdminPayment payment = p == null ? null
					: new ReservationViews.AdminPayment(p.getId(), p.getProvider(), p.getProviderIntentId(), p.getStatus(),
							p.getAmount(), p.getAmountCaptured(), p.getAmountRefunded(), p.getCaptureBefore());
			return new ReservationViews.AdminReservation(r.getId(), r.getReference(), r.getOfferingType(),
					r.getOfferingId(), r.getStatus(), r.getStartAt(), r.getEndAt(), r.getTimezone(), r.getParticipants(),
					r.getHours(), r.getSnapshot(), r.getAmount(), r.getCurrency(), r.getCommissionPercent(),
					person(r.getClientId(), r.getClientUserId(), people), r.getProviderType(),
					person(r.getProviderId(), r.getProviderUserId(), people), r.getClientMessage(), r.getPaymentDueBy(),
					r.getConfirmBy(), r.getCaptureBefore(), r.getRejectionReason(), r.getCancellationReason(),
					r.getCancelledBy(), r.getRefundAmount(), payment, r.getStatusHistory(), r.getCreatedAt(),
					r.getUpdatedAt());
		}).toList();
	}

	private static ReservationViews.Person person(String profileId, String userId, Map<String, User> people) {
		User u = people.get(userId);
		return new ReservationViews.Person(profileId, userId, name(u), u == null ? null : u.getEmail());
	}

	private static String name(User u) {
		if (u == null) {
			return null;
		}
		String last = u.getLastName() == null ? "" : " " + u.getLastName();
		return (u.getFirstName() == null ? "" : u.getFirstName()) + last;
	}
}
