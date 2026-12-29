package ma.marocsphere.modules.shipping.carriers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;

/**
 * What the platform asks of a carrier (ADR-002 D-6): a price, a label with a pick-up, and the
 * tracking. The fake (D-49) implements it now; DHL Express (D-27) when its account exists, and
 * nothing outside {@code modules/shipping} knows which one runs.
 *
 * <p>Every call either answers or throws: {@code ShipmentService} turns a throw into
 * {@code SHIPPING_UNAVAILABLE}.
 */
public interface ShippingCarrier {

	/** {@code fake} (later {@code dhl}): stored on each shipment. */
	String name();

	/** The price and service to send this parcel between these places. */
	Quote quote(Parcel parcel, Place from, Place to);

	/**
	 * Books the parcel: a tracking number, the label (a PDF) and the pick-up; for a parcel that crosses a
	 * border, the commercial invoice too, made from {@code items}.
	 */
	Created create(Parcel parcel, Address from, Address to, String reference, List<Item> items);

	/** Everything that happened to the parcel so far, oldest first. */
	List<TrackingEvent> track(String trackingNumber);

	/** Grams and centimetres, as carriers price them. */
	record Parcel(int weightGrams, int lengthCm, int widthCm, int heightCm) {
	}

	/**
	 * A product in the parcel. {@code unitValue}: what the client paid for one, in minor units of
	 * {@code currency}. {@code customs}: complete for a parcel abroad, except in an order made before D-97.
	 */
	record Item(String name, int quantity, long unitValue, String currency, int weightGrams, CustomsData customs) {
	}

	/** Where, without who: enough to price, and kept on the shipment. */
	record Place(String countryCode, String city, String postalCode) {

		public static Place of(Address a) {
			return new Place(a.countryCode(), a.city(), a.postalCode());
		}
	}

	/**
	 * {@code fee} in minor units of {@code currency}. {@code international}: the parcel crosses a
	 * border, and the recipient pays the duties and taxes on arrival (DAP).
	 */
	record Quote(long fee, String currency, String service, int estimatedDays, boolean international) {
	}

	/** {@code commercialInvoice}: a PDF, for a parcel that crosses a border; null otherwise. */
	record Created(String trackingNumber, String service, byte[] label, byte[] commercialInvoice,
			String pickupReference, LocalDate pickupDate) {
	}

	record TrackingEvent(ShipmentStatus status, Instant at, String description, String location) {
	}
}
