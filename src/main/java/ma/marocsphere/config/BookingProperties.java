package ma.marocsphere.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The booking rules that can be tuned (ADR-002 D-3, D-11; D-44):
 * <ul>
 *   <li>{@code BOOKING_PAYMENT_MINUTES} (30): how long a new booking holds its seats while the
 *       client pays;</li>
 *   <li>{@code BOOKING_CONFIRM_HOURS} (48): how long the provider has to accept, at most;</li>
 *   <li>{@code BOOKING_AUTO_COMPLETE_HOURS} (48): after the session ends, a confirmed booking the
 *       provider did not close is completed;</li>
 *   <li>{@code BOOKING_FREE_CANCEL_HOURS} (48): a client cancelling a confirmed booking at least
 *       this long before the start gets a full refund, and none after (D-44).</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("marocsphere.bookings")
public record BookingProperties(
		@NotNull(message = "BOOKING_PAYMENT_MINUTES must be set")
		@Min(value = 5, message = "BOOKING_PAYMENT_MINUTES must be 5 to 120")
		@Max(value = 120, message = "BOOKING_PAYMENT_MINUTES must be 5 to 120") Integer paymentMinutes,
		@NotNull(message = "BOOKING_CONFIRM_HOURS must be set")
		@Min(value = 1, message = "BOOKING_CONFIRM_HOURS must be 1 to 120")
		@Max(value = 120, message = "BOOKING_CONFIRM_HOURS must be 1 to 120") Integer confirmHours,
		@NotNull(message = "BOOKING_AUTO_COMPLETE_HOURS must be set")
		@Min(value = 1, message = "BOOKING_AUTO_COMPLETE_HOURS must be 1 to 720")
		@Max(value = 720, message = "BOOKING_AUTO_COMPLETE_HOURS must be 1 to 720") Integer autoCompleteHours,
		@NotNull(message = "BOOKING_FREE_CANCEL_HOURS must be set")
		@Min(value = 0, message = "BOOKING_FREE_CANCEL_HOURS must be 0 to 720")
		@Max(value = 720, message = "BOOKING_FREE_CANCEL_HOURS must be 0 to 720") Integer freeCancelHours) {
}
