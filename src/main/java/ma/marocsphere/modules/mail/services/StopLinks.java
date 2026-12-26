package ma.marocsphere.modules.mail.services;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.JwtProperties;
import ma.marocsphere.modules.users.models.EmailTopic;
import org.springframework.stereotype.Component;

/**
 * The link of a mail that stops its topic without signing in (D-78). Its token is the account's id
 * and a signature over the id and the topic: it can do that one thing, for that one person, and
 * nothing is stored. It has no end, because an old mail must still be stoppable; a new
 * {@code JWT_SECRET} makes the old links useless, and the switches of the profile remain.
 */
@Component
public class StopLinks {

	private static final String HMAC = "HmacSHA256";

	private final SecretKeySpec key;
	private final AppLinksProperties links;

	public StopLinks(JwtProperties jwt, AppLinksProperties links) {
		// A key of its own, so nothing signed here can ever pass for a session.
		this.key = new SecretKeySpec(hmac(new SecretKeySpec(jwt.secret().getBytes(StandardCharsets.UTF_8), HMAC),
				"marocsphere stop links"), HMAC);
		this.links = links;
	}

	/** The page of the public site, for every app's people: it calls {@code POST /api/public/email-preferences/stop}. */
	public String url(String userId, EmailTopic topic) {
		return links.site() + "/stop-emails?kind=" + topic + "&token=" + token(userId, topic);
	}

	public String token(String userId, EmailTopic topic) {
		return userId + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(key, userId + ":" + topic));
	}

	/** The account the token is for; empty when it was not made here, or for another topic. */
	public Optional<String> read(String token, EmailTopic topic) {
		int dot = token.indexOf('.');
		if (dot < 1) {
			return Optional.empty();
		}
		String userId = token.substring(0, dot);
		boolean ours = MessageDigest.isEqual(token(userId, topic).getBytes(StandardCharsets.UTF_8),
				token.getBytes(StandardCharsets.UTF_8));
		return ours ? Optional.of(userId) : Optional.empty();
	}

	private static byte[] hmac(SecretKeySpec key, String text) {
		try {
			Mac mac = Mac.getInstance(HMAC);
			mac.init(key);
			return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
