package ma.marocsphere.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Checkout and orders (ADR-002 D-4, D-5, 3.13).
 *
 * <ul>
 *   <li>{@code CHECKOUT_QUOTE_MINUTES}: how long a quote (the shipping fees) can be paid on;</li>
 *   <li>{@code CHECKOUT_EXPIRY_MINUTES}: how long a checkout holds its stock while the client pays;</li>
 *   <li>{@code ORDER_SHIP_DAYS}: days the artisan has to ship a paid order before it is cancelled
 *       and refunded (D-43).</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("marocsphere.orders")
public record OrderProperties(
		@NotNull(message = "CHECKOUT_QUOTE_MINUTES must be set")
		@Min(value = 5, message = "CHECKOUT_QUOTE_MINUTES must be at least 5")
		@Max(value = 120, message = "CHECKOUT_QUOTE_MINUTES must be at most 120") Integer quoteMinutes,
		@NotNull(message = "CHECKOUT_EXPIRY_MINUTES must be set")
		@Min(value = 10, message = "CHECKOUT_EXPIRY_MINUTES must be at least 10")
		@Max(value = 240, message = "CHECKOUT_EXPIRY_MINUTES must be at most 240") Integer checkoutExpiryMinutes,
		@NotNull(message = "ORDER_SHIP_DAYS must be set")
		@Min(value = 1, message = "ORDER_SHIP_DAYS must be at least 1")
		@Max(value = 30, message = "ORDER_SHIP_DAYS must be at most 30") Integer shipDays) {
}
