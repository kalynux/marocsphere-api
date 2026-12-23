package ma.marocsphere.modules.payouts.models;

/**
 * Where an earning is on its way to the artisan's or guide's bank (ADR-002 D-8, 3.12).
 *
 * <ul>
 *   <li>{@code HELD}: the session is recent; a dispute or a refund may still change it. Waits
 *       until {@code holdUntil} ({@code EARNINGS_HOLD_DAYS} after the session);</li>
 *   <li>{@code RELEASED}: can be paid out; {@code payoutId} set once a payout takes it;</li>
 *   <li>{@code PAID}: its payout was sent;</li>
 *   <li>{@code REVERSED}: everything was refunded before it was paid: nothing is owed.</li>
 * </ul>
 */
public enum EarningStatus {
	HELD, RELEASED, PAID, REVERSED
}
