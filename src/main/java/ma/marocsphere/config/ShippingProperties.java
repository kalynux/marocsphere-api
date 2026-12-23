package ma.marocsphere.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Shipping (ADR-002 D-6, D-49, 3.13). {@code SHIPPING_CARRIER=fake} is the only carrier until the
 * DHL account exists (D-49): it quotes from a price grid, prints a pretend label and plays a
 * tracking story, one step every {@code FAKE_SHIPPING_STEP_MINUTES}, ending in
 * {@code FAKE_SHIPPING_RESULT}. Refused in production.
 */
@Validated
@ConfigurationProperties("marocsphere.shipping")
public record ShippingProperties(
		@NotNull(message = "SHIPPING_CARRIER must be fake (DHL comes when its account exists)") Carrier carrier,
		@NotNull(message = "FAKE_SHIPPING_RESULT must be delivered, exception or returned") FakeResult fakeResult,
		@NotNull(message = "FAKE_SHIPPING_STEP_MINUTES must be set")
		@Min(value = 1, message = "FAKE_SHIPPING_STEP_MINUTES must be at least 1")
		@Max(value = 1440, message = "FAKE_SHIPPING_STEP_MINUTES must be at most 1440") Integer fakeStepMinutes) {

	public enum Carrier {
		FAKE
	}

	/** How the fake's tracking story ends. */
	public enum FakeResult {
		/** Picked up, in transit, out for delivery, delivered. */
		DELIVERED,
		/** Picked up, in transit, then a delivery problem (wrong address, nobody home). */
		EXCEPTION,
		/** Picked up, in transit, a problem, then sent back to the artisan. */
		RETURNED
	}
}
