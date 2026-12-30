package ma.marocsphere.modules.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.BookingApiTest;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.modules.catalog.models.Product;
import ma.marocsphere.modules.community.models.InterestGroup;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * {@code AI_PROVIDER=n8n} against a stand-in for the workflows (3.9, D-62): what the API sends,
 * how it reads the answers, and what a failure does. The contract is
 * {@code docs/n8n/N8N-CONTRACT.md}.
 */
class N8nWebhookTests extends BookingApiTest {

	static final String SECRET = "s".repeat(40);

	static final HttpServer SERVER;

	/** What each path answers next: status and body. */
	static final Map<String, Object[]> ANSWERS = new ConcurrentHashMap<>();

	static final List<Map<String, String>> RECEIVED = java.util.Collections.synchronizedList(new ArrayList<>());

	static {
		try {
			SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
		for (String path : List.of("/webhook/assistant", "/webhook/pricing", "/healthz")) {
			SERVER.createContext(path, N8nWebhookTests::answer);
		}
		SERVER.start();
	}

	static void answer(HttpExchange ex) throws IOException {
		String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		RECEIVED.add(Map.of("path", ex.getRequestURI().getPath(), "body", body,
				"secret", String.valueOf(ex.getRequestHeaders().getFirst("X-Webhook-Secret")),
				"length", String.valueOf(ex.getRequestHeaders().getFirst("Content-Length"))));
		Object[] a = ANSWERS.getOrDefault(ex.getRequestURI().getPath(), new Object[] { 200, "{}" });
		byte[] out = ((String) a[1]).getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders((Integer) a[0], out.length);
		ex.getResponseBody().write(out);
		ex.close();
	}

	@DynamicPropertySource
	static void n8n(DynamicPropertyRegistry registry) {
		String base = "http://127.0.0.1:" + SERVER.getAddress().getPort();
		registry.add("marocsphere.ai.provider", () -> "n8n");
		registry.add("marocsphere.ai.assistant-webhook-url", () -> base + "/webhook/assistant");
		registry.add("marocsphere.ai.pricing-webhook-url", () -> base + "/webhook/pricing");
		registry.add("marocsphere.ai.health-url", () -> base + "/healthz");
		registry.add("marocsphere.ai.webhook-secret", () -> SECRET);
	}

	@AfterAll
	static void stop() {
		SERVER.stop(0);
	}

	@BeforeEach
	void reset() {
		ANSWERS.clear();
		RECEIVED.clear();
	}

	Map<String, String> last(String path) {
		synchronized (RECEIVED) {
			return RECEIVED.stream().filter(r -> r.get("path").equals(path)).reduce((a, b) -> b).orElseThrow();
		}
	}

	@Test
	void theAssistantWorkflowGetsTheConversationAndItsReplyIsKept() throws Exception {
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"Visit the Bahia palace.","sources":["guide.pdf", 3, ""],"intent":"recommendation"}""" });
		String id = read(postAs(client, "/api/client/assistant/chat", "{\"message\":\"Ideas for Marrakech?\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reply.body").value("Visit the Bahia palace."))
			.andExpect(jsonPath("$.data.reply.sources.length()").value(1))
			.andExpect(jsonPath("$.data.reply.intent").value("recommendation")), "$.data.conversation.id");
		Map<String, String> sent = last("/webhook/assistant");
		assertThat(sent.get("secret")).isEqualTo(SECRET);
		assertThat(sent.get("length")).isNotEqualTo("null");
		String clientId = clients.findByUserId(client.getId()).orElseThrow().getId();
		assertThat((String) JsonPath.read(sent.get("body"), "$.conversationId")).isEqualTo(id);
		assertThat((String) JsonPath.read(sent.get("body"), "$.clientId")).isEqualTo(clientId);
		assertThat((String) JsonPath.read(sent.get("body"), "$.message")).isEqualTo("Ideas for Marrakech?");
		assertThat((List<?>) JsonPath.read(sent.get("body"), "$.history")).isEmpty();
		assertThat((Object) JsonPath.read(sent.get("body"), "$.lastItinerary")).isNull();
		assertThat(sent.get("body")).doesNotContain(client.getEmail());

		// A one-item array (n8n "all incoming items") is read as that item; a draft comes with it.
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				[{"reply":"Here is a plan.","itinerary":{"title":"Two days","days":[{"city":"Marrakech",
				 "stops":[{"kind":"LANDMARK","refId":"%s","time":"09:00"},{"kind":"NOTE","title":"Tea"}]}]}}]"""
			.formatted("a".repeat(24)) });
		postAs(client, "/api/client/assistant/chat", "{\"conversationId\":\"" + id + "\",\"message\":\"A plan?\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reply.body").value("Here is a plan."))
			.andExpect(jsonPath("$.data.reply.itinerary.days[0].stops.length()").value(2));
		String body = last("/webhook/assistant").get("body");
		assertThat((List<String>) JsonPath.read(body, "$.history[*].role")).containsExactly("user", "assistant");
		assertThat((List<String>) JsonPath.read(body, "$.history[*].content"))
			.containsExactly("Ideas for Marrakech?", "Visit the Bahia palace.");
		assertThat((Object) JsonPath.read(body, "$.lastItinerary")).isNull();

		// The draft is saved through the itinerary rules: a stop at no landmark is refused then.
		String replyId = read(getAs(client, "/api/client/assistant/conversations/" + id + "/messages"), "$.data[3].id");
		postAs(client, "/api/client/assistant/messages/" + replyId + "/itinerary", "")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.details.fields['days[0].stops[0].refId']").exists());

		// A draft the builder would not accept in shape is dropped; the reply stays.
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"Bad plan.","itinerary":{"days":[{"stops":[{"kind":"CASTLE"}]}]}}""" });
		postAs(client, "/api/client/assistant/chat", "{\"conversationId\":\"" + id + "\",\"message\":\"Again\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reply.itinerary").doesNotExist());

		// The last draft goes with the next messages, also after a reply without one.
		for (int i = 0; i < 2; i++) {
			body = last("/webhook/assistant").get("body");
			assertThat((String) JsonPath.read(body, "$.lastItinerary.title")).isEqualTo("Two days");
			assertThat((String) JsonPath.read(body, "$.lastItinerary.days[0].stops[0].refId")).isEqualTo("a".repeat(24));
			assertThat((String) JsonPath.read(body, "$.lastItinerary.days[0].stops[0].time")).isEqualTo("09:00");
			postAs(client, "/api/client/assistant/chat", "{\"conversationId\":\"" + id + "\",\"message\":\"Change day 1\"}")
				.andExpect(status().isOk());
		}
	}

	@Test
	void thePlacesOfTheReplyAreKeptForTheMap() throws Exception {
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"Two places.","places":[
				 {"kind":"LANDMARK","refId":"%s","name":"Bahia","city":"Marrakech","latitude":31.6216,"longitude":-7.9821,"day":1,"verified":true},
				 {"kind":"MAP","name":"Change 1","city":"Marrakech","latitude":31.62,"longitude":-7.98,"day":null},
				 {"kind":"MAP","name":"Nowhere","latitude":"31","longitude":-7.98},
				 {"kind":"MAP","name":"Too far","latitude":131.0,"longitude":-7.98},
				 {"kind":"CASTLE","name":"Unknown","latitude":31.0,"longitude":-7.98}, 7]}"""
			.formatted("a".repeat(24)) });
		String id = read(postAs(client, "/api/client/assistant/chat", "{\"message\":\"Where?\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.message.places").isEmpty())
			.andExpect(jsonPath("$.data.reply.places.length()").value(2)), "$.data.conversation.id");
		getAs(client, "/api/client/assistant/conversations/" + id + "/messages")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[1].places[0].name").value("Bahia"))
			.andExpect(jsonPath("$.data[1].places[0].latitude").value(31.6216))
			.andExpect(jsonPath("$.data[1].places[0].day").value(1))
			.andExpect(jsonPath("$.data[1].places[0].verified").value(true))
			.andExpect(jsonPath("$.data[1].places[1].kind").value("MAP"))
			.andExpect(jsonPath("$.data[1].places[1].verified").value(false));
	}

	/** An old conversation must not keep showing a workshop its artisan took off the map. */
	@Test
	void aPartnersPointFollowsTheirProfile() throws Exception {
		String artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"Two people.","places":[
				 {"kind":"ARTISAN","refId":"%s","name":"Fatima","city":"Safi","latitude":32.3,"longitude":-9.2,"day":1,"verified":true},
				 {"kind":"GUIDE","refId":"%s","name":"Hassan","city":"Marrakech","latitude":31.6,"longitude":-7.9,"day":1,"verified":true}]}"""
			.formatted(artisanId, guideId) });
		String point = "{\"latitude\":32.3022,\"longitude\":-9.2366,\"directions\":\"Blue door\",\"hours\":\"9-18\",\"shown\":%s}";
		putAs(artisan, "/api/artisan/visit-point", point.formatted(true)).andExpect(status().isOk());

		// The guide shows no point, whatever the workflow says.
		String id = read(postAs(client, "/api/client/assistant/chat", "{\"message\":\"Who?\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.reply.places.length()").value(1))
			.andExpect(jsonPath("$.data.reply.places[0].latitude").value(32.3022))
			.andExpect(jsonPath("$.data.reply.places[0].directions").value("Blue door"))
			.andExpect(jsonPath("$.data.reply.places[0].hours").value("9-18")), "$.data.conversation.id");

		putAs(artisan, "/api/artisan/visit-point", point.formatted(false)).andExpect(status().isOk());
		getAs(client, "/api/client/assistant/conversations/" + id + "/messages").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[1].places.length()").value(0));
	}

	/** The site shows a card with today's price: never one that left the marketplace, nor an id the workflow made up. */
	@Test
	void theProductsOfTheReplyAreShownAsTheyAreNow() throws Exception {
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"A workshop.","products":["%s","%s","%s","not-an-id",7]}"""
			.formatted(productId, "a".repeat(24), productId) });
		String id = read(postAs(client, "/api/client/assistant/chat", "{\"message\":\"What to buy?\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.message.products").isEmpty())
			.andExpect(jsonPath("$.data.reply.products.length()").value(1))
			.andExpect(jsonPath("$.data.reply.products[0].id").value(productId))
			.andExpect(jsonPath("$.data.reply.products[0].name").value("Tajine workshop"))
			.andExpect(jsonPath("$.data.reply.products[0].artisan.city").value("Safi")), "$.data.conversation.id");

		Product product = products.findById(productId).orElseThrow();
		product.setStatus(PublicationStatus.DRAFT);
		products.save(product);
		getAs(client, "/api/client/assistant/conversations/" + id + "/messages").andExpect(status().isOk())
			.andExpect(jsonPath("$.data[1].products.length()").value(0));
	}

	/** A button must open something: never an item that left the site, nor a page the site does not have. */
	@Test
	void theLinksOfTheReplyAreShownAsTheyAreNow() throws Exception {
		String artisanId = artisans.findByUserId(artisan.getId()).orElseThrow().getId();
		String groupId = read(getAs(null, "/api/public/community/groups/food").andExpect(status().isOk()), "$.data.id");
		ANSWERS.put("/webhook/assistant", new Object[] { 200, """
				{"reply":"Join and book.","links":[{"kind":"PAGE","refId":"BOOKINGS"},{"kind":"PAGE","refId":"ADMIN"},
				 {"kind":"GROUP","refId":"%s"},{"kind":"GUIDE","refId":"%s"},{"kind":"ARTISAN","refId":"%s"},
				 {"kind":"ARTISAN","refId":"%s"},{"kind":"LANDMARK","refId":"%s"},{"kind":"CASTLE","refId":"%s"},
				 {"kind":"GROUP","refId":"food"},{"kind":"PAGE"}, 7,
				 {"kind":"PAGE","refId":"MY_DEPARTURES"},{"kind":"DEPARTURE","refId":"food"},{"kind":"PASSPORT","refId":"0"},{"kind":"PASSPORT","refId":"99"}]}"""
			.formatted(groupId, guideId, artisanId, artisanId, "a".repeat(24), guideId) });
		String id = read(postAs(client, "/api/client/assistant/chat", "{\"message\":\"With whom?\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.message.links").isEmpty())
			.andExpect(jsonPath("$.data.reply.links.length()").value(5))
			.andExpect(jsonPath("$.data.reply.links[0].refId").value("BOOKINGS"))
			.andExpect(jsonPath("$.data.reply.links[1].group.slug").value("food"))
			.andExpect(jsonPath("$.data.reply.links[2].kind").value("GUIDE"))
			.andExpect(jsonPath("$.data.reply.links[2].name").isNotEmpty())
			.andExpect(jsonPath("$.data.reply.links[3].refId").value(artisanId))
			.andExpect(jsonPath("$.data.reply.links[4].refId").value("MY_DEPARTURES")), "$.data.conversation.id");

		mongo.updateFirst(Query.query(Criteria.where("slug").is("food")), Update.update("archivedAt", Instant.now()),
				InterestGroup.class);
		try {
			getAs(client, "/api/client/assistant/conversations/" + id + "/messages").andExpect(status().isOk())
				.andExpect(jsonPath("$.data[1].links.length()").value(4));
		}
		finally {
			mongo.updateFirst(Query.query(Criteria.where("slug").is("food")), new Update().unset("archivedAt"),
					InterestGroup.class);
		}
	}

	@Test
	void aFailingWorkflowSavesNothing() throws Exception {
		for (Object[] answer : List.of(new Object[] { 500, "{\"message\":\"boom\"}" }, new Object[] { 200, "not json" },
				new Object[] { 200, "{\"reply\":\"  \"}" }, new Object[] { 200, "[1,2]" })) {
			ANSWERS.put("/webhook/assistant", answer);
			postAs(client, "/api/client/assistant/chat", "{\"message\":\"Hi\"}")
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.error.code").value("ASSISTANT_UNAVAILABLE"));
		}
		assertThat(mongo.getCollection(Collections.ASSISTANT_CONVERSATIONS).countDocuments()).isZero();
		assertThat(mongo.getCollection(Collections.ASSISTANT_MESSAGES).countDocuments()).isZero();
	}

	@Test
	void thePricingWorkflowGetsEveryMonthAtOnce() throws Exception {
		ANSWERS.put("/webhook/pricing", new Object[] { 200, """
				{"predictions":[{"month":"2027-01","price":13050.4,"confidence":0.82,"region":"Marrakech-Safi"},
				 {"month":"2027-03","price":14100,"confidence":0.8}]}""" });
		getAs(user(Role.ADMIN_DATA), "/api/admin/pricing/evolution?city=Marrakech&category=Hebergement"
				+ "&item=Hotel (3 stars)&from=2027-01&to=2027-03")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.months[0].price").value(13050))
			.andExpect(jsonPath("$.data.months[0].region").value("Marrakech-Safi"))
			.andExpect(jsonPath("$.data.months[1].month").value("2027-02"))
			.andExpect(jsonPath("$.data.months[1].price").doesNotExist())
			.andExpect(jsonPath("$.data.months[2].price").value(14100));
		Map<String, String> sent = last("/webhook/pricing");
		assertThat(sent.get("secret")).isEqualTo(SECRET);
		assertThat((List<String>) JsonPath.read(sent.get("body"), "$.months")).containsExactly("2027-01", "2027-02",
				"2027-03");
		assertThat((String) JsonPath.read(sent.get("body"), "$.item")).isEqualTo("Hotel (3 stars)");
		assertThat((Integer) JsonPath.read(sent.get("body"), "$.referencePrice")).isEqualTo(12000);
		assertThat((String) JsonPath.read(sent.get("body"), "$.tier")).isEqualTo("Standard");

		ANSWERS.put("/webhook/pricing", new Object[] { 502, "" });
		getAs(user(Role.ADMIN), "/api/admin/pricing/evolution?city=Marrakech&category=Hebergement"
				+ "&item=Hotel (3 stars)&from=2027-01&to=2027-03")
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("PRICING_UNAVAILABLE"));
	}

	@Test
	void readinessShowsTheWorkflowsWithoutDependingOnThem() throws Exception {
		getAs(null, "/api/health/ready").andExpect(status().isOk()).andExpect(jsonPath("$.data.checks.ai").value("UP"));
		ANSWERS.put("/healthz", new Object[] { 503, "{}" });
		getAs(null, "/api/health/ready").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("UP"))
			.andExpect(jsonPath("$.data.checks.ai").value("DOWN"));
	}
}
