package ma.marocsphere.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.Cookie;
import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.config.AuthCookieProperties;
import ma.marocsphere.core.auth.JwtService;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.database.MigrationRunner;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.modules.users.services.UserService;
import ma.marocsphere.support.TestUsers;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** Sign-up, login, logout, {@code /api/account/me}, and when a session ends (3.1). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthControllerTests {

	static final String PASSWORD = "a-good-password";

	@Autowired
	MockMvc mvc;

	@Autowired
	MongoTemplate mongo;

	@Autowired
	MigrationRunner migrations;

	@Autowired
	UserRepository users;

	@Autowired
	ClientRepository clients;

	@Autowired
	UserService userService;

	@Autowired
	PasswordEncoder passwords;

	@Autowired
	JwtService jwt;

	@BeforeEach
	void freshDatabase() {
		mongo.getDb().drop();
		assertThat(migrations.up(false).ok()).isTrue();
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	static String client(String email) {
		return """
				{"email":"%s","password":"%s","firstName":"Sara","lastName":"Alami",
				 "nationality":"FR","preferredLanguage":"fr","role":"CLIENT"}""".formatted(email, PASSWORD);
	}

	static String artisan(String email, String artisanJson) {
		return """
				{"email":"%s","password":"%s","firstName":"Nadia","lastName":"Berrada","role":"ARTISAN",
				 "artisan":%s}""".formatted(email, PASSWORD, artisanJson);
	}

	ResultActions register(String json) throws Exception {
		return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json));
	}

	ResultActions login(String email, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
	}

	/** The session cookie a response set, as the browser would send it back. */
	static Cookie sessionOf(MvcResult result) {
		Cookie cookie = result.getResponse().getCookie(AuthCookieProperties.NAME);
		assertThat(cookie).as("session cookie").isNotNull();
		return new Cookie(AuthCookieProperties.NAME, cookie.getValue());
	}

	Document rawUser(String email) {
		return mongo.getCollection(Collections.USERS).find(new Document("email", email)).first();
	}

	// ── Sign-up ──────────────────────────────────────────────────────────────

	@Test
	void clientSignUpCreatesTheProfileAndSignsIn() throws Exception {
		MvcResult result = register(client("Sara@Example.com"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.user.email").value("sara@example.com"))
			.andExpect(jsonPath("$.data.user.role").value("CLIENT"))
			.andExpect(jsonPath("$.data.user.profileId").isNotEmpty())
			.andExpect(jsonPath("$.data.user.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.data.expiresAt").isNotEmpty())
			.andExpect(jsonPath("$.data.token").doesNotExist())
			.andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
			.andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(startsWith(AuthCookieProperties.NAME + "="),
					containsString("HttpOnly"), containsString("Secure"), containsString("SameSite=Lax"),
					containsString("Path=/"), containsString("Max-Age=3600"), not(containsString("Domain=")))))
			.andReturn();

		Document user = rawUser("sara@example.com");
		assertThat(user.get("_id")).isInstanceOf(ObjectId.class);
		assertThat(user.getString("passwordHash")).startsWith("$2").isNotEqualTo(PASSWORD);
		assertThat(user.getString("status")).isEqualTo("ENABLED");
		assertThat(user.get("createdAt")).isNotNull();
		Document profile = mongo.getCollection(Collections.CLIENTS).find(new Document("userId", user.get("_id"))).first();
		assertThat(profile).as("client profile with userId stored as ObjectId").isNotNull();

		mvc.perform(get("/api/account/me").cookie(sessionOf(result)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(user.getObjectId("_id").toHexString()))
			.andExpect(jsonPath("$.data.profileId").value(profile.getObjectId("_id").toHexString()));
	}

	@Test
	void artisanTypingANewCooperativeCreatesItOnceForEveryone() throws Exception {
		register(artisan("a1@example.com",
				"{\"craftCategory\":\"POTTERY\",\"city\":\"Safi\",\"cooperativeName\":\"Coopérative  Al Fakhar\"}"))
			.andExpect(status().isCreated());
		register(artisan("a2@example.com", "{\"craftCategory\":\"POTTERY\",\"cooperativeName\":\"cooperative al-fakhar\"}"))
			.andExpect(status().isCreated());

		List<Document> coops = mongo.getCollection(Collections.COOPERATIVES).find().into(new java.util.ArrayList<>());
		assertThat(coops).hasSize(1);
		Document coop = coops.getFirst();
		assertThat(coop.getString("name")).isEqualTo("Coopérative Al Fakhar");
		assertThat(coop.getString("city")).isEqualTo("Safi");
		assertThat(coop.get("createdByUserId")).isEqualTo(rawUser("a1@example.com").get("_id"));

		List<Document> artisans = mongo.getCollection(Collections.ARTISANS).find().into(new java.util.ArrayList<>());
		assertThat(artisans).hasSize(2).allSatisfy(a -> {
			assertThat(a.get("cooperativeId")).isEqualTo(coop.get("_id"));
			assertThat(a.getBoolean("independent")).isFalse();
		});
	}

	@Test
	void artisanPicksAnExistingCooperativeById() throws Exception {
		ObjectId coop = new ObjectId();
		mongo.getCollection(Collections.COOPERATIVES)
			.insertOne(new Document("_id", coop).append("name", "Zellige Fès").append("nameKey", "zelligefes"));

		register(artisan("a3@example.com", "{\"craftCategory\":\"ZELLIGE\",\"cooperativeId\":\"%s\"}".formatted(coop)))
			.andExpect(status().isCreated());

		Document artisan = mongo.getCollection(Collections.ARTISANS).find().first();
		assertThat(artisan.get("cooperativeId")).isEqualTo(coop);
	}

	@Test
	void artisanWithNoCooperativeIsIndependent() throws Exception {
		register(artisan("a4@example.com", "{\"craftCategory\":\"LEATHERWORK\",\"exportEligible\":true}"))
			.andExpect(status().isCreated());

		Document artisan = mongo.getCollection(Collections.ARTISANS).find().first();
		assertThat(artisan.get("cooperativeId")).isNull();
		assertThat(artisan.getBoolean("independent")).isTrue();
		assertThat(artisan.getBoolean("exportEligible")).isTrue();
	}

	@Test
	void artisanCooperativeMistakesAreValidationErrors() throws Exception {
		register(artisan("a5@example.com", "{\"craftCategory\":\"LEATHERWORK\",\"cooperativeId\":\"%s\"}".formatted(new ObjectId())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields['artisan.cooperativeId']").exists());
		register(artisan("a5@example.com",
				"{\"craftCategory\":\"LEATHERWORK\",\"cooperativeId\":\"%s\",\"cooperativeName\":\"X\"}".formatted(new ObjectId())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['artisan.cooperativeName']").exists());
		register(artisan("a5@example.com", "{\"craftCategory\":\"LEATHERWORK\",\"cooperativeName\":\"  !!  \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['artisan.cooperativeName']").exists());
		register(artisan("a5@example.com", "{\"cooperativeName\":\"X\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['artisan.craftCategory']").exists());
		register("""
				{"email":"a5@example.com","password":"%s","firstName":"N","lastName":"B","role":"ARTISAN"}"""
			.formatted(PASSWORD))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.artisan").exists());

		assertThat(users.existsByEmail("a5@example.com")).as("no account left behind").isFalse();
	}

	@Test
	void guideSignUpStartsUncertifiedAndHidden() throws Exception {
		register("""
				{"email":"g1@example.com","password":"%s","firstName":"Ali","lastName":"Naciri","role":"GUIDE",
				 "guide":{"city":"Fès","languages":["fr","en"]}}""".formatted(PASSWORD))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.user.role").value("GUIDE"));

		Document guide = mongo.getCollection(Collections.GUIDES).find().first();
		assertThat(guide.getString("city")).isEqualTo("Fès");
		assertThat(guide.getList("languages", String.class)).containsExactly("fr", "en");
		assertThat(guide.getString("certificationStatus")).isEqualTo("PENDING");
		assertThat(guide.getBoolean("available")).isFalse();
		assertThat(guide.get("privateTour", Document.class).getBoolean("enabled")).isFalse();
	}

	@Test
	void onlyClientsArtisansAndGuidesCanSignUp() throws Exception {
		for (Role role : List.of(Role.ADMIN, Role.ADMIN_DATA, Role.SUPPORT, Role.DMC)) {
			register(client("x-" + role + "@example.com").replace("\"CLIENT\"", "\"" + role + "\""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("AUTH_ROLE_NOT_ALLOWED"));
		}
		register(client("x@example.com").replace("\"CLIENT\"", "\"OWNER\""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUEST_MALFORMED"));
		assertThat(users.count()).isZero();
	}

	@Test
	void anEmailCanOnlyBeUsedOnceWhateverItsCase() throws Exception {
		register(client("dup@example.com")).andExpect(status().isCreated());
		register(client("DUP@Example.com"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("AUTH_EMAIL_TAKEN"));
		assertThat(users.count()).isEqualTo(1);
		assertThat(clients.count()).isEqualTo(1);
	}

	@Test
	void signUpValidatesTheFields() throws Exception {
		register("""
				{"email":"not-an-email","password":"short","firstName":"","lastName":"B","role":"CLIENT",
				 "preferredLanguage":"French"}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.details.fields.email").exists())
			.andExpect(jsonPath("$.error.details.fields.password").exists())
			.andExpect(jsonPath("$.error.details.fields.firstName").exists())
			.andExpect(jsonPath("$.error.details.fields.preferredLanguage").exists());
		// 40 characters but 80 bytes: BCrypt would silently ignore the end.
		register(client("long@example.com").replace(PASSWORD, "é".repeat(40)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields.password").value("Password must be at most 72 bytes"));
	}

	// ── Login ────────────────────────────────────────────────────────────────

	@Test
	void loginSetsTheCookieAndRecordsTheTime() throws Exception {
		User user = TestUsers.create(users, passwords, Role.ARTISAN);
		MvcResult result = login(user.getEmail().toUpperCase(), TestUsers.PASSWORD)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.id").value(user.getId()))
			.andExpect(jsonPath("$.data.user.role").value("ARTISAN"))
			.andExpect(jsonPath("$.data.token").doesNotExist())
			.andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(containsString("HttpOnly"), containsString("SameSite=Lax"))))
			.andReturn();

		assertThat(users.findById(user.getId()).orElseThrow().getLastLoginAt()).isNotNull();
		mvc.perform(get("/api/account/me").cookie(sessionOf(result)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.role").value("ARTISAN"))
			// No artisan profile was created for this test account.
			.andExpect(jsonPath("$.data.profileId").doesNotExist());
	}

	@Test
	void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
		User user = TestUsers.create(users, passwords, Role.CLIENT);
		login(user.getEmail(), "wrong-password")
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_INVALID_CREDENTIALS"))
			.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
		login("nobody@example.com", "wrong-password")
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_INVALID_CREDENTIALS"));
	}

	@Test
	void suspendedAccountsAndDmcsCannotSignIn() throws Exception {
		User suspended = TestUsers.create(users, passwords, Role.CLIENT);
		suspended.setStatus(UserStatus.SUSPENDED);
		users.save(suspended);
		login(suspended.getEmail(), TestUsers.PASSWORD)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_ACCOUNT_SUSPENDED"));
		// …but only with the right password: a wrong one does not reveal the status.
		login(suspended.getEmail(), "wrong-password").andExpect(status().isUnauthorized());

		User dmc = TestUsers.create(users, passwords, Role.DMC);
		login(dmc.getEmail(), TestUsers.PASSWORD)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_ROLE_NO_DASHBOARD"));
	}

	@Test
	void aStaleCookieNeverBlocksSigningIn() throws Exception {
		User user = TestUsers.create(users, passwords, Role.CLIENT);
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.cookie(new Cookie(AuthCookieProperties.NAME, "expired.or.garbage"))
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.getEmail(), TestUsers.PASSWORD)))
			.andExpect(status().isOk());
	}

	// ── Session ──────────────────────────────────────────────────────────────

	@Test
	void meWorksWithTheBearerHeaderToo() throws Exception {
		User user = TestUsers.create(users, passwords, Role.SUPPORT);
		mvc.perform(get("/api/account/me").header(HttpHeaders.AUTHORIZATION, TestUsers.bearer(jwt, user)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.email").value(user.getEmail()));
		mvc.perform(get("/api/account/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_MISSING_TOKEN"));
	}

	@Test
	void logoutEndsTheSessionAndClearsTheCookie() throws Exception {
		User user = TestUsers.create(users, passwords, Role.CLIENT);
		Cookie session = sessionOf(login(user.getEmail(), TestUsers.PASSWORD).andReturn());

		mvc.perform(post("/api/auth/logout").cookie(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Signed out"))
			.andExpect(header().string(HttpHeaders.SET_COOKIE,
					allOf(startsWith(AuthCookieProperties.NAME + "=;"), containsString("Max-Age=0"))));

		mvc.perform(get("/api/account/me").cookie(session))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
	}

	@Test
	void logoutWithoutASessionStillSucceeds() throws Exception {
		mvc.perform(post("/api/auth/logout")).andExpect(status().isOk());
		mvc.perform(post("/api/auth/logout").cookie(new Cookie(AuthCookieProperties.NAME, "garbage")))
			.andExpect(status().isOk());
	}

	@Test
	void suspendingAnAccountEndsItsSessionsAtOnce() throws Exception {
		User user = TestUsers.create(users, passwords, Role.GUIDE);
		Cookie session = sessionOf(login(user.getEmail(), TestUsers.PASSWORD).andReturn());
		mvc.perform(get("/api/account/me").cookie(session)).andExpect(status().isOk());

		user.setStatus(UserStatus.SUSPENDED);
		users.save(user);

		mvc.perform(get("/api/account/me").cookie(session))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
	}

	@Test
	void changingThePasswordEndsOlderSessionsOnly() throws Exception {
		User user = TestUsers.create(users, passwords, Role.CLIENT);
		Instant changed = Instant.now();
		String before = jwt.issue(user.getId(), Role.CLIENT, changed.minusSeconds(60)).value();
		user.setPasswordChangedAt(changed);
		users.save(user);
		String after = jwt.issue(user.getId(), Role.CLIENT, changed).value();

		mvc.perform(get("/api/account/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + before))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
		mvc.perform(get("/api/account/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + after))
			.andExpect(status().isOk());
	}

	@Test
	void aTokenForAnAccountThatDoesNotExistIsRefused() throws Exception {
		mvc.perform(get("/api/account/me")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(new ObjectId().toHexString(), Role.ADMIN).value()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
	}

	// ── Close and anonymise (D-38) ───────────────────────────────────────────

	@Test
	void closingAnAccountRemovesThePersonButKeepsTheIds() throws Exception {
		MvcResult result = register(client("leaving@example.com")).andExpect(status().isCreated()).andReturn();
		Cookie session = sessionOf(result);
		User user = users.findByEmail("leaving@example.com").orElseThrow();
		Client profile = clients.findByUserId(user.getId()).orElseThrow();
		profile.setAddresses(List.of(new Address(new ObjectId().toHexString(), "Sara Alami", "+33 6", "1 rue X",
				null, "Paris", "75001", "FR", true)));
		clients.save(profile);

		userService.closeAndAnonymise(user.getId());

		User closed = users.findById(user.getId()).orElseThrow();
		assertThat(closed.getStatus()).isEqualTo(UserStatus.CLOSED);
		assertThat(closed.getClosedAt()).isNotNull();
		assertThat(closed.getEmail()).isEqualTo("closed+" + user.getId() + "@closed.invalid");
		assertThat(closed.getFirstName()).isNull();
		assertThat(closed.getLastName()).isNull();
		assertThat(closed.getNationality()).isNull();
		assertThat(closed.getPasswordHash()).isNull();
		Client closedProfile = clients.findById(profile.getId()).orElseThrow();
		assertThat(closedProfile.getAddresses()).isEmpty();
		assertThat(closedProfile.getUserId()).isEqualTo(user.getId());

		mvc.perform(get("/api/account/me").cookie(session))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("AUTH_TOKEN_REVOKED"));
		login("leaving@example.com", PASSWORD).andExpect(status().isUnauthorized());
		// The address is free again.
		register(client("leaving@example.com")).andExpect(status().isCreated());
	}

	// ── Indexes (M0002) ──────────────────────────────────────────────────────

	@Test
	void theAccountIndexesExist() {
		assertThat(mongo.indexOps(Collections.USERS).getIndexInfo())
			.anySatisfy(i -> {
				assertThat(i.getName()).isEqualTo("email_unique");
				assertThat(i.isUnique()).isTrue();
			})
			.anySatisfy(i -> assertThat(i.getName()).isEqualTo("role_status_createdAt"));
		for (String profiles : List.of(Collections.CLIENTS, Collections.ARTISANS, Collections.GUIDES, Collections.DMCS,
				Collections.SUPPORT_AGENTS)) {
			assertThat(mongo.indexOps(profiles).getIndexInfo()).as(profiles)
				.anySatisfy(i -> {
					assertThat(i.getName()).isEqualTo("userId_unique");
					assertThat(i.isUnique()).isTrue();
				});
		}
		assertThat(mongo.indexOps(Collections.COOPERATIVES).getIndexInfo())
			.anySatisfy(i -> assertThat(i.getName()).isEqualTo("nameKey_unique"));
	}
}
