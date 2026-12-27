package ma.marocsphere.core.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.modules.users.models.User;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

/** {@code AI_PROVIDER=none} (launch plan P1.14, D-77): the platform runs without the assistant and the predictions. */
@TestPropertySource(properties = "marocsphere.ai.provider=none")
@ExtendWith(OutputCaptureExtension.class)
class AiOffTests extends BookingApiTest {

	static final String ID = "a".repeat(24);

	record Route(String method, String path) {
	}

	static final List<Route> ASSISTANT = List.of(
			new Route("GET", "/api/client/assistant/conversations"),
			new Route("POST", "/api/client/assistant/conversations"),
			new Route("GET", "/api/client/assistant/conversations/" + ID),
			new Route("PATCH", "/api/client/assistant/conversations/" + ID),
			new Route("DELETE", "/api/client/assistant/conversations/" + ID),
			new Route("GET", "/api/client/assistant/conversations/" + ID + "/messages"),
			new Route("POST", "/api/client/assistant/chat"),
			new Route("POST", "/api/client/assistant/messages/" + ID + "/itinerary"));

	static final List<Route> PRICING = List.of(
			new Route("GET", "/api/admin/pricing/cities"),
			new Route("GET", "/api/admin/pricing/categories"),
			new Route("GET", "/api/admin/pricing/tiers"),
			new Route("GET", "/api/admin/pricing/evolution"));

	/** The request is empty on purpose: the off answer comes before its content is checked. */
	void refused(Route route, User as, int status, String code) throws Exception {
		call(request(HttpMethod.valueOf(route.method()), route.path()).contentType(MediaType.APPLICATION_JSON)
			.content("{}"), as)
			.andExpect(status().is(status))
			.andExpect(jsonPath("$.error.code").value(code));
	}

	@Test
	void everyAssistantRouteTellsAClientItIsOff(CapturedOutput log) throws Exception {
		User artisan = user(Role.ARTISAN);
		for (Route route : ASSISTANT) {
			refused(route, client, 503, "ASSISTANT_DISABLED");
			refused(route, null, 401, "AUTH_MISSING_TOKEN");
			refused(route, artisan, 403, "AUTH_FORBIDDEN");
		}
		// Off on purpose is no failure: an ERROR line would warn the owner at each call.
		assertThat(log.getAll()).doesNotContain("ASSISTANT_DISABLED on");
	}

	@Test
	void everyPricingRouteTellsTheStaffWhoMayReadItThatItIsOff(CapturedOutput log) throws Exception {
		User data = user(Role.ADMIN_DATA);
		User support = user(Role.SUPPORT);
		for (Route route : PRICING) {
			refused(route, data, 503, "PRICING_DISABLED");
			refused(route, null, 401, "AUTH_MISSING_TOKEN");
			refused(route, support, 403, "AUTH_FORBIDDEN");
			refused(route, client, 403, "AUTH_FORBIDDEN");
		}
		assertThat(log.getAll()).doesNotContain("PRICING_DISABLED on");
	}

	@Test
	void thePlatformSaysWhatIsOff() throws Exception {
		getAs(null, "/api/public/platform").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.disabled.length()").value(2))
			.andExpect(jsonPath("$.data.disabled[0]").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.disabled[1]").value("PRICE_PREDICTIONS"))
			.andExpect(jsonPath("$.data.simulated.length()").value(3))
			.andExpect(jsonPath("$.data.simulated[?(@ == 'ASSISTANT')]").isEmpty());
	}

	@Test
	void readinessShowsTheAiOffAndStaysUp() throws Exception {
		getAs(null, "/api/health/ready").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UP"))
			.andExpect(jsonPath("$.data.checks.ai").value("OFF"));
	}

	/** Itineraries, and the deletion of a closed account's conversations with the assistant. */
	@Test
	void theRestOfTheClientsSpaceStillWorks() throws Exception {
		postAs(client, "/api/client/itineraries", "{\"title\":\"My trip\",\"days\":[]}").andExpect(status().isCreated());
		getAs(client, "/api/client/itineraries").andExpect(status().isOk())
			.andExpect(jsonPath("$.meta.total").value(1));

		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		mongo.getCollection(Collections.ASSISTANT_CONVERSATIONS)
			.insertOne(new Document("clientId", new ObjectId(clientId)));
		mongo.getCollection(Collections.ASSISTANT_MESSAGES)
			.insertOne(new Document("clientId", new ObjectId(clientId)));
		deleteAs(user(Role.ADMIN), "/api/admin/clients/" + clientId).andExpect(status().isOk());
		assertThat(mongo.getCollection(Collections.ASSISTANT_CONVERSATIONS).countDocuments()).isZero();
		assertThat(mongo.getCollection(Collections.ASSISTANT_MESSAGES).countDocuments()).isZero();
	}
}
