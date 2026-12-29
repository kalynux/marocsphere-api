package ma.marocsphere.modules.orders.events;

import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;

/**
 * What the orders module tells the rest of the app (notifications, earnings, reviews). Told in the
 * transaction that saves the change, like {@code ReservationEvents}.
 */
public final class OrderEvents {

	private OrderEvents() {
	}

	/** The order moved from {@code from} to its current status, and that is final. */
	public record Moved(Order order, OrderStatus from) {
	}

	/**
	 * A paid order is cancelled, but the refund of {@code refund} is asked next: if the payment provider
	 * refuses it, {@link CancellationUndone} follows; otherwise {@link Moved}.
	 */
	public record Cancelling(Order order, long refund) {
	}

	/** Paid and not shipped yet, and its deadline is near (P2.6). */
	public record ShipDue(Order order) {
	}

	/** The refund was refused: the order is still to ship. */
	public record CancellationUndone(Order order) {
	}

	/**
	 * Part of a charged order was given back. {@code totalRefunded} counts every refund of this
	 * order so far; {@code atProvider}: made in the payment provider's dashboard;
	 * {@code cancellation}: the refund of a cancellation (whose own notice already says so).
	 */
	public record Refunded(Order order, long amount, long totalRefunded, boolean atProvider, boolean cancellation) {
	}
}
