package ma.marocsphere.modules.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import ma.marocsphere.config.ShippingProperties;
import ma.marocsphere.core.common.Address;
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
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01");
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
			.create(new ShippingCarrier.Parcel(1_000, 10, 10, 10), SAFI, PARIS, "MS-O-TEST01");
		String pdf = new String(created.label(), StandardCharsets.US_ASCII);
		assertThat(pdf).startsWith("%PDF-1.4").endsWith("%%EOF\n").contains(created.trackingNumber())
			.contains("Client \\(Test\\)");
	}
}
