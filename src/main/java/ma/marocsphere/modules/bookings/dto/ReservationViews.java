package ma.marocsphere.modules.bookings.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;
import ma.marocsphere.modules.payments.models.PaymentStatus;

/**
 * A booking as each side sees it. Personal details wait for the booking to be confirmed: the
 * client sees the workshop's address and the provider's phone, the provider the client's phone, only then.
 */
public final class ReservationViews {

	private ReservationViews() {
	}

	/** The booking and how to pay for it: the client's browser pays with {@code payment.clientSecret}. */
	public record Created(ClientReservation reservation, PaymentRef payment) {
	}

	/** {@code clientSecret} only while the payment waits. */
	public record PaymentRef(String id, String provider, PaymentStatus status, String clientSecret) {
	}

	/** {@code phone} once confirmed, like the client's in {@link ClientRef} (D-90); null when they gave none. */
	public record ProviderRef(ProviderType type, String id, String name, String phone) {
	}

	/**
	 * {@code freeCancelBy}: while the booking is active, a cancel before it is refunded in full once
	 * confirmed, and nothing after it ({@code BOOKING_FREE_CANCEL_HOURS} before the start, D-44).
	 */
	public record ClientReservation(String id, String reference, OfferingType offeringType, String offeringId,
			ReservationStatus status, Instant startAt, Instant endAt, String timezone, int participants, Integer hours,
			String title, Reservation.PriceUnit unit, long unitPrice, Integer durationMinutes, long amount,
			String currency, String city, String meetingPoint, Address meetingAddress, ProviderRef provider,
			String message, Instant paymentDueBy, Instant confirmBy, String rejectionReason, String cancellationReason,
			String cancelledBy, Long refundAmount, Instant freeCancelBy, PaymentRef payment, Instant createdAt,
			Instant updatedAt) {
	}

	/** {@code id}: the client's profile, to write to them (3.7); {@code phone} once confirmed. */
	public record ClientRef(String id, String firstName, String lastName, String phone) {
	}

	public record ProviderReservation(String id, String reference, OfferingType offeringType, String offeringId,
			ReservationStatus status, Instant startAt, Instant endAt, String timezone, int participants, Integer hours,
			String title, Reservation.PriceUnit unit, long unitPrice, long amount, String currency,
			BigDecimal commissionPercent, ClientRef client, String message, Instant confirmBy, String rejectionReason,
			String cancellationReason, String cancelledBy, Long refundAmount, Instant createdAt, Instant updatedAt) {
	}

	public record Person(String profileId, String userId, String name, String email) {
	}

	public record AdminPayment(String id, String provider, String providerIntentId, PaymentStatus status, long amount,
			long amountCaptured, long amountRefunded, Instant captureBefore) {
	}

	public record AdminReservation(String id, String reference, OfferingType offeringType, String offeringId,
			ReservationStatus status, Instant startAt, Instant endAt, String timezone, int participants, Integer hours,
			Reservation.Snapshot snapshot, long amount, String currency, BigDecimal commissionPercent, Person client,
			ProviderType providerType, Person provider, String message, Instant paymentDueBy, Instant confirmBy,
			Instant captureBefore, String rejectionReason, String cancellationReason, String cancelledBy,
			Long refundAmount, AdminPayment payment, List<Reservation.StatusChange> statusHistory, Instant createdAt,
			Instant updatedAt) {
	}
}
