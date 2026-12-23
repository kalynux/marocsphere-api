package ma.marocsphere.modules.orders.events;

import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderStatus;

/** What the orders module tells the rest of the app (notifications, earnings, reviews). */
public final class OrderEvents {

	private OrderEvents() {
	}

	/** The order moved from {@code from} to its current status. */
	public record Moved(Order order, OrderStatus from) {
	}

	/**
	 * Part of a charged order was given back. {@code totalRefunded} counts every refund of this
	 * order so far; {@code atProvider}: made in the payment provider's dashboard;
	 * {@code cancellation}: the refund of a cancellation (whose own notice already says so).
	 */
	public record Refunded(Order order, long amount, long totalRefunded, boolean atProvider, boolean cancellation) {
	}
}
