package ma.marocsphere.modules.auth.services;

import java.time.Duration;

import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.config.JwtProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Builds the {@code Set-Cookie} header for the session (D-40): httpOnly (no page script can
 * read it), {@code Secure} (HTTPS only), {@code SameSite=Lax}, on the parent domain so every
 * MarocSphere app shares one login, and kept as long as the token is valid.
 */
@Component
public class SessionCookies {

	private final AuthCookieProperties cookie;
	private final Duration ttl;

	public SessionCookies(AuthCookieProperties cookie, JwtProperties jwt) {
		this.cookie = cookie;
		this.ttl = jwt.ttl();
	}

	public String open(String token) {
		return base(token).maxAge(ttl).build().toString();
	}

	/** Same name, domain and path as {@link #open}, or the browser would keep the old one. */
	public String clear() {
		return base("").maxAge(Duration.ZERO).build().toString();
	}

	private ResponseCookie.ResponseCookieBuilder base(String value) {
		ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(AuthCookieProperties.NAME, value)
			.httpOnly(true)
			.secure(cookie.secure())
			.sameSite("Lax")
			.path("/");
		if (cookie.hasDomain()) {
			builder.domain(cookie.domain().trim());
		}
		return builder;
	}
}
