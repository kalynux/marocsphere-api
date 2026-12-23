package ma.marocsphere.config;

import java.time.Duration;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Payments (D-49, 3.12, D-67).
 *
 * <ul>
 *   <li>{@code PAYMENT_PROVIDER=fake}: takes no money; the client "pays" on the fake's confirm
 *       endpoint, which answers {@code FAKE_PAYMENT_RESULT} and feeds the same Stripe-shaped
 *       events through the webhook handler. Refused in production.</li>
 *   <li>{@code PAYMENT_PROVIDER=stripe}: Stripe's REST API with {@code STRIPE_SECRET_KEY};
 *       Stripe tells what the client did by webhook, signed with {@code STRIPE_WEBHOOK_SECRET}.
 *       {@code STRIPE_API_BASE} is only changed by the tests (a stand-in server).</li>
 * </ul>
 *
 * {@code EARNINGS_HOLD_DAYS}: how long an artisan's or guide's earning waits after the session
 * before it can be paid out (ADR-002 D-8).
 */
@Validated
@ConfigurationProperties("marocsphere.payments")
public record PaymentProperties(
		@NotNull(message = "PAYMENT_PROVIDER must be fake or stripe") Provider provider,
		@NotNull(message = "FAKE_PAYMENT_RESULT must be succeeded, requires_action, failed or canceled") FakeResult fakeResult,
		Stripe stripe,
		@NotNull(message = "EARNINGS_HOLD_DAYS must be set")
		@Min(value = 0, message = "EARNINGS_HOLD_DAYS must be 0 or more")
		@Max(value = 60, message = "EARNINGS_HOLD_DAYS must be at most 60") Integer earningsHoldDays) {

	public enum Provider {
		FAKE, STRIPE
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

	/** Stripe's settings; checked only with {@code PAYMENT_PROVIDER=stripe}. */
	public record Stripe(String secretKey, String webhookSecret, String apiBase, String apiVersion,
			Duration connectTimeout, Duration timeout) {
	}

	@AssertTrue(message = "PAYMENT_PROVIDER=stripe needs STRIPE_SECRET_KEY (sk_…) and STRIPE_WEBHOOK_SECRET (whsec_…)")
	public boolean isStripeComplete() {
		return provider != Provider.STRIPE || (stripe != null && startsWith(stripe.secretKey(), "sk_")
				&& startsWith(stripe.webhookSecret(), "whsec_") && startsWith(stripe.apiBase(), "http")
				&& stripe.apiVersion() != null && !stripe.apiVersion().isBlank() && stripe.connectTimeout() != null
				&& stripe.timeout() != null);
	}

	/** A test key in production would take no real money: refused there ({@link ProductionSafetyCheck}). */
	public boolean usesStripeTestKey() {
		return provider == Provider.STRIPE && stripe != null && startsWith(stripe.secretKey(), "sk_test_");
	}

	private static boolean startsWith(String value, String prefix) {
		return value != null && value.startsWith(prefix);
	}
}
