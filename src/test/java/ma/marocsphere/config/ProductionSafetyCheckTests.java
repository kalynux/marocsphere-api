package ma.marocsphere.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Validation;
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
			PaymentProperties.FakeResult.SUCCEEDED, null, 7);

	static final PaymentProperties STRIPE_LIVE = stripe("sk_live_abc");

	static final PaymentProperties STRIPE_TEST = stripe("sk_test_abc");

	static PaymentProperties stripe(String key) {
		return new PaymentProperties(PaymentProperties.Provider.STRIPE, PaymentProperties.FakeResult.SUCCEEDED,
				new PaymentProperties.Stripe(key, "whsec_abc", "https://api.stripe.com", "2024-06-20",
						Duration.ofSeconds(5), Duration.ofSeconds(30)),
				7);
	}

	static final AiProperties N8N = ai(AiProperties.Provider.N8N);

	static final AiProperties FAKE_AI = ai(AiProperties.Provider.FAKE);

	static AiProperties ai(AiProperties.Provider provider) {
		return new AiProperties(provider, "https://n8n.example.com/webhook/a", "https://n8n.example.com/webhook/p",
				"s".repeat(40), null, Duration.ofSeconds(5), Duration.ofSeconds(60), Duration.ofSeconds(30));
	}

	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage) {
		return check(env, domain, secure, storage, null);
	}

	/** {@code payments} null: Stripe with a live key. */
	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage,
			PaymentProperties payments) {
		return check(env, domain, secure, storage, payments, N8N);
	}

	/** The only carrier until the DHL account exists (D-49). */
	static final ShippingProperties FAKE_SHIPPING = new ShippingProperties(ShippingProperties.Carrier.FAKE,
			ShippingProperties.FakeResult.DELIVERED, 30);

	static final FxProperties FX_URL = new FxProperties(FxProperties.Provider.URL, "https://open.er-api.com/v6/latest/MAD",
			Duration.ofSeconds(10));

	static final FxProperties FX_NONE = new FxProperties(FxProperties.Provider.NONE, null, Duration.ofSeconds(10));

	static final FxProperties FX_FAKE = new FxProperties(FxProperties.Provider.FAKE, null, Duration.ofSeconds(10));

	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage,
			PaymentProperties payments, AiProperties ai) {
		return check(env, domain, secure, storage, payments, ai, FX_URL);
	}

	static ProductionSafetyCheck check(String env, String domain, boolean secure, StorageProperties storage,
			PaymentProperties payments, AiProperties ai, FxProperties fx) {
		return new ProductionSafetyCheck(new AppProperties(env), new AuthCookieProperties(domain, secure), storage,
				payments == null ? STRIPE_LIVE : payments, ai, FAKE_SHIPPING, fx, GMAIL, HTTPS_LINKS, TRACKING);
	}

	static final EmailProperties GMAIL = email(EmailProperties.Provider.SMTP, EmailProperties.Security.STARTTLS, "user",
			"Example Company Ltd");

	static final EmailProperties FAKE_EMAIL = email(EmailProperties.Provider.FAKE, EmailProperties.Security.STARTTLS, "",
			"");

	static final AppLinksProperties HTTPS_LINKS = new AppLinksProperties("https://www.marocsphere.com",
			"https://partner.marocsphere.com", "https://admin.marocsphere.com");

	static final AppLinksProperties LOCAL_LINKS = new AppLinksProperties("http://localhost:4200",
			"http://localhost:4300", "http://localhost:4400");

	static EmailProperties email(EmailProperties.Provider provider, EmailProperties.Security security, String username,
			String company) {
		return email(provider, security, username, company, "hello@company.test");
	}

	static EmailProperties email(EmailProperties.Provider provider, EmailProperties.Security security, String username,
			String company, String from) {
		return new EmailProperties(provider, from, "MarocSphere", null, List.of(), company, company,
				new EmailProperties.Smtp("smtp.example.com", 587, security, username, username, Duration.ofSeconds(10),
						Duration.ofSeconds(30)));
	}

	static final MonitoringProperties TRACKING = new MonitoringProperties("http://key@example.com:8000/1", "");

	static final MonitoringProperties NO_TRACKING = new MonitoringProperties("", "");

	@Test
	void productionNeverStartsWithoutErrorTracking() {
		assertThatThrownBy(() -> new ProductionSafetyCheck(new AppProperties("production"),
				new AuthCookieProperties(".marocsphere.com", true), R2, STRIPE_LIVE, N8N, FAKE_SHIPPING, FX_URL, GMAIL,
				HTTPS_LINKS, NO_TRACKING).check())
			.hasMessageContaining("ERROR_TRACKING_DSN must be set in production");
	}

	@Test
	void theMonitoringSettingsAreChecked() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			assertThat(validator.validate(TRACKING)).isEmpty();
			assertThat(validator.validate(NO_TRACKING)).isEmpty();
			assertThat(validator.validate(new MonitoringProperties("http://example.com:8000/1", "uptime.example.com")))
				.extracting(v -> v.getMessage())
				.containsExactlyInAnyOrder("ERROR_TRACKING_DSN must look like http://key@host/1, or be left out",
						"MONITORING_HEARTBEAT_URL must be an http(s) address, or be left out");
		}
		assertThat(TRACKING.errorsHealth()).hasToString("http://example.com:8000/_health/full/");
	}

	static ProductionSafetyCheck checkMail(String env, EmailProperties email, AppLinksProperties links) {
		return new ProductionSafetyCheck(new AppProperties(env), new AuthCookieProperties(".marocsphere.com", true), R2,
				STRIPE_LIVE, N8N, FAKE_SHIPPING, FX_URL, email, links, TRACKING);
	}

	@Test
	void productionRefusesTheFakeMailerAndAMissingFooter() {
		assertThatThrownBy(() -> checkMail("production", FAKE_EMAIL, HTTPS_LINKS).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("EMAIL_PROVIDER must be smtp in production")
			.hasMessageContaining("EMAIL_COMPANY_NAME and EMAIL_COMPANY_ADDRESS");
	}

	@Test
	void aHostedApiNeverSendsMailInClearNorLinksToALaptop() {
		for (String env : List.of("preview", "production")) {
			assertThatThrownBy(() -> checkMail(env,
					email(EmailProperties.Provider.SMTP, EmailProperties.Security.NONE, "user", "Company"), LOCAL_LINKS)
				.check()).hasMessageContaining("SMTP_SECURITY").hasMessageContaining("SITE_URL");
			assertThatThrownBy(() -> checkMail(env,
					email(EmailProperties.Provider.SMTP, EmailProperties.Security.TLS, "", "Company"), HTTPS_LINKS)
				.check()).hasMessageContaining("SMTP_USERNAME").hasMessageNotContaining("SITE_URL");
		}
	}

	@Test
	void aHostedApiNeverSendsAsTheExampleAddress() {
		assertThatThrownBy(() -> checkMail("preview", email(EmailProperties.Provider.SMTP,
				EmailProperties.Security.STARTTLS, "user", "Company", "hello@example.com"), HTTPS_LINKS)
			.check()).hasMessage("Unsafe preview configuration: EMAIL_FROM_ADDRESS must be set in preview (it is still "
					+ "the example)");
		assertThatCode(() -> checkMail("preview", GMAIL, HTTPS_LINKS).check()).doesNotThrowAnyException();
	}

	@Test
	void theEmailSettingsAreChecked() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			assertThat(validator.validate(GMAIL)).isEmpty();
			assertThat(validator.validate(FAKE_EMAIL)).isEmpty();
			var smtp = new EmailProperties.Smtp("", 0, null, "user", "", Duration.ofSeconds(1), Duration.ofSeconds(1));
			assertThat(validator.validate(new EmailProperties(EmailProperties.Provider.SMTP, "nobody", "x", "nobody",
					List.of("nobody"), null, null, smtp)))
				.extracting(v -> v.getMessage())
				.contains("EMAIL_PROVIDER=smtp needs SMTP_HOST", "SMTP_USERNAME and SMTP_PASSWORD go together",
						"EMAIL_FROM_ADDRESS must be an email address", "EMAIL_REPLY_TO must be an email address, or left out",
						"EMAIL_ALLOW_LIST holds addresses (a@example.com) or domains (@example.com)",
						"SMTP_PORT must be a port number", "SMTP_SECURITY must be starttls, tls or none");
			assertThat(validator.validate(new AppLinksProperties("https://www.example.com/", "partner", null))).hasSize(3);
		}
	}

	@Test
	void productionRefusesAnUnsafeCookieAndListsEveryProblem() {
		assertThatThrownBy(() -> check("production", "", false).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("AUTH_COOKIE_SECURE")
			.hasMessageContaining("AUTH_COOKIE_DOMAIN");
	}

	/**
	 * Everything else safe, production still refuses to start, and for this reason only: the
	 * shipping fake is the only carrier until the DHL account exists (D-49, D-68).
	 */
	@Test
	void productionWithEverythingElseSafeWaitsForTheCarrier() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("Unsafe production configuration: SHIPPING_CARRIER must be dhl in production (the fake books no "
					+ "parcel); DHL comes with its account");
	}

	@Test
	void productionRefusesTheFakeRatesButAllowsNone() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, R2, null, N8N, FX_FAKE).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("FX_PROVIDER");
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, R2, null, N8N, FX_NONE).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageNotContaining("FX_PROVIDER");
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
	void productionRefusesAStripeTestKey() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, R2, STRIPE_TEST).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("STRIPE_SECRET_KEY");
	}

	@Test
	void productionRefusesTheFakeAi() {
		assertThatThrownBy(() -> check("production", ".marocsphere.com", true, R2, null, FAKE_AI).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("AI_PROVIDER");
	}

	/** Without the AI (D-77), only what is missing for everybody still blocks the start: the carrier. */
	@Test
	void productionAllowsNoAi() {
		assertThatThrownBy(
				() -> check("production", ".marocsphere.com", true, R2, null, ai(AiProperties.Provider.NONE)).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("Unsafe production configuration: SHIPPING_CARRIER must be dhl in production (the fake books no "
					+ "parcel); DHL comes with its account");
	}

	/** With {@code AI_PROVIDER=none} the webhooks, the secret and the health address are not read, wrong or not. */
	@Test
	void noAiIgnoresTheSettingsOfN8n() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator()
				.validate(new AiProperties(AiProperties.Provider.NONE, "x", "x", "x", "x", Duration.ofSeconds(5),
						Duration.ofSeconds(60), Duration.ofSeconds(30))))
				.isEmpty();
		}
	}

	/** A preview is hosted like production but keeps every stand-in (D-73). */
	@Test
	void previewAllowsTheStandInsButNotLocalHosting() {
		assertThatCode(() -> new ProductionSafetyCheck(new AppProperties("preview"),
				new AuthCookieProperties(".marocsphere.com", true), R2, FAKE, FAKE_AI, FAKE_SHIPPING, FX_FAKE, FAKE_EMAIL,
				HTTPS_LINKS, NO_TRACKING).check())
			.doesNotThrowAnyException();
		assertThatThrownBy(() -> new ProductionSafetyCheck(new AppProperties("preview"), new AuthCookieProperties("", false),
				LOCAL, FAKE, FAKE_AI, FAKE_SHIPPING, FX_FAKE, FAKE_EMAIL, LOCAL_LINKS, NO_TRACKING).check())
			.isInstanceOf(IllegalStateException.class)
			.hasMessageStartingWith("Unsafe preview configuration: ")
			.hasMessageContaining("AUTH_COOKIE_SECURE must be true in preview")
			.hasMessageContaining("AUTH_COOKIE_DOMAIN")
			.hasMessageContaining("STORAGE_PROVIDER")
			.hasMessageContaining("STORAGE_PUBLIC_BASE_URL")
			.hasMessageContaining("SITE_URL")
			.hasMessageNotContaining("EMAIL_PROVIDER")
			.hasMessageNotContaining("PAYMENT_PROVIDER")
			.hasMessageNotContaining("SHIPPING_CARRIER");
	}

	/** A typo such as "prod" would otherwise skip every check above. */
	@Test
	void onlyTheFourKnownEnvironmentsAreAccepted() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			for (String ok : new String[] { "development", "test", "preview", "production" }) {
				assertThat(validator.validate(new AppProperties(ok))).as(ok).isEmpty();
			}
			for (String wrong : new String[] { "prod", "Production", "staging", "" }) {
				assertThat(validator.validate(new AppProperties(wrong))).as(wrong).isNotEmpty();
			}
		}
	}

	@Test
	void otherEnvironmentsMayUseALocalCookie() {
		assertThatCode(() -> new ProductionSafetyCheck(new AppProperties("development"),
				new AuthCookieProperties(null, false), LOCAL, FAKE, FAKE_AI, FAKE_SHIPPING, FX_FAKE, FAKE_EMAIL, LOCAL_LINKS,
				NO_TRACKING)
			.check())
			.doesNotThrowAnyException();
	}
}
