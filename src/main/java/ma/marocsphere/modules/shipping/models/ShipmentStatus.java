package ma.marocsphere.modules.shipping.models;

/**
 * Where a parcel stands, in the platform's words (each carrier's codes are mapped to these):
 * <ul>
 *   <li>{@code LABEL_CREATED}: booked with the carrier, not collected yet;</li>
 *   <li>{@code PICKED_UP}, {@code IN_TRANSIT}, {@code OUT_FOR_DELIVERY}: on its way;</li>
 *   <li>{@code DELIVERED}: handed over (final);</li>
 *   <li>{@code EXCEPTION}: a problem (address, customs, nobody home); it may still be delivered
 *       or come back;</li>
 *   <li>{@code RETURNED}: back with the artisan (final).</li>
 * </ul>
 */
public enum ShipmentStatus {
	LABEL_CREATED,
	PICKED_UP,
	IN_TRANSIT,
	OUT_FOR_DELIVERY,
	DELIVERED,
	EXCEPTION,
	RETURNED;

	/** Nothing more will happen: the tracking job stops asking. */
	public boolean isFinal() {
		return this == DELIVERED || this == RETURNED;
	}
}
