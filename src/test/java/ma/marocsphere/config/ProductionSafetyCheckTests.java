package ma.marocsphere.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProductionSafetyCheckTests {

	static final StorageProperties R2 = new StorageProperties(StorageProperties.Provider.R2,
			"https://images.marocsphere.com", null, "https://account.r2.cloudflarestorage.com", "key", "secret", "bucket");

	static final StorageProperties LOCAL = new StorageProperties(StorageProperties.Provider.LOCAL,
			"http://localhost:8080/api/public/files", "./storage", null, null, null, null);

	static ProductionSafetyCheck check(String env, String domain, boolean secure) {
		return check(env, domain, secure, R2);
	}

	static final PaymentProperties FAKE = new PaymentProperties(PaymentProperties.Provider.FAKE,
			PaymentProperties.FakeResult.SUCCEEDED);

	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage) {
		return check(env, domain, secure, storage, null);
	}

	/** {@code payments} null: a real provider (none exists before 3.12, so the record cannot say it yet). */
	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage,
			PaymentProperties payments) {
		return new ProductionSafetyCheck(new AppProperties(env), new AuthCookieProperties(domain, secure), storage,
				payments == null ? new PaymentProperties(null, null) : payments);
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
	void productionRefusesLocalStorageAndHttpImages() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, LOCAL).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("STORAGE_PROVIDER")
			.hasMessageContaining("STORAGE_PUBLIC_BASE_URL");
	}

	@Test
	void productionRefusesTheFakePaymentProvider() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, R2, FAKE).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("PAYMENT_PROVIDER");
	}

	@Test
	void otherEnvironmentsMayUseALocalCookie() {
		assertThatCode(() -> check("development", null, false, LOCAL, FAKE).check()).doesNotThrowAnyException();
	}
}
