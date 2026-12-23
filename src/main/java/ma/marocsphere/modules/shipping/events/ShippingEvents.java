package ma.marocsphere.modules.shipping.events;

import java.time.Instant;

import ma.marocsphere.modules.shipping.models.ShipmentStatus;

/** What shipping tells the rest of the app: the orders module moves the order, shipping never calls it. */
public final class ShippingEvents {

	private ShippingEvents() {
	}

	/** The carrier says the parcel of {@code orderId} is now {@code to} (since {@code at}). */
	public record StatusChanged(String shipmentId, String orderId, ShipmentStatus from, ShipmentStatus to,
			Instant at) {
	}
}
