package ma.marocsphere.modules.bookings.events;

import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.ReservationStatus;

/**
 * What the bookings module tells the rest of the app (3.6). Notifications listen; bookings never
 * call them.
 *
 * <p>Told in the transaction that saves the change (P1.2): what must be saved with it listens
 * {@code BEFORE_COMMIT} (the mails), everything else {@code AFTER_COMMIT} with
 * {@code fallbackExecution}.
 */
public final class ReservationEvents {

	private ReservationEvents() {
	}

	/**
	 * The booking went from {@code from} to its current status, and that is final: published
	 * after the move is saved and, when money moves with it, after the payment provider agreed
	 * (then outside any transaction: {@link Moving} was told in it).
	 */
	public record Moved(Reservation reservation, ReservationStatus from) {
	}

	/**
	 * The same move, saved but not final: the payment provider is asked next. If it refuses,
	 * {@link MoveUndone} follows; otherwise {@link Moved}.
	 */
	public record Moving(Reservation reservation, ReservationStatus from) {
	}

	/** The payment provider refused: the booking is back where it was and never went to {@code to}. */
	public record MoveUndone(Reservation reservation, ReservationStatus to) {
	}

	/** The provider has not answered yet, and the booking expires soon (P2.6). */
	public record AnswerDue(Reservation reservation) {
	}

	/** The confirmed session is tomorrow (P2.6). */
	public record SessionSoon(Reservation reservation) {
	}

	/**
	 * Money went back to the client after the booking closed (an admin refund, 3.12):
	 * {@code amount} this time, {@code totalRefunded} in all.
	 */
	public record Refunded(Reservation reservation, long amount, long totalRefunded) {
	}
}
