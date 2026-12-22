package ma.marocsphere.modules.bookings.models;

/**
 * What can be booked (ADR-002 D-1). {@code GUIDE} is a guide's private tour, priced by the hour;
 * its offering id is the guide's id. The legacy {@code PRODUCT} reservation is gone (owner's
 * decision): products are ordered, not booked.
 */
public enum OfferingType {
	/** An artisan's workshop on a product, per person, in fixed slots. */
	WORKSHOP(ProviderType.ARTISAN),
	/** A guide's experience, per person, in fixed slots. */
	EXPERIENCE(ProviderType.GUIDE),
	/** A guide's private tour, by the hour, starting on the hour or half hour. */
	GUIDE(ProviderType.GUIDE);

	private final ProviderType providerType;

	OfferingType(ProviderType providerType) {
		this.providerType = providerType;
	}

	public ProviderType providerType() {
		return providerType;
	}

	/** Booked by the hour (a private tour) rather than in fixed slots. */
	public boolean isHourly() {
		return this == GUIDE;
	}

	/** {@code workshop}, {@code Workshop}, {@code WORKSHOP}; {@code null} when it is none of them. */
	public static OfferingType parse(String value) {
		if (value == null) {
			return null;
		}
		for (OfferingType type : values()) {
			if (type.name().equalsIgnoreCase(value.trim())) {
				return type;
			}
		}
		return null;
	}
}
