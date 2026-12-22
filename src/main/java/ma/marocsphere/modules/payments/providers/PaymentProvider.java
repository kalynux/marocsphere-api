package ma.marocsphere.modules.payments.providers;

/**
 * What the platform asks of a card processor (ADR-002 D-7). The fake implements it now (D-49);
 * Stripe will in 3.12, and nothing outside {@code modules/payments} changes then.
 *
 * <p>Every call either succeeds or throws: {@code PaymentService} turns a throw into
 * {@code PAYMENT_UNAVAILABLE}. Whether the client paid is not answered here: the provider says it
 * later (Stripe by webhook, the fake by its confirm endpoint), through
 * {@code PaymentService.authorized} / {@code failed}.
 */
public interface PaymentProvider {

	/** {@code fake}, later {@code stripe}: stored on each payment. */
	String name();

	/**
	 * A payment to be held, not charged (manual capture). {@code idempotencyKey} makes a retried
	 * call return the same intent instead of a second one.
	 */
	Intent createIntent(long amount, String currency, String idempotencyKey);

	/** Charges what was held. */
	void capture(String intentId, long amount);

	/** Releases the hold, or abandons an unpaid intent. Nothing is charged. */
	void cancel(String intentId);

	/** Gives back part or all of a captured payment; returns the provider's refund id. */
	String refund(String intentId, long amount, String idempotencyKey);

	/** The provider's id for the payment, and the secret the client's browser pays with. */
	record Intent(String id, String clientSecret) {
	}
}
