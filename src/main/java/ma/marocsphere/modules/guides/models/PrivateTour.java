package ma.marocsphere.modules.guides.models;

/**
 * A guide's private tour (ADR-002 D-1): booked by the hour inside the guide's availability.
 * {@code pricePerHour} is in minor units of {@code currency} (ADR-001 D-4).
 */
public record PrivateTour(
		boolean enabled,
		Long pricePerHour,
		String currency,
		Integer minHours,
		Integer maxHours,
		Integer minNoticeHours) {

	/** A new guide's: off until they set a price (3.2). */
	public static PrivateTour disabled() {
		return new PrivateTour(false, null, "MAD", 2, 8, 24);
	}
}
