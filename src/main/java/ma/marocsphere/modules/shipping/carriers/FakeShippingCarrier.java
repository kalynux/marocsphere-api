package ma.marocsphere.modules.shipping.carriers;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ma.marocsphere.config.ShippingProperties;
import ma.marocsphere.core.common.Address;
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
	public Created create(Parcel parcel, Address from, Address to, String reference) {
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
		return new Created(tracking, service(international), label(tracking, reference, from, to),
				"FAKE-PU-" + now.getEpochSecond(), now.atZone(ZoneId.of("Africa/Casablanca")).toLocalDate().plusDays(1));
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

	// ── A one-page PDF, enough for a browser to open ─────────────────────────

	static byte[] label(String tracking, String reference, Address from, Address to) {
		List<String> lines = List.of("FAKE LABEL - NOT FOR SHIPPING", "Tracking: " + tracking, "Order: " + reference,
				"From: " + from.city() + ", " + from.countryCode(),
				"To: " + nullToEmpty(to.fullName()) + ", " + to.city() + " " + nullToEmpty(to.postalCode()) + ", "
						+ to.countryCode());
		StringBuilder text = new StringBuilder("BT /F1 14 Tf 50 780 Td 20 TL\n");
		for (String line : lines) {
			text.append('(').append(pdfText(line)).append(") Tj T*\n");
		}
		text.append("ET");
		String content = text.toString();
		String[] objects = {
				"<< /Type /Catalog /Pages 2 0 R >>",
				"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
				"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
				"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
				"<< /Length " + content.length() + " >>\nstream\n" + content + "\nendstream" };
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		write(out, "%PDF-1.4\n");
		int[] offsets = new int[objects.length];
		for (int i = 0; i < objects.length; i++) {
			offsets[i] = out.size();
			write(out, (i + 1) + " 0 obj\n" + objects[i] + "\nendobj\n");
		}
		int xref = out.size();
		StringBuilder tail = new StringBuilder("xref\n0 " + (objects.length + 1) + "\n0000000000 65535 f \n");
		for (int offset : offsets) {
			tail.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
		}
		tail.append("trailer\n<< /Size ").append(objects.length + 1).append(" /Root 1 0 R >>\nstartxref\n").append(xref)
			.append("\n%%EOF\n");
		write(out, tail.toString());
		return out.toByteArray();
	}

	/** Plain ASCII, with the characters a PDF string needs escaped. */
	private static String pdfText(String s) {
		StringBuilder b = new StringBuilder();
		for (char c : s.toCharArray()) {
			if (c == '(' || c == ')' || c == '\\') {
				b.append('\\').append(c);
			}
			else {
				b.append(c >= 32 && c < 127 ? c : '?');
			}
		}
		return b.toString();
	}

	private static String nullToEmpty(String s) {
		return s == null ? "" : s;
	}

	private static void write(ByteArrayOutputStream out, String s) {
		out.writeBytes(s.getBytes(StandardCharsets.US_ASCII));
	}
}
