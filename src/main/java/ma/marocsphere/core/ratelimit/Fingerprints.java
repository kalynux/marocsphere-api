package ma.marocsphere.core.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import ma.marocsphere.config.JwtProperties;
import org.springframework.stereotype.Component;

/**
 * Who is counted, without saying who (D-82): the database holds a keyed fingerprint of an email or
 * an internet address, never the address itself. The key comes from {@code JWT_SECRET}: a new secret
 * only makes every count start again.
 */
@Component
public class Fingerprints {

	private static final String HMAC = "HmacSHA256";

	private final SecretKeySpec key;

	public Fingerprints(JwtProperties jwt) {
		// A key of its own, so nothing computed here can ever pass for a token's signature.
		this.key = new SecretKeySpec(hmac(new SecretKeySpec(jwt.secret().getBytes(StandardCharsets.UTF_8), HMAC),
				"marocsphere rate limits"), HMAC);
	}

	/** @param kind keeps apart the same value counted for two things */
	public String of(String kind, String value) {
		return HexFormat.of().formatHex(hmac(key, kind + ":" + value));
	}

	private static byte[] hmac(SecretKeySpec key, String text) {
		try {
			Mac mac = Mac.getInstance(HMAC);
			mac.init(key);
			return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}
}
