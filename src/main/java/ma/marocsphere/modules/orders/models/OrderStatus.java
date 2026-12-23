package ma.marocsphere.modules.orders.models;

/**
 * Where an order stands (3.13, ADR-002 D-4, D-43, D-44):
 * <ul>
 *   <li>{@code AWAITING_PAYMENT}: checked out, the stock is taken, the client has
 *       {@code CHECKOUT_EXPIRY_MINUTES} to pay;</li>
 *   <li>{@code TO_SHIP}: paid; the artisan has {@code ORDER_SHIP_DAYS} to ship (no acceptance
 *       step, D-43);</li>
 *   <li>{@code SHIPPED}: the parcel is with the carrier;</li>
 *   <li>{@code DELIVERED}: the carrier delivered it (final; the artisan earns it);</li>
 *   <li>{@code DELIVERY_FAILED}: the carrier reports a problem; it may still be delivered or come
 *       back;</li>
 *   <li>{@code RETURNED}: back with the artisan (final; the team decides the refund);</li>
 *   <li>{@code CANCELLED}: not paid in time, the payment failed, or cancelled before shipping
 *       (final; everything paid is refunded).</li>
 * </ul>
 */
public enum OrderStatus {
	AWAITING_PAYMENT,
	TO_SHIP,
	SHIPPED,
	DELIVERED,
	DELIVERY_FAILED,
	RETURNED,
	CANCELLED
}
