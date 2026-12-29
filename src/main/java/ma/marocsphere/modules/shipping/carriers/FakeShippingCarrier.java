package ma.marocsphere.modules.shipping.carriers;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.config.ShippingProperties;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The stand-in carrier (D-49), until the DHL Express account exists. It never calls anyone.
 * Refused in production ({@code ProductionSafetyCheck}).
 *
 * <ul>
 *   <li>Prices: within Morocco 35 MAD up to 1 kg, then 10 MAD per started kg; abroad 250 MAD up
 *       to 1 kg, then 80 MAD per started kg. The weight charged is the larger of the real one and
 *       the volume one (L × W × H / 5000), as DHL does.</li>
 *   <li>Tracking: the parcel moves one step every {@code FAKE_SHIPPING_STEP_MINUTES} after the
 *       label (picked up, in transit, out for delivery, then the end {@code FAKE_SHIPPING_RESULT}
 *       chose when the label was made: delivered, a delivery problem, or a problem then sent back).
 *       The tracking number carries the label's time and that end, so tracking needs no storage.</li>
 *   <li>Papers: a label, and a sample commercial invoice for a parcel that crosses a border.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "marocsphere.shipping.carrier", havingValue = "fake")
public class FakeShippingCarrier implements ShippingCarrier {

	static final String PREFIX = "FAKE-";

	private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";

	private static final SecureRandom RANDOM = new SecureRandom();

	private final ShippingProperties properties;
	private final Clock clock;

	public FakeShippingCarrier(ShippingProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public String name() {
		return "fake";
	}

	@Override
	public Quote quote(Parcel parcel, Place from, Place to) {
		boolean international = !from.countryCode().equalsIgnoreCase(to.countryCode());
		int kg = (int) Math.max(1, Math.ceil(chargeableGrams(parcel) / 1000.0));
		long fee = international ? 25_000 + 8_000L * (kg - 1) : 3_500 + 1_000L * (kg - 1);
		return new Quote(fee, "MAD", service(international), international ? 5 : 2, international);
	}

	@Override
	public Created create(Parcel parcel, Address from, Address to, String reference, List<Item> items) {
		boolean international = !from.countryCode().equalsIgnoreCase(to.countryCode());
		Instant now = clock.instant();
		char end = switch (properties.fakeResult()) {
			case DELIVERED -> 'D';
			case EXCEPTION -> 'E';
			case RETURNED -> 'R';
		};
		StringBuilder number = new StringBuilder(PREFIX).append(now.getEpochSecond()).append('-').append(end);
		for (int i = 0; i < 6; i++) {
			number.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
		}
		String tracking = number.toString();
		LocalDate today = now.atZone(ZoneId.of("Africa/Casablanca")).toLocalDate();
		return new Created(tracking, service(international), label(tracking, reference, from, to),
				international ? commercialInvoice(tracking, reference, today, from, to, items) : null,
				"FAKE-PU-" + now.getEpochSecond(), today.plusDays(1));
	}

	@Override
	public List<TrackingEvent> track(String trackingNumber) {
		String[] parts = trackingNumber.startsWith(PREFIX) ? trackingNumber.substring(PREFIX.length()).split("-") : null;
		if (parts == null || parts.length != 2 || parts[1].isEmpty()) {
			throw new IllegalArgumentException("not a fake tracking number: " + trackingNumber);
		}
		Instant created = Instant.ofEpochSecond(Long.parseLong(parts[0]));
		char end = parts[1].charAt(0);
		List<ShipmentStatus> story = new ArrayList<>(List.of(ShipmentStatus.LABEL_CREATED, ShipmentStatus.PICKED_UP,
				ShipmentStatus.IN_TRANSIT, ShipmentStatus.OUT_FOR_DELIVERY));
		switch (end) {
			case 'E' -> story.add(ShipmentStatus.EXCEPTION);
			case 'R' -> {
				story.add(ShipmentStatus.EXCEPTION);
				story.add(ShipmentStatus.RETURNED);
			}
			default -> story.add(ShipmentStatus.DELIVERED);
		}
		Duration step = Duration.ofMinutes(properties.fakeStepMinutes());
		Instant now = clock.instant();
		List<TrackingEvent> events = new ArrayList<>();
		for (int i = 0; i < story.size(); i++) {
			Instant at = created.plus(step.multipliedBy(i));
			if (at.isAfter(now)) {
				break;
			}
			events.add(new TrackingEvent(story.get(i), at, describe(story.get(i)), null));
		}
		return events;
	}

	/** The larger of the real weight and the volume weight (L × W × H / 5000, in kg). */
	static long chargeableGrams(Parcel p) {
		long volumeGrams = (long) p.lengthCm() * p.widthCm() * p.heightCm() / 5;
		return Math.max(p.weightGrams(), volumeGrams);
	}

	private static String service(boolean international) {
		return international ? "EXPRESS_WORLDWIDE" : "DOMESTIC";
	}

	private static String describe(ShipmentStatus s) {
		return switch (s) {
			case LABEL_CREATED -> "Label created (fake carrier)";
			case PICKED_UP -> "Picked up from the artisan";
			case IN_TRANSIT -> "In transit";
			case OUT_FOR_DELIVERY -> "Out for delivery";
			case DELIVERED -> "Delivered";
			case EXCEPTION -> "Delivery attempt failed: recipient not available";
			case RETURNED -> "Returned to the sender";
		};
	}

	// ── Papers ───────────────────────────────────────────────────────────────

	static byte[] label(String tracking, String reference, Address from, Address to) {
		return SamplePdf.of(List.of("FAKE LABEL - NOT FOR SHIPPING", "Tracking: " + tracking, "Order: " + reference,
				"From: " + from.city() + ", " + from.countryCode(),
				"To: " + nullToEmpty(to.fullName()) + ", " + to.city() + " " + nullToEmpty(to.postalCode()) + ", "
						+ to.countryCode()),
				14);
	}

	/**
	 * What a commercial invoice says (D-97). The sender is the artisan's pick-up address: which
	 * company sells is still open (launch plan OQ-3), and settled with DHL (P2.3).
	 */
	static byte[] commercialInvoice(String tracking, String reference, LocalDate date, Address from, Address to,
			List<Item> items) {
		List<String> lines = new ArrayList<>(List.of("SAMPLE COMMERCIAL INVOICE - NOT FOR CUSTOMS", "",
				"Commercial invoice: " + reference, "Date: " + date, "Tracking: " + tracking, ""));
		party(lines, "Sender", from);
		party(lines, "Recipient", to);
		lines.add("Duties and taxes are paid by the recipient (DAP).");
		lines.add("");
		long total = 0;
		long grams = 0;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			CustomsData c = item.customs() == null ? new CustomsData(null, null, null, null) : item.customs();
			long value = item.unitValue() * item.quantity();
			lines.add((i + 1) + ". " + (c.description() == null ? item.name() : c.description()));
			lines.add("   HS code: " + orNotGiven(c.hsCode()) + "   Material: " + orNotGiven(c.material())
					+ "   Origin: " + orNotGiven(c.countryOfOrigin()));
			lines.add("   Quantity: " + item.quantity() + "   Weight: "
					+ kilos((long) item.weightGrams() * item.quantity()));
			lines.add("   Unit value: " + money(item.unitValue(), item.currency()) + "   Value: "
					+ money(value, item.currency()));
			total += value;
			grams += (long) item.weightGrams() * item.quantity();
		}
		lines.add("");
		if (!items.isEmpty()) {
			lines.add("Total value: " + money(total, items.getFirst().currency()));
		}
		lines.add("Total weight: " + kilos(grams));
		return SamplePdf.of(lines, 10);
	}

	private static void party(List<String> lines, String title, Address a) {
		lines.add(title + ":");
		for (String line : new String[] { a.fullName(), a.line1(), a.line2(),
				(nullToEmpty(a.postalCode()) + " " + a.city()).trim() + ", " + a.countryCode(), a.phone() }) {
			if (line != null && !line.isBlank()) {
				lines.add("   " + line);
			}
		}
		lines.add("");
	}

	/** Two decimals: every amount here is in MAD. */
	private static String money(long minorUnits, String currency) {
		return BigDecimal.valueOf(minorUnits, 2).toPlainString() + " " + currency;
	}

	private static String kilos(long grams) {
		return BigDecimal.valueOf(grams, 3).toPlainString() + " kg";
	}

	private static String orNotGiven(String s) {
		return s == null ? "not given" : s;
	}

	private static String nullToEmpty(String s) {
		return s == null ? "" : s;
	}
}
