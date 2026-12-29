package ma.marocsphere.modules.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

import ma.marocsphere.config.ShippingProperties;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.modules.shipping.carriers.FakeShippingCarrier;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;
import org.junit.jupiter.api.Test;

/** The stand-in carrier (D-49): its prices, its tracking story and its label. */
class FakeShippingCarrierTests {

	static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

	static final Address SAFI = new Address(null, "Atelier", null, "Medina", null, "Safi", "46000", "MA", null);

	static final Address PARIS = new Address(null, "Client (Test)", null, "2 rue", null, "Paris", "75001", "FR", null);

	static FakeShippingCarrier carrier(ShippingProperties.FakeResult end, Instant now) {
		return new FakeShippingCarrier(new ShippingProperties(ShippingProperties.Carrier.FAKE, end, 30),
				Clock.fixed(now, ZoneOffset.UTC));
	}

	static final List<ShippingCarrier.Item> ITEMS = List.of(
			new ShippingCarrier.Item("Sac", 2, 120_050, "MAD", 1_200,
					new CustomsData("42022100", "Handmade leather handbag", "Goat leather", "MA")),
			new ShippingCarrier.Item("Ceinture (brodée)", 1, 30_000, "MAD", 300, null));

	@Test
	void pricesOnTheLargerOfTheRealAndTheVolumeWeight() {
		FakeShippingCarrier c = carrier(ShippingProperties.FakeResult.DELIVERED, NOW);
		ShippingCarrier.Place safi = ShippingCarrier.Place.of(SAFI);
		ShippingCarrier.Place paris = ShippingCarrier.Place.of(PARIS);
		assertThat(c.quote(new ShippingCarrier.Parcel(800, 10, 10, 10), safi, safi).fee()).isEqualTo(3_500);
		// 50 × 40 × 30 / 5000 = 12 kg by volume, though it weighs 2 kg.
		assertThat(c.quote(new ShippingCarrier.Parcel(2_000, 50, 40, 30), safi, safi).fee()).isEqualTo(3_500 + 11 * 1_000);
		ShippingCarrier.Quote abroad = c.quote(new ShippingCarrier.Parcel(1_500, 10, 10, 10), safi, paris);
		assertThat(abroad.fee()).isEqualTo(25_000 + 8_000);
		assertThat(abroad.international()).isTrue();
		assertThat(abroad.service()).isEqualTo("EXPRESS_WORLDWIDE");
	}

	@Test
	void theParcelMovesOneStepEveryStepMinutes() {
		ShippingCarrier.Created created = carrier(ShippingProperties.FakeResult.RETURNED, NOW)
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01", ITEMS);
		assertThat(created.trackingNumber()).startsWith("FAKE-" + NOW.getEpochSecond() + "-R");
		assertThat(carrier(ShippingProperties.FakeResult.DELIVERED, NOW.plus(Duration.ofMinutes(65)))
			.track(created.trackingNumber())).extracting(ShippingCarrier.TrackingEvent::status)
			.containsExactly(ShipmentStatus.LABEL_CREATED, ShipmentStatus.PICKED_UP, ShipmentStatus.IN_TRANSIT);
		assertThat(carrier(ShippingProperties.FakeResult.DELIVERED, NOW.plus(Duration.ofDays(1)))
			.track(created.trackingNumber())).extracting(ShippingCarrier.TrackingEvent::status)
			.as("the end chosen when the label was made")
			.endsWith(ShipmentStatus.EXCEPTION, ShipmentStatus.RETURNED);
	}

	@Test
	void theLabelIsAPdfWithTheTrackingNumber() {
		ShippingCarrier.Created created = carrier(ShippingProperties.FakeResult.DELIVERED, NOW)
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01", ITEMS);
		String pdf = new String(created.label(), StandardCharsets.US_ASCII);
		assertThat(pdf).startsWith("%PDF-1.4").endsWith("%%EOF\n").contains(created.trackingNumber())
			.contains("Client \\(Test\\)");
	}

	@Test
	void aParcelThatCrossesABorderHasACommercialInvoice() {
		ShippingCarrier.Created created = carrier(ShippingProperties.FakeResult.DELIVERED, NOW)
			.create(new ShippingCarrier.Parcel(2_700, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01", ITEMS);
		String pdf = new String(created.commercialInvoice(), StandardCharsets.US_ASCII);
		assertThat(pdf).startsWith("%PDF-1.4").endsWith("%%EOF\n").contains("Commercial invoice: MS-O-TEST01", "Date: 2026-12-23",
				created.trackingNumber(), "Atelier", "Client \\(Test\\)", "75001 Paris, FR", "Handmade leather handbag",
				"HS code: 42022100", "Material: Goat leather", "Origin: MA", "Unit value: 1200.50 MAD", "Value: 2401.00 MAD",
				"2. Ceinture \\(brodee\\)", "HS code: not given", "Total value: 2701.00 MAD", "Total weight: 2.700 kg");
	}

	@Test
	void aParcelInMoroccoHasNone() {
		assertThat(carrier(ShippingProperties.FakeResult.DELIVERED, NOW)
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, SAFI, "MS-O-TEST01", ITEMS)
			.commercialInvoice()).isNull();
	}

	@Test
	void aLongInvoiceGoesOnOtherPagesAndLosesNoLine() {
		String pdf = new String(carrier(ShippingProperties.FakeResult.DELIVERED, NOW)
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01",
					Collections.nCopies(40, ITEMS.getFirst()))
			.commercialInvoice(), StandardCharsets.US_ASCII);
		assertThat(pdf).contains("/Count 4").contains("40. Handmade leather handbag").contains("Total value: 96040.00 MAD");
	}
}
