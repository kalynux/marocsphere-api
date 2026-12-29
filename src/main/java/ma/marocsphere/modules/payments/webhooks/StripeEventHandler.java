package ma.marocsphere.modules.payments.webhooks;

import java.time.Instant;

import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.payments.services.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Turns a Stripe event into what it means for a payment (3.12, D-67). Used by the webhook (Stripe)
 * and by the fake's confirm endpoint, which builds the same events, so both run one code path.
 * Every branch is safe to run twice.
 *
 * <ul>
 *   <li>{@code payment_intent.amount_capturable_updated}: the card is held (manual capture);</li>
 *   <li>{@code payment_intent.succeeded}: charged (automatic capture: an order's checkout; for a
 *       held booking it repeats our own capture and changes nothing);</li>
 *   <li>{@code payment_intent.payment_failed}: declined;</li>
 *   <li>{@code payment_intent.canceled}: abandoned, or released by us (then nothing changes);</li>
 *   <li>{@code charge.refunded}: a refund, ours (already counted) or made in Stripe's dashboard;</li>
 *   <li>{@code charge.dispute.created}: logged as an error for the team (disputes are handled in
 *       Stripe's dashboard for now);</li>
 *   <li>anything else, or a payment that is not ours: ignored.</li>
 * </ul>
 */
@Component
public class StripeEventHandler {

	private static final Logger log = LoggerFactory.getLogger(StripeEventHandler.class);

	public enum Outcome {
		PROCESSED, IGNORED
	}

	private final PaymentService payments;

	public StripeEventHandler(PaymentService payments) {
		this.payments = payments;
	}

	public Outcome handle(JsonNode event) {
		String type = event.path("type").asString("");
		JsonNode object = event.path("data").path("object");
		try {
			switch (type) {
				case "payment_intent.amount_capturable_updated" -> {
					String intent = object.path("id").asString();
					payments.authorized(intent, payments.captureBefore(intent));
				}
				case "payment_intent.succeeded" -> payments.succeeded(object.path("id").asString(), happenedAt(event));
				case "payment_intent.payment_failed" -> payments.failed(object.path("id").asString(), PaymentStatus.FAILED,
						text(object.path("last_payment_error").path("message"), "The card was declined"));
				case "payment_intent.canceled" -> {
					String why = text(object.path("cancellation_reason"), null);
					payments.failed(object.path("id").asString(), PaymentStatus.CANCELLED,
							"The payment was cancelled" + (why == null ? "" : " (" + why + ")"));
				}
				case "charge.refunded" -> {
					JsonNode refunds = object.path("refunds").path("data");
					String refundId = refunds.isArray() && !refunds.isEmpty() ? text(refunds.get(0).path("id"), null) : null;
					payments.refundedAtProvider(object.path("payment_intent").asString(),
							object.path("amount_refunded").asLong(), refundId, happenedAt(event));
				}
				case "charge.dispute.created" -> {
					log.error("Stripe dispute {} on charge {} ({} {}): answer it in Stripe's dashboard",
							object.path("id").asString(), object.path("charge").asString(), object.path("amount").asLong(),
							object.path("currency").asString());
					return Outcome.PROCESSED;
				}
				default -> {
					return Outcome.IGNORED;
				}
			}
		}
		catch (AppException ex) {
			if (ex.code() == ErrorCode.NOT_FOUND) {
				log.info("Stripe event {} ({}) is about a payment this API does not know: ignored",
						event.path("id").asString(), type);
				return Outcome.IGNORED;
			}
			throw ex;
		}
		return Outcome.PROCESSED;
	}

	/** Stripe sends an event again for days while we do not answer: its own time, not ours. Null when it has none. */
	private static Instant happenedAt(JsonNode event) {
		long seconds = event.path("created").asLong(0);
		return seconds > 0 ? Instant.ofEpochSecond(seconds) : null;
	}

	private static String text(JsonNode n, String fallback) {
		return n.isString() && !n.asString().isBlank() ? n.asString() : fallback;
	}
}
