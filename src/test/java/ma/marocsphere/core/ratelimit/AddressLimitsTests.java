package ma.marocsphere.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import ma.marocsphere.support.TestUsers;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/** The limits counted per internet address (launch plan P1.10, D-82), as the proxy reports it. */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class AddressLimitsTests extends ApiTest {

	static final String VISITOR = "203.0.113.7";

	static final String OTHER = "198.51.100.9";

	static final String PRODUCTS = "/api/public/products";

	@Autowired
	MovingClock clock;

	@BeforeEach
	void now() {
		clock.reset();
	}

	/** Sent by the proxy (a private address) for this visitor; {@code null}: without its header. */
	ResultActions from(String forwardedFor, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		if (forwardedFor != null) {
			request.header("X-Forwarded-For", forwardedFor);
		}
		return mvc.perform(request);
	}

	ResultActions login(String address, String email, String password) throws Exception {
		return from(address, withJson(post("/api/auth/login"),
				"{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
	}

	/** Uses up the public limit of an address, 300 in a minute. */
	void useUpPublic(String address) throws Exception {
		for (int i = 0; i < 300; i++) {
			from(address, get("/api/public/landmarks/zones")).andExpect(status().isOk());
		}
	}

	@Test
	void thirtyLoginsInTenMinutesWhateverTheAccount() throws Exception {
		for (int i = 0; i < 30; i++) {
			login(VISITOR, "nobody" + i + "@example.test", "wrong-password").andExpect(status().isUnauthorized());
		}
		String email = user(Role.CLIENT).getEmail();
		clock.forward(Duration.ofMinutes(4));
		login(VISITOR, email, TestUsers.PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
			.andExpect(jsonPath("$.error.details.retryAfterSeconds").value(360))
			.andExpect(header().string("Retry-After", "360"));
		login(OTHER, email, TestUsers.PASSWORD).andExpect(status().isOk());

		clock.forward(Duration.ofMinutes(6));
		login(VISITOR, email, TestUsers.PASSWORD).andExpect(status().isOk());
	}

	@Test
	void tenSignUpsAnHour() throws Exception {
		for (int i = 0; i < 10; i++) {
			from(VISITOR, withJson(post("/api/auth/register"), "{}")).andExpect(status().isBadRequest());
		}
		from(VISITOR, withJson(post("/api/auth/register"), "{}")).andExpect(status().isTooManyRequests());
		from(OTHER, withJson(post("/api/auth/register"), "{}")).andExpect(status().isBadRequest());
		clock.forward(Duration.ofHours(1));
		from(VISITOR, withJson(post("/api/auth/register"), "{}")).andExpect(status().isBadRequest());
	}

	@Test
	void tenResetLinksAnHourAndThirtyTriesToUseOneInTenMinutes() throws Exception {
		String ask = "/api/auth/password-reset";
		for (int i = 0; i < 10; i++) {
			from(VISITOR, withJson(post(ask), "{\"email\":\"nobody" + i + "@example.test\"}")).andExpect(status().isOk());
		}
		from(VISITOR, withJson(post(ask), "{\"email\":\"nobody10@example.test\"}")).andExpect(status().isTooManyRequests());
		from(OTHER, withJson(post(ask), "{\"email\":\"nobody10@example.test\"}")).andExpect(status().isOk());

		String use = "{\"token\":\"a-guess\",\"newPassword\":\"a-good-password\"}";
		for (int i = 0; i < 30; i++) {
			from(VISITOR, withJson(post(ask + "/confirm"), use)).andExpect(status().isBadRequest());
		}
		from(VISITOR, withJson(post(ask + "/confirm"), use)).andExpect(status().isTooManyRequests());
		clock.forward(Duration.ofMinutes(10));
		from(VISITOR, withJson(post(ask + "/confirm"), use)).andExpect(status().isBadRequest());
	}

	@Test
	void thirtyConfirmationLinksInTenMinutes() throws Exception {
		String use = "/api/auth/email-verification/confirm";
		for (int i = 0; i < 30; i++) {
			from(VISITOR, withJson(post(use), "{\"token\":\"a-guess\"}")).andExpect(status().isBadRequest());
		}
		from(VISITOR, withJson(post(use), "{\"token\":\"a-guess\"}")).andExpect(status().isTooManyRequests());
		from(OTHER, withJson(post(use), "{\"token\":\"a-guess\"}")).andExpect(status().isBadRequest());
		// The link that changes an address is counted with them (P1.5).
		String bearer = TestUsers.bearer(jwt, user(Role.CLIENT));
		String change = "/api/account/email/confirm";
		from(VISITOR, withJson(post(change), "{\"token\":\"a-guess\"}").header("Authorization", bearer))
			.andExpect(status().isTooManyRequests());
		from(OTHER, withJson(post(change), "{\"token\":\"a-guess\"}").header("Authorization", bearer))
			.andExpect(status().isBadRequest());
		clock.forward(Duration.ofMinutes(10));
		from(VISITOR, withJson(post(use), "{\"token\":\"a-guess\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void threeHundredPublicSearchesAMinuteAllListsTogether() throws Exception {
		useUpPublic(VISITOR);
		from(VISITOR, get(PRODUCTS)).andExpect(status().isTooManyRequests());
		from(VISITOR, head(PRODUCTS)).andExpect(status().isTooManyRequests());
		from(VISITOR, get("/api/public/offerings/EXPERIENCE/" + new ObjectId() + "/slots"))
			.andExpect(status().isTooManyRequests());
		from(OTHER, get(PRODUCTS)).andExpect(status().isOk());
		// What every page needs, and one listing's page, stay open.
		from(VISITOR, get("/api/public/platform")).andExpect(status().isOk());
		from(VISITOR, get(PRODUCTS + "/" + new ObjectId())).andExpect(status().isNotFound());

		clock.forward(Duration.ofMinutes(1));
		from(VISITOR, get(PRODUCTS)).andExpect(status().isOk());
	}

	/** The last address is the one the proxy saw; the ones before come from the visitor. */
	@Test
	void aForgedHeaderChangesNothing() throws Exception {
		useUpPublic("192.0.2.1, " + VISITOR);
		from("192.0.2.2, " + VISITOR, get(PRODUCTS)).andExpect(status().isTooManyRequests());
		from("192.0.2.1", get(PRODUCTS)).andExpect(status().isOk());

		// Sent by a public address: no proxy of ours, so the header is not read.
		mvc.perform(get(PRODUCTS).header("X-Forwarded-For", OTHER).with(r -> {
			r.setRemoteAddr(VISITOR);
			return r;
		})).andExpect(status().isTooManyRequests());
	}

	@Test
	void anIpv6NetworkCountsAsOneVisitor() throws Exception {
		useUpPublic("2001:db8:1:2::1");
		from("2001:db8:1:2:ffff::9", get(PRODUCTS)).andExpect(status().isTooManyRequests());
		from("2001:db8:1:3::1", get(PRODUCTS)).andExpect(status().isOk());
	}

	/**
	 * The site's own server reads for every visitor over the private network, without the header; and a proxy that
	 * reports a private address does not know the visitor. Counting either would stop the site for everybody.
	 */
	@Test
	void callsThatNameNoVisitorAreNotCounted() throws Exception {
		useUpPublic(null);
		from(null, get(PRODUCTS)).andExpect(status().isOk());
		useUpPublic("172.18.0.1");
		from("172.18.0.1", get(PRODUCTS)).andExpect(status().isOk());
	}

	@Test
	void theDatabaseNeverHoldsTheAddress() throws Exception {
		from(VISITOR, get(PRODUCTS)).andExpect(status().isOk());
		login(VISITOR, "someone@example.test", "wrong-password").andExpect(status().isUnauthorized());
		for (String collection : new String[] { Collections.RATE_LIMITS, Collections.LOGIN_ATTEMPTS }) {
			assertThat(mongo.getCollection(collection).find()).as(collection).isNotEmpty()
				.allSatisfy(d -> assertThat(d.toJson()).doesNotContain(VISITOR).doesNotContain("someone"));
		}
	}

	/** A browser hides from the page every header the API does not name. */
	@Test
	void theAppsCanReadWhenToTryAgain() throws Exception {
		mvc.perform(get(PRODUCTS).header("Origin", "http://localhost:4200"))
			.andExpect(header().string("Access-Control-Expose-Headers", containsString("Retry-After")));
	}

	@Test
	void countsAreDeletedOnceTheirTimeIsOver() {
		for (String collection : new String[] { Collections.RATE_LIMITS, Collections.LOGIN_ATTEMPTS }) {
			assertThat(mongo.getCollection(collection).listIndexes()).as(collection)
				.anySatisfy(i -> {
					assertThat(i.get("key")).isEqualTo(new Document("expiresAt", 1));
					assertThat(((Number) i.get("expireAfterSeconds")).longValue()).isZero();
				});
		}
	}
}
