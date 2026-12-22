package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.config.JwtProperties;
import ma.marocsphere.modules.auth.services.SessionCookies;
import org.junit.jupiter.api.Test;

class SessionCookiesTests {

	static final JwtProperties JWT = new JwtProperties("0123456789abcdef0123456789abcdef", Duration.ofHours(24), "test");

	@Test
	void productionCookieIsSharedByEveryAppOnTheParentDomain() {
		SessionCookies cookies = new SessionCookies(new AuthCookieProperties(".marocsphere.com", true), JWT);

		assertThat(cookies.open("tok")).startsWith("ms_session=tok;")
			.contains("Domain=.marocsphere.com", "Secure", "HttpOnly", "SameSite=Lax", "Path=/", "Max-Age=86400");
		assertThat(cookies.clear()).startsWith("ms_session=;").contains("Domain=.marocsphere.com", "Max-Age=0");
	}

	@Test
	void aLaptopOnPlainHttpCanDropSecure() {
		SessionCookies cookies = new SessionCookies(new AuthCookieProperties("", false), JWT);

		assertThat(cookies.open("tok")).doesNotContain("Secure").doesNotContain("Domain=").contains("HttpOnly");
	}
}
