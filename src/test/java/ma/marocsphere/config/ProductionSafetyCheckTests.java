package ma.marocsphere.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProductionSafetyCheckTests {

	static ProductionSafetyCheck check(String env, String domain, boolean secure) {
		return new ProductionSafetyCheck(new AppProperties(env), new AuthCookieProperties(domain, secure));
	}

	@Test
	void productionRefusesAnUnsafeCookieAndListsEveryProblem() {
		assertThatThrownBy(() -> check("production", "", false).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("AUTH_COOKIE_SECURE")
			.hasMessageContaining("AUTH_COOKIE_DOMAIN");
	}

	@Test
	void productionWithASafeCookieStarts() {
		assertThatCode(() -> check("production", ".marocsphere.com", true).check()).doesNotThrowAnyException();
	}

	@Test
	void otherEnvironmentsMayUseALocalCookie() {
		assertThatCode(() -> check("development", null, false).check()).doesNotThrowAnyException();
	}
}
