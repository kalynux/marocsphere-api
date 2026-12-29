package ma.marocsphere.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import ma.marocsphere.TestcontainersConfiguration;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.artisans.models.Artisan;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.artisans.repositories.ArtisanRepository;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.repositories.ClientRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.support.ApiTest;
import ma.marocsphere.support.MovingClock;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The limits counted per account (launch plan P1.10, D-82). A call is counted before it is checked, so
 * most of these use a call that is refused: what matters is when 429 comes instead.
 */
@Import({ TestcontainersConfiguration.class, MovingClock.Config.class })
class AccountLimitsTests extends ApiTest {

	static final String MESSAGE = "{\"body\":\"Hello\"}";

	@Autowired
	MovingClock clock;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mapping;

	@Autowired
	ClientRepository clients;

	@Autowired
	RateLimiter limiter;

	@Autowired
	ArtisanRepository artisans;

	@BeforeEach
	void now() {
		clock.reset();
	}

	interface Call {
		ResultActions send() throws Exception;
	}

	/** {@code times} calls answered as usual, then 429, then as usual again once the period is over. */
	void limited(int times, Duration period, int usual, Call call) throws Exception {
		for (int i = 0; i < times; i++) {
			call.send().andExpect(status().is(usual));
		}
		call.send().andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
		clock.forward(period);
		call.send().andExpect(status().is(usual));
	}

	static String messages(String base) {
		return base + "/" + new ObjectId() + "/messages";
	}

	@Test
	void twentyMessagesAMinuteSupportIncluded() throws Exception {
		User client = user(Role.CLIENT);
		for (int i = 0; i < 10; i++) {
			postAs(client, messages("/api/account/support/conversations"), MESSAGE).andExpect(status().isNotFound());
			postAs(client, messages("/api/client/conversations"), MESSAGE).andExpect(status().isNotFound());
		}
		postAs(client, messages("/api/client/conversations"), MESSAGE).andExpect(status().isTooManyRequests());
		postAs(client, messages("/api/account/support/conversations"), MESSAGE)
			.andExpect(status().isTooManyRequests());
		// Reading goes on, and nobody else is slowed down.
		getAs(client, "/api/account/notifications").andExpect(status().isOk());
		User artisan = user(Role.ARTISAN);
		User guide = user(Role.GUIDE);
		limited(20, Duration.ofMinutes(1), 404,
				() -> postAs(artisan, messages("/api/artisan/conversations"), MESSAGE));
		limited(20, Duration.ofMinutes(1), 404,
				() -> postAs(guide, messages("/api/guide/conversations"), MESSAGE));
	}

	@Test
	void tenMessagesAMinuteToTheAssistantCountedApartFromTheOthers() throws Exception {
		User client = user(Role.CLIENT);
		for (int i = 0; i < 20; i++) {
			postAs(client, messages("/api/client/conversations"), MESSAGE).andExpect(status().isNotFound());
		}
		limited(10, Duration.ofMinutes(1), 400, () -> postAs(client, "/api/client/assistant/chat", "{}"));
		for (int i = 0; i < 9; i++) {
			postAs(client, "/api/client/assistant/chat", "{}").andExpect(status().isBadRequest());
		}
		postAs(client, "/api/client/assistant/chat", "{}").andExpect(status().isTooManyRequests());
		// Reading goes on.
		clients.save(new Client(client.getId()));
		getAs(client, "/api/client/assistant/conversations").andExpect(status().isOk());
	}

	@Test
	void tenAnswersADayFromTheAssistantAndOneClientDoesNotStopTheOthers() throws Exception {
		User client = user(Role.CLIENT);
		clients.save(new Client(client.getId()));
		String hello = "{\"message\":\"Hello\"}";
		for (int i = 0; i < 10; i++) {
			postAs(client, "/api/client/assistant/chat", hello).andExpect(status().isOk());
		}
		clock.forward(Duration.ofMinutes(1));
		postAs(client, "/api/client/assistant/chat", hello).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.details.retryAfterSeconds").value(org.hamcrest.Matchers.greaterThan(80_000)));
		User other = user(Role.CLIENT);
		clients.save(new Client(other.getId()));
		postAs(other, "/api/client/assistant/chat", hello).andExpect(status().isOk());
		clock.forward(Duration.ofDays(1));
		postAs(client, "/api/client/assistant/chat", hello).andExpect(status().isOk());
	}

	@Test
	void theAssistantRestsOnceItCostEnoughForTheDay() throws Exception {
		User client = user(Role.CLIENT);
		clients.save(new Client(client.getId()));
		try {
			while (true) {
				limiter.count(LimitedAction.ASSISTANT_TOTAL, "everybody");
			}
		}
		catch (RateLimitedException full) {
			// The day is used up.
		}
		postAs(client, "/api/client/assistant/chat", "{\"message\":\"Hello\"}").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("ASSISTANT_UNAVAILABLE"));
		clock.forward(Duration.ofDays(1));
		postAs(client, "/api/client/assistant/chat", "{\"message\":\"Hello\"}").andExpect(status().isOk());
	}

	@Test
	void supportAgentsAnswerWithoutLimit() throws Exception {
		User agent = user(Role.SUPPORT);
		for (int i = 0; i < 25; i++) {
			postAs(agent, messages("/api/support/conversations"), MESSAGE).andExpect(status().isNotFound());
		}
	}

	@Test
	void fiveNewSupportRequestsAnHourAndOpeningTheChatAgainIsFree() throws Exception {
		String mine = "/api/account/support/conversations";
		User client = user(Role.CLIENT);
		for (int i = 0; i < 5; i++) {
			postAs(client, mine, null).andExpect(status().isCreated());
			for (int again = 0; again < 3; again++) {
				postAs(client, mine, null).andExpect(status().isOk());
			}
			closeSupport();
		}
		postAs(client, mine, null).andExpect(status().isTooManyRequests());
		assertThat(mongo.getCollection(Collections.CONVERSATIONS).countDocuments()).isEqualTo(5);
		clock.forward(Duration.ofHours(1));
		postAs(client, mine, null).andExpect(status().isCreated());
	}

	@Test
	void thirtyNewConversationsAnHourAndFindingAnOldOneIsFree() throws Exception {
		User client = user(Role.CLIENT);
		clients.save(new Client(client.getId()));
		List<String> sellers = new ArrayList<>();
		for (int i = 0; i < 31; i++) {
			sellers.add(artisans.save(new Artisan(user(Role.ARTISAN).getId(), Craft.POTTERY, "Safi", null, false)).getId());
		}
		for (int i = 0; i < 30; i++) {
			writeTo(client, sellers.get(i)).andExpect(status().isCreated());
			writeTo(client, sellers.getFirst()).andExpect(status().isOk());
		}
		writeTo(client, sellers.getLast()).andExpect(status().isTooManyRequests());
		writeTo(client, sellers.getFirst()).andExpect(status().isOk());
		clock.forward(Duration.ofHours(1));
		writeTo(client, sellers.getLast()).andExpect(status().isCreated());
	}

	@Test
	void anArtisanTooStartsThirtyConversationsAnHour() throws Exception {
		User artisan = user(Role.ARTISAN);
		ObjectId artisanId = new ObjectId(
				artisans.save(new Artisan(artisan.getId(), Craft.POTTERY, "Safi", null, false)).getId());
		List<String> buyers = new ArrayList<>();
		for (int i = 0; i < 31; i++) {
			String buyer = clients.save(new Client(user(Role.CLIENT).getId())).getId();
			mongo.getCollection(Collections.RESERVATIONS)
				.insertOne(new Document("clientId", new ObjectId(buyer)).append("providerType", "ARTISAN")
					.append("providerId", artisanId).append("reference", "TEST-" + i));
			buyers.add(buyer);
		}
		for (int i = 0; i < 30; i++) {
			writeFirstTo(artisan, buyers.get(i)).andExpect(status().isCreated());
		}
		writeFirstTo(artisan, buyers.getLast()).andExpect(status().isTooManyRequests());
		writeFirstTo(artisan, buyers.getFirst()).andExpect(status().isOk());
		clock.forward(Duration.ofHours(1));
		writeFirstTo(artisan, buyers.getLast()).andExpect(status().isCreated());
	}

	ResultActions writeFirstTo(User artisan, String clientId) throws Exception {
		return postAs(artisan, "/api/artisan/conversations", "{\"clientId\":\"%s\"}".formatted(clientId));
	}

	ResultActions writeTo(User client, String artisanId) throws Exception {
		return postAs(client, "/api/client/conversations",
				"{\"providerType\":\"ARTISAN\",\"providerId\":\"%s\"}".formatted(artisanId));
	}

	/** As when an agent closes it. */
	void closeSupport() {
		mongo.getCollection(Collections.CONVERSATIONS)
			.updateMany(new Document(), new Document("$set", new Document("open", false)));
	}

	@Test
	void tenReviewsAnHourTheOneOfTheSiteIncluded() throws Exception {
		User client = user(Role.CLIENT);
		for (int i = 0; i < 9; i++) {
			postAs(client, "/api/client/reviews", "{}").andExpect(status().isBadRequest());
		}
		postAs(client, "/api/account/platform-review", "{}").andExpect(status().isBadRequest());
		postAs(client, "/api/client/reviews", "{}").andExpect(status().isTooManyRequests());
		clock.forward(Duration.ofHours(1));
		postAs(client, "/api/client/reviews", "{}").andExpect(status().isBadRequest());
	}

	@Test
	void tenReportsAnHour() throws Exception {
		User client = user(Role.CLIENT);
		for (int i = 0; i < 10; i++) {
			postAs(client, "/api/account/reports", "{}").andExpect(status().isBadRequest());
		}
		postAs(client, "/api/account/reports", "{}").andExpect(status().isTooManyRequests());
		clock.forward(Duration.ofHours(1));
		postAs(client, "/api/account/reports", "{}").andExpect(status().isBadRequest());
	}

	@Test
	void sixtyPhotosInTenMinutesNewOrReplaced() throws Exception {
		User artisan = user(Role.ARTISAN);
		String images = "/api/artisan/products/" + new ObjectId() + "/images";
		for (int i = 0; i < 30; i++) {
			upload(artisan, HttpMethod.POST, images).andExpect(status().isNotFound());
			upload(artisan, HttpMethod.PUT, images + "/x").andExpect(status().isNotFound());
		}
		upload(artisan, HttpMethod.POST, images).andExpect(status().isTooManyRequests());
		upload(artisan, HttpMethod.PUT, images + "/x").andExpect(status().isTooManyRequests());

		User guide = user(Role.GUIDE);
		limited(60, Duration.ofMinutes(10), 404,
				() -> upload(guide, HttpMethod.POST, "/api/guide/experiences/" + new ObjectId() + "/images"));
	}

	ResultActions upload(User as, HttpMethod method, String path) throws Exception {
		return call(multipart(method, path)
			.file(new MockMultipartFile("file", "a.png", "image/png", new byte[] { (byte) 0x89, 'P', 'N', 'G' })), as);
	}

	@Test
	void tenPasswordChangesAnHour() throws Exception {
		User admin = user(Role.ADMIN);
		limited(10, Duration.ofHours(1), 400, () -> putAs(admin, "/api/account/password",
				"{\"currentPassword\":\"wrong-password\",\"newPassword\":\"another-good-password\"}"));
	}

	/** A route renamed in its controller would lose its limit without a word. */
	@Test
	void everyLimitedRouteExists() {
		Set<String> routes = mapping.getHandlerMethods().keySet().stream()
			.flatMap(i -> i.getMethodsCondition().getMethods().stream()
				.flatMap(m -> i.getPatternValues().stream().map(p -> m + " " + p)))
			.collect(Collectors.toSet());
		assertThat(routes).containsAll(RouteLimits.ROUTES.keySet());
	}
}
