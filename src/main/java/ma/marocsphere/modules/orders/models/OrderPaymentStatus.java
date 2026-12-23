package ma.marocsphere.modules.orders.models;

/**
 * The money of one order, which may differ from its checkout's payment (one payment covers
 * every order of a checkout): {@code PENDING} (not paid yet), {@code PAID}, then
 * {@code PARTIALLY_REFUNDED} / {@code REFUNDED}; {@code FAILED} (declined) or {@code CANCELLED}
 * (never paid) when nothing was charged.
 */
public enum OrderPaymentStatus {
	PENDING,
	PAID,
	PARTIALLY_REFUNDED,
	REFUNDED,
	FAILED,
	CANCELLED
}
