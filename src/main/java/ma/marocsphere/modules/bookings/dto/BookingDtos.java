package ma.marocsphere.modules.bookings.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.Reservation;
import ma.marocsphere.modules.bookings.models.WeeklyWindow;
import ma.marocsphere.modules.bookings.services.SlotCalculator;

/** What the bookings endpoints read and answer, besides the reservation views. */
public final class BookingDtos {

	private BookingDtos() {
	}

	/** {@code HH:mm} on a quarter hour. */
	static final String TIME = "([01]\\d|2[0-3]):(00|15|30|45)";

	// ── Availability ─────────────────────────────────────────────────────────

	/**
	 * The whole weekly rule, replaced at once (PUT). An empty {@code weekly} closes the offering
	 * to new bookings; bookings already made stay.
	 */
	public record AvailabilityRequest(
			@NotNull(message = "weekly is required (an empty list closes bookings)")
			@Size(max = 35, message = "At most 35 windows a week") List<@NotNull @Valid Window> weekly,
			@Size(max = 366, message = "At most 366 blocked dates") List<@NotNull LocalDate> blockedDates) {
	}

	public record Window(
			@NotNull(message = "dayOfWeek is required (0 = Sunday … 6 = Saturday)")
			@Min(value = 0, message = "dayOfWeek is 0 (Sunday) to 6 (Saturday)")
			@Max(value = 6, message = "dayOfWeek is 0 (Sunday) to 6 (Saturday)") Integer dayOfWeek,
			@NotNull(message = "start is required")
			@Pattern(regexp = TIME, message = "start is HH:mm on a quarter hour, e.g. 09:00") String start,
			@NotNull(message = "end is required")
			@Pattern(regexp = TIME, message = "end is HH:mm on a quarter hour, e.g. 17:30") String end) {
	}

	public record AvailabilityView(OfferingType offeringType, String offeringId, String timezone,
			List<WeeklyWindow> weekly, List<String> blockedDates, Instant updatedAt) {
	}

	// ── Slots ────────────────────────────────────────────────────────────────

	/**
	 * What can be booked: {@code slots} for a workshop or an experience, {@code ranges} for a
	 * private tour (the other list is empty). Instants are UTC; show them in {@code timezone}.
	 */
	public record SlotsView(OfferingType offeringType, String offeringId, String title, String timezone,
			Reservation.PriceUnit unit, Long unitPrice, String currency, Integer durationMinutes, int capacity,
			Integer minHours, Integer maxHours, int minNoticeHours, LocalDate from, LocalDate to,
			List<SlotCalculator.Slot> slots, List<SlotCalculator.Range> ranges) {
	}

	// ── Booking ──────────────────────────────────────────────────────────────

	/**
	 * {@code participants} for a workshop or an experience (the price is per person); for a
	 * private tour {@code hours} sets the price and {@code participants} only tells the guide the
	 * group's size (1 if left out).
	 */
	public record BookingRequest(
			@NotNull(message = "offeringType is required (WORKSHOP, EXPERIENCE or GUIDE)") OfferingType offeringType,
			@NotBlank(message = "offeringId is required") String offeringId,
			@NotNull(message = "startAt is required") Instant startAt,
			@Min(value = 1, message = "At least 1 participant")
			@Max(value = 50, message = "At most 50 participants") Integer participants,
			@Min(value = 1, message = "At least 1 hour") @Max(value = 12, message = "At most 12 hours") Integer hours,
			@Size(max = 1000, message = "The message is at most 1000 characters") String message) {
	}

	/** Why: required to reject or to cancel as a provider or an admin, optional for a client. */
	public record ReasonRequest(@Size(max = 500, message = "The reason is at most 500 characters") String reason) {
	}

	/**
	 * Money back on a closed booking (3.12): {@code amount} in centimes, at most what is left;
	 * {@code reason} is kept with the refund.
	 */
	public record RefundRequest(
			@NotNull(message = "amount is required") @Min(value = 1, message = "amount must be at least 1") Long amount,
			@NotBlank(message = "reason is required") @Size(max = 500, message = "The reason is at most 500 characters") String reason) {
	}
}
