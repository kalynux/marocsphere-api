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

	@Test
	void missingJwtSecretStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, CORS, "--marocsphere.jwt.secret="))
			.rootCause().hasMessageContaining("JWT_SECRET must be set");
	}

	@Test
	void shortJwtSecretStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, CORS, "--marocsphere.jwt.secret=too-short"))
			.rootCause().hasMessageContaining("at least 32 characters");
	}

	@Test
	void missingCorsOriginsStopsStartup() {
		assertThatThrownBy(() -> start(MONGO, GOOD_SECRET, "--marocsphere.cors.allowed-origins="))
			.rootCause().hasMessageContaining("CORS_ALLOWED_ORIGINS must be set");
	}
}
