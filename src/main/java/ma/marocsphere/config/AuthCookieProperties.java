package ma.marocsphere.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The session cookie that carries the access token between the apps (D-40), like jovi-mall's
 * {@code AUTH_COOKIE_DOMAIN}:
 *
 * <ul>
 *   <li>{@code AUTH_COOKIE_DOMAIN}: {@code .marocsphere.com} in production, so {@code marocsphere.com}
 *       and the dashboard subdomains share one login. Empty locally: the cookie stays on
 *       {@code localhost}, which every dev port shares anyway.</li>
 *   <li>{@code AUTH_COOKIE_SECURE}: {@code true} (HTTPS only) everywhere except a laptop on plain
 *       HTTP.</li>
 * </ul>
 *
 * Production refuses a missing domain or a non-secure cookie ({@link ProductionSafetyCheck}).
 */
@Validated
@ConfigurationProperties("marocsphere.auth.cookie")
public record AuthCookieProperties(String domain, boolean secure) {

	/** Fixed on purpose: a frontend never reads it (httpOnly), so nothing gains from configuring it. */
	public static final String NAME = "ms_session";

	public boolean hasDomain() {
		return domain != null && !domain.isBlank();
	}
}
