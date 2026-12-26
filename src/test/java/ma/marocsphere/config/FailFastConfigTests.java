package ma.marocsphere.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ma.marocsphere.MarocSphereApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** The app must refuse to start when a required variable is missing or unsafe. */
class FailFastConfigTests {

	private static void start(String... args) {
		new SpringApplicationBuilder(MarocSphereApplication.class).web(WebApplicationType.NONE)
			.run(args)
			.close();
	}

	private static final String MONGO = "--spring.mongodb.uri=mongodb://localhost:1/unused";
	private static final String CORS = "--marocsphere.cors.allowed-origins=http://localhost:4200";
	private static final String GOOD_SECRET = "--marocsphere.jwt.secret=0123456789abcdef0123456789abcdef";
	private static final String COMMISSION = "--marocsphere.commerce.commission-percent=5";
	private static final String KEY = "--marocsphere.encryption.key=" + "A".repeat(43) + "=";

	@Test
	void missingJwtSecretStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, COMMISSION, "--marocsphere.jwt.secret="))
			.rootCause().hasMessageContaining("JWT_SECRET must be set");
	}

	@Test
	void shortJwtSecretStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, COMMISSION, "--marocsphere.jwt.secret=too-short"))
			.rootCause().hasMessageContaining("at least 32 characters");
	}

	@Test
	void aLimitWrittenWrongStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, CORS, COMMISSION, KEY, "--marocsphere.limits.login=30 per hour"))
			.rootCause().hasMessageContaining("RATE_LIMIT_LOGIN must be written calls/time, such as 30/10m");
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, CORS, COMMISSION, KEY, "--marocsphere.limits.uploads="))
			.rootCause().hasMessageContaining("RATE_LIMIT_UPLOADS must be written calls/time");
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, CORS, COMMISSION, KEY, "--marocsphere.limits.login-delay.waits=0s,1m"))
			.rootCause().hasMessageContaining("LOGIN_WAITS must hold durations between 1 second and 23 hours");
	}

	/** A typo such as `prod` would otherwise start without any of production's checks (D-73). */
	@Test
	void unknownEnvironmentStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, GOOD_SECRET, CORS, COMMISSION, "--marocsphere.environment=prod"))
			.rootCause().hasMessageContaining("APP_ENV must be development, test, preview or production");
	}

	@Test
	void missingCorsOriginsStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, GOOD_SECRET, COMMISSION, "--marocsphere.cors.allowed-origins="))
			.rootCause().hasMessageContaining("CORS_ALLOWED_ORIGINS must be set");
	}

	@Test
	void wildcardCorsOriginStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, GOOD_SECRET, COMMISSION, "--marocsphere.cors.allowed-origins=*"))
			.rootCause().hasMessageContaining("exact origins, not *");
	}

	@Test
	void missingCommissionStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, GOOD_SECRET, "--marocsphere.commerce.commission-percent="))
			.rootCause().hasMessageContaining("PLATFORM_COMMISSION_PERCENT must be set");
	}

	@Test
	void commissionAbove100StopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, GOOD_SECRET, "--marocsphere.commerce.commission-percent=105"))
			.rootCause().hasMessageContaining("between 0 and 100");
	}

	@Test
	void negativeCommissionStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, GOOD_SECRET, "--marocsphere.commerce.commission-percent=-1"))
			.rootCause().hasMessageContaining("between 0 and 100");
	}

	@Test
	void n8nWithoutWebhooksStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, GOOD_SECRET, COMMISSION, "--marocsphere.ai.provider=n8n",
				"--marocsphere.ai.webhook-secret=" + "s".repeat(40)))
			.rootCause().hasMessageContaining("AI_ASSISTANT_WEBHOOK_URL");
	}

	@Test
	void n8nWithAShortSecretStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, KEY, CORS, GOOD_SECRET, COMMISSION, "--marocsphere.ai.provider=n8n",
				"--marocsphere.ai.assistant-webhook-url=http://n8n:5678/webhook/a",
				"--marocsphere.ai.pricing-webhook-url=http://n8n:5678/webhook/p", "--marocsphere.ai.webhook-secret=short"))
			.rootCause().hasMessageContaining("AI_WEBHOOK_SECRET");
	}

	@Test
	void missingEncryptionKeyStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, CORS, COMMISSION, "--marocsphere.encryption.key="))
			.rootCause().hasMessageContaining("DATA_ENCRYPTION_KEY must be set");
	}

	/** {@code change-me}, a sentence or a short key: only 32 bytes in base64 are a key. */
	@Test
	void malformedEncryptionKeysStopStartup() {
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, CORS, COMMISSION, "--marocsphere.encryption.key=change-me"))
			.rootCause().hasMessageContaining("DATA_ENCRYPTION_KEY must be 32 random bytes in base64");
		assertThatThrownBy(() -> start(MONGO, KEY, GOOD_SECRET, CORS, COMMISSION, "--marocsphere.encryption.old-keys=c2hvcnQ="))
			.rootCause().hasMessageContaining("DATA_ENCRYPTION_OLD_KEYS");
	}
}
