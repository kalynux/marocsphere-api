package ma.marocsphere.modules.payments.providers;

import java.time.Instant;
import java.util.Map;

import ma.marocsphere.modules.payments.models.Payment;

/**
 * What the platform asks of a card processor (ADR-002 D-7): the fake (D-49) and Stripe (3.12)
 * implement it, and nothing outside {@code modules/payments} knows which one runs.
 *
 * <p>Every call either succeeds or throws: {@code PaymentService} turns a throw into
 * {@code PAYMENT_UNAVAILABLE}. Whether the client paid is not answered here: the provider says it
 * later, as a Stripe-shaped event (Stripe by webhook, the fake by its confirm endpoint) that
 * {@code StripeEventHandler} reads.
 */
public interface PaymentProvider {

	/** {@code fake} or {@code stripe}: stored on each payment. */
	String name();

	/**
	 * A payment for the client to make. {@code idempotencyKey} makes a retried call return the
	 * same intent instead of a second one.
	 */
	Intent createIntent(IntentRequest request);

	/** Charges what was held; answers the fee the processor kept, when it says. */
	Captured capture(String intentId, long amount);

	/** Releases the hold, or abandons an unpaid intent. Nothing is charged. */
	void cancel(String intentId);

	/** Gives back part or all of a captured payment; returns the provider's refund id. */
	String refund(String intentId, long amount, String idempotencyKey);

	/** When the hold on an authorised payment ends: past it, it can no longer be captured. */
	Instant captureBefore(String intentId);

	/**
	 * The fee the processor kept on a payment charged at once (automatic capture), when it says;
	 * null otherwise. Never throws for a missing fee: only for a provider that cannot be reached.
	 */
	Payment.Fee fee(String intentId);

	/** {@code MANUAL}: held, charged later (bookings, D-28). {@code AUTOMATIC}: charged at once (orders). */
	enum CaptureMethod {
		MANUAL, AUTOMATIC
	}

	record IntentRequest(long amount, String currency, CaptureMethod captureMethod, String idempotencyKey,
			Map<String, String> metadata) {
	}

	/** The provider's id for the payment, and the secret the client's browser pays with. */
	record Intent(String id, String clientSecret) {
	}

	/** {@code fee} null: the processor did not report it (the fake never does). */
	record Captured(Payment.Fee fee) {
	}
}
