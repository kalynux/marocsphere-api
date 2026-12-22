package ma.marocsphere.modules.payments.models;

/**
 * Where a payment stands (ADR-002 D-7), named after what happened to the money rather than
 * after a provider's own words:
 * <ul>
 *   <li>{@code REQUIRES_PAYMENT}: created, the client has not paid yet;</li>
 *   <li>{@code AUTHORIZED}: the card is held, nothing is charged (manual capture);</li>
 *   <li>{@code CAPTURED}: charged;</li>
 *   <li>{@code CANCELLED}: the hold was released, or it was never paid; nothing was charged;</li>
 *   <li>{@code FAILED}: the card was declined;</li>
 *   <li>{@code PARTIALLY_REFUNDED} / {@code REFUNDED}: charged, then part or all given back.</li>
 * </ul>
 */
public enum PaymentStatus {
	REQUIRES_PAYMENT,
	AUTHORIZED,
	CAPTURED,
	CANCELLED,
	FAILED,
	PARTIALLY_REFUNDED,
	REFUNDED;

	/** Money was taken: what is still held is given back by a refund, not by cancelling. */
	public boolean isCharged() {
		return this == CAPTURED || this == PARTIALLY_REFUNDED || this == REFUNDED;
	}
}
