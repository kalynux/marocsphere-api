package ma.marocsphere.modules.payments.events;

import java.time.Instant;

import ma.marocsphere.modules.payments.models.Payment;
import ma.marocsphere.modules.payments.models.PaymentStatus;

/**
 * What the payments module tells the rest of the app: the module that owns {@code purposeId}
 * (bookings, and orders from 3.13) reacts, payments never call it.
 */
public final class PaymentEvents {

	private PaymentEvents() {
	}

	/** The client's card is held until {@code captureBefore}. */
	public record Authorized(String paymentId, Payment.Purpose purpose, String purposeId, Instant captureBefore) {
	}

	/** The client paid a payment charged at once (an order's checkout): the money is taken. */
	public record Captured(String paymentId, Payment.Purpose purpose, String purposeId, long amount) {
	}

	/** The client did not pay: declined ({@code FAILED}) or abandoned ({@code CANCELLED}). */
	public record Failed(String paymentId, Payment.Purpose purpose, String purposeId, PaymentStatus status,
			String reason) {
	}

	/**
	 * Part of a charged payment was given back: by the API (a cancellation, an admin refund) or
	 * in the provider's dashboard ({@code atProvider}). {@code totalRefunded} counts every refund
	 * so far.
	 */
	public record Refunded(String paymentId, Payment.Purpose purpose, String purposeId, String refundId, long amount,
			long totalRefunded, boolean atProvider) {
	}
}
