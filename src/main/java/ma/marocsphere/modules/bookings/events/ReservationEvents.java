package ma.marocsphere.modules.bookings.events;

import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;

/**
 * What the bookings module tells the rest of the app (3.6). Notifications listen; bookings never
 * call them.
 */
public final class ReservationEvents {

	private ReservationEvents() {
	}

	/**
	 * The booking went from {@code from} to its current status, and that is final: published
	 * after the move is saved and, when money moves with it, after the payment provider agreed.
	 */
	public record Moved(Reservation reservation, ReservationStatus from) {
	}

	/**
	 * Money went back to the client after the booking closed (an admin refund, 3.12):
	 * {@code amount} this time, {@code totalRefunded} in all.
	 */
	public record Refunded(Reservation reservation, long amount, long totalRefunded) {
	}
}
