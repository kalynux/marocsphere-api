package ma.marocsphere.modules.whatsapp.services;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** WAHA's signature, {@code X-Webhook-Hmac}: the HMAC-SHA512 of the body as it came, in hexadecimal. */
public final class WhatsAppSignature {

	private static final String HMAC = "HmacSHA512";

	private WhatsAppSignature() {
	}

	public static boolean isValid(String payload, String header, String secret) {
		return payload != null && header != null && MessageDigest.isEqual(
				of(payload, secret).getBytes(StandardCharsets.UTF_8), header.strip().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8));
	}

	public static String of(String payload, String secret) {
		try {
			Mac mac = Mac.getInstance(HMAC);
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC));
			return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
