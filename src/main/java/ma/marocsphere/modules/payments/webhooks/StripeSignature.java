package ma.marocsphere.modules.payments.webhooks;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Stripe's webhook signature ({@code Stripe-Signature: t=…,v1=…}): an HMAC-SHA256, keyed with the
 * endpoint's signing secret, of {@code t + "." + body}. Valid when one {@code v1} matches and
 * {@code t} is within {@link #TOLERANCE} of now, which stops a captured request being replayed
 * later. Compared in constant time.
 */
public final class StripeSignature {

	/** Stripe's own libraries allow 5 minutes. */
	public static final Duration TOLERANCE = Duration.ofMinutes(5);

	private StripeSignature() {
	}

	public static boolean isValid(String payload, String header, String secret, Instant now) {
		if (payload == null || header == null || secret == null || secret.isBlank()) {
			return false;
		}
		Long timestamp = null;
		List<String> signatures = new ArrayList<>();
		for (String part : header.split(",")) {
			String[] kv = part.trim().split("=", 2);
			if (kv.length != 2) {
				continue;
			}
			if (kv[0].equals("t")) {
				try {
					timestamp = Long.parseLong(kv[1]);
				}
				catch (NumberFormatException ex) {
					return false;
				}
			}
			else if (kv[0].equals("v1")) {
				signatures.add(kv[1]);
			}
		}
		if (timestamp == null || signatures.isEmpty()
				|| Duration.between(Instant.ofEpochSecond(timestamp), now).abs().compareTo(TOLERANCE) > 0) {
			return false;
		}
		byte[] expected = HexFormat.of().formatHex(hmac(secret, timestamp + "." + payload)).getBytes(StandardCharsets.UTF_8);
		for (String s : signatures) {
			if (MessageDigest.isEqual(expected, s.getBytes(StandardCharsets.UTF_8))) {
				return true;
			}
		}
		return false;
	}

	/** The header Stripe would send for this body at {@code timestamp} (tests and the fake). */
	public static String header(String payload, String secret, long timestamp) {
		return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(hmac(secret, timestamp + "." + payload));
	}

	private static byte[] hmac(String secret, String data) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException | InvalidKeyException ex) {
			throw new IllegalStateException("HmacSHA256 unavailable", ex);
		}
	}
}
