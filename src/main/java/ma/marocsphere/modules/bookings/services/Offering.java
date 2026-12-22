package ma.marocsphere.modules.bookings.services;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.models.Reservation;

/**
 * Something bookable, whatever module it lives in: a product's workshop, an experience, or a
 * guide's private tour, read into one shape. {@code unitPrice} is per person or per hour
 * ({@code unit}); it and the duration may be missing on an offering that is not bookable yet.
 *
 * <p>Fixed-slot offerings have {@code durationMinutes} and seat {@code capacity} people per slot;
 * a private tour has {@code minHours}..{@code maxHours} instead, and one booking at a time.
 */
public record Offering(
		OfferingType type,
		String id,
		ProviderType providerType,
		String providerId,
		String providerUserId,
		String title,
		String city,
		Long unitPrice,
		String currency,
		Reservation.PriceUnit unit,
		Integer durationMinutes,
		int capacity,
		Integer minHours,
		Integer maxHours,
		int minNoticeHours,
		String meetingPoint,
		Address meetingAddress) {

	public Reservation.Snapshot snapshot() {
		return new Reservation.Snapshot(title, unitPrice, unit, durationMinutes, meetingPoint, meetingAddress, city);
	}

	/** The shortest session an opening window must fit, in minutes. */
	public Integer shortestSessionMinutes() {
		return type.isHourly() ? (minHours == null ? null : minHours * 60) : durationMinutes;
	}
}
