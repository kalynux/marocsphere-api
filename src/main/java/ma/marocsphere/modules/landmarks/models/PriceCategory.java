package ma.marocsphere.modules.landmarks.models;

/**
 * The entry fee's band, for filters and badges (3.8, D-61). Always worked out from the fee, never
 * typed: {@code FREE} 0, {@code LOW} up to 100 MAD, {@code MEDIUM} up to 300 MAD, {@code HIGH} above.
 */
public enum PriceCategory {
	FREE, LOW, MEDIUM, HIGH;

	/** {@code entryFee} in MAD minor units. */
	public static PriceCategory of(long entryFee) {
		if (entryFee <= 0) {
			return FREE;
		}
		if (entryFee <= 10_000) {
			return LOW;
		}
		return entryFee <= 30_000 ? MEDIUM : HIGH;
	}
}
