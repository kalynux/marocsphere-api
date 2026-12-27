package ma.marocsphere.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.auth.TokenBlacklistService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The skeleton's contract: envelopes, error codes, request ids, role rules, health. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ApiSkeletonTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JwtService jwt;

	@Autowired
	TokenBlacklistService blacklist;

	@Autowired
	UserRepository users;

	@Autowired
	PasswordEncoder passwords;

	/** Tokens are only accepted for a real, enabled account (3.1). */
	private final Map<Role, User> accounts = new EnumMap<>(Role.class);

	private User account(Role role) {
		return accounts.computeIfAbsent(role, r -> TestUsers.create(users, passwords, r));
	}

	private String bearer(Role role) {
		return TestUsers.bearer(jwt, account(role));
	}

	// ── Health ───────────────────────────────────────────────────────────────

	@Test
	void liveIsUpAndCarriesARequestId() throws Exception {
		mvc.perform(get("/api/health/live"))
			.andExpect(status().isOk())
			.andExpect(header().string(RequestIdFilter.HEADER, notNullValue()))
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.status").value("UP"))
			.andExpect(jsonPath("$.meta").doesNotExist())
			.andExpect(jsonPath("$.message").doesNotExist());
	}

	@Test
	void readyPingsMongo() throws Exception {
		mvc.perform(get("/api/health/ready"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UP"))
			.andExpect(jsonPath("$.data.checks.mongo").value("UP"));
	}

	@Test
	void incomingRequestIdIsReused() throws Exception {
		mvc.perform(get("/api/health/live").header(RequestIdFilter.HEADER, "abc-123"))
			.andExpect(header().string(RequestIdFilter.HEADER, "abc-123"));
	}

	@Test
	void unsafeRequestIdIsReplaced() throws Exception {
		mvc.perform(get("/api/health/live").header(RequestIdFilter.HEADER, "<script>"))
			.andExpect(header().string(RequestIdFilter.HEADER, not("<script>")));
	}

	// ── Error envelope ───────────────────────────────────────────────────────

	@Test
	void validationErrorListsTheFields() throws Exception {
		mvc.perform(post("/api/public/_test/echo").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.requestId").isNotEmpty())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.statusCode").value(400))
			.andExpect(jsonPath("$.error.details.fields.name").exists())
			.andExpect(jsonPath("$.error.details.fields.email").exists());
	}

	@Test
	void validBodyGetsTheSuccessEnvelopeWithMessage() throws Exception {
		mvc.perform(post("/api/public/_test/echo").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"Amina\",\"email\":\"amina@example.com\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.name").value("Amina"))
			.andExpect(jsonPath("$.message").value("echoed"));
	}

	@Test
	void malformedJsonIsRequestMalformed() throws Exception {
		mvc.perform(post("/api/public/_test/echo").contentType(MediaType.APPLICATION_JSON).content("{nope"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
	}

	@Test
	void appExceptionKeepsItsCodeMessageAndDetails() throws Exception {
		mvc.perform(get("/api/public/_test/conflict"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CONFLICT"))
			.andExpect(jsonPath("$.error.message").value("Slot already booked"))
			.andExpect(jsonPath("$.error.details.slotId").value("s1"));
	}

	@Test
	void unexpectedErrorDoesNotLeakDetails() throws Exception {
		mvc.perform(get("/api/public/_test/boom"))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.error.code").value("INTERNAL_SERVER_ERROR"))
			.andExpect(content().string(not(containsString("internal detail"))));
	}

	@Test
	void unknownPublicRouteIsNotFound() throws Exception {
		mvc.perform(get("/api/public/does-not-exist"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
	}

	@Test
	void wrongMethodIsMethodNotAllowed() throws Exception {
		mvc.perform(post("/api/health/live"))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
	}

	// ── Security ─────────────────────────────────────────────────────────────

	@Test
	void protectedRouteWithoutTokenIs401MissingToken() throws Exception {
		mvc.perform(get("/api/client/_test/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.requestId").isNotEmpty())
			.andExpect(jsonPath("$.error.code").value("AUTH_MISSING_TOKEN"));
	}

	@Test
	void garbageTokenIs401Invalid() throws Exception {
		mvc.perform(get("/api/client/_test/me").header("Authorization", "Bearer not.a.jwt"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_INVALID"));
	}

	@Test
	void expiredTokenIs401Expired() throws Exception {
		String old = jwt.issue("user-1", Role.CLIENT, Instant.now().minus(Duration.ofDays(2))).value();
		mvc.perform(get("/api/client/_test/me").header("Authorization", "Bearer " + old))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_EXPIRED"));
	}

	@Test
	void revokedTokenIs401Revoked() throws Exception {
		JwtService.IssuedToken token = jwt.issue("user-1", Role.CLIENT);
		blacklist.revoke(token.jti(), token.expiresAt());
		mvc.perform(get("/api/client/_test/me").header("Authorization", "Bearer " + token.value()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
	}

	@Test
	void rightRoleReachesTheControllerWithTheUserFromTheToken() throws Exception {
		mvc.perform(get("/api/client/_test/me").header("Authorization", bearer(Role.CLIENT)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.userId").value(account(Role.CLIENT).getId()))
			.andExpect(jsonPath("$.data.role").value("CLIENT"));
	}

	@Test
	void wrongRoleIs403Forbidden() throws Exception {
		mvc.perform(get("/api/client/_test/me").header("Authorization", bearer(Role.ARTISAN)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
	}

	@Test
	void methodLevelRoleIsEnforcedInsideTheAdminPrefix() throws Exception {
		mvc.perform(get("/api/admin/_test/admin-only").header("Authorization", bearer(Role.ADMIN_DATA)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_FORBIDDEN"));
		mvc.perform(get("/api/admin/_test/admin-only").header("Authorization", bearer(Role.ADMIN)))
			.andExpect(status().isOk());
	}

	@Test
	void routesOutsideTheKnownPrefixesAreRefused() throws Exception {
		mvc.perform(get("/api/anything-else").header("Authorization", bearer(Role.ADMIN)))
			.andExpect(status().isForbidden());
		mvc.perform(get("/api/anything-else"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void publicRoutesIgnoreAStaleToken() throws Exception {
		mvc.perform(get("/api/health/live").header("Authorization", "Bearer expired.or.garbage"))
			.andExpect(status().isOk());
	}

	@Test
	void corsPreflightFromAnAllowedOrigin() throws Exception {
		mvc.perform(options("/api/client/_test/me")
			.header("Origin", "http://localhost:4200")
			.header("Access-Control-Request-Method", "GET")
			.header("Access-Control-Request-Headers", "Authorization"))
			.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"))
			// The browsers send the session cookie (D-40).
			.andExpect(header().string("Access-Control-Allow-Credentials", "true"));
	}

	@Test
	void corsPreflightFromAnUnknownOriginIsRejected() throws Exception {
		mvc.perform(options("/api/client/_test/me")
			.header("Origin", "https://evil.example")
			.header("Access-Control-Request-Method", "GET"))
			.andExpect(status().isForbidden());
	}

	/** The test profile runs every stand-in, as a laptop and a preview do (D-73). */
	@Test
	void platformSaysWhatIsSimulated() throws Exception {
		mvc.perform(get("/api/public/platform"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.environment").value("test"))
			.andExpect(jsonPath("$.data.simulated.length()").value(4))
			.andExpect(jsonPath("$.data.simulated[0]").value("PAYMENTS"))
			.andExpect(jsonPath("$.data.simulated[1]").value("SHIPPING"))
			.andExpect(jsonPath("$.data.simulated[2]").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.simulated[3]").value("EXCHANGE_RATES"))
			.andExpect(jsonPath("$.data.disabled").isEmpty());
	}
}
