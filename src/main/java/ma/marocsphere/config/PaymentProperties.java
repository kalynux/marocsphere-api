package ma.marocsphere.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code PAYMENT_PROVIDER} and the fake's {@code FAKE_PAYMENT_RESULT} (D-49).
 *
 * <p>Only {@code fake} exists until Stripe is plugged in (3.12). The fake never takes money: it
 * answers what {@code FAKE_PAYMENT_RESULT} says, mirroring Stripe's PaymentIntent outcomes, and
 * {@code ProductionSafetyCheck} refuses it in production.
 */
@Validated
@ConfigurationProperties("marocsphere.payments")
public record PaymentProperties(
		@NotNull(message = "PAYMENT_PROVIDER must be set (fake)") Provider provider,
		@NotNull(message = "FAKE_PAYMENT_RESULT must be succeeded, requires_action, failed or canceled") FakeResult fakeResult) {

	public enum Provider {
		FAKE
	}

	/** What the fake answers when the client "pays" (Stripe's PaymentIntent outcomes). */
	public enum FakeResult {
		/** The card is authorised (manual capture: Stripe's {@code requires_capture}). */
		SUCCEEDED,
		/** 3-D Secure never completed: the booking waits, then expires. */
		REQUIRES_ACTION,
		/** The card is declined. */
		FAILED,
		/** The client or the bank cancelled it. */
		CANCELED
	}
}
