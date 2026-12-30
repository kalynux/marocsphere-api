package ma.marocsphere.modules.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.whatsapp.services.WhatsAppSignature;
import ma.marocsphere.support.ApiTest;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The assistant on WhatsApp (D-217) against a stand-in for WAHA: it answers, and only answers. */
class WhatsAppTests extends ApiTest {

	static final String SECRET = "w".repeat(40);

	static final String PERSON = "212600000001@c.us";

	static final BlockingQueue<String> SENT = new LinkedBlockingQueue<>();

	static final HttpServer WAHA;

	static {
		try {
			WAHA = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
		WAHA.createContext("/api/sendText", ex -> {
			SENT.add(ex.getRequestHeaders().getFirst("X-Api-Key") + " "
					+ new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			ex.sendResponseHeaders(201, -1);
			ex.close();
		});
		WAHA.start();
	}

	@DynamicPropertySource
	static void whatsapp(DynamicPropertyRegistry registry) {
		registry.add("marocsphere.whatsapp.enabled", () -> "true");
		registry.add("marocsphere.whatsapp.url", () -> "http://127.0.0.1:" + WAHA.getAddress().getPort());
		registry.add("marocsphere.whatsapp.api-key", () -> "the-key");
		registry.add("marocsphere.whatsapp.webhook-secret", () -> SECRET);
		registry.add("marocsphere.limits.assistant-day", () -> "3/1d");
	}

	@AfterAll
	static void stop() {
		WAHA.stop(0);
	}

	@BeforeEach
	void reset() {
		SENT.clear();
	}

	int number;

	String event(String chat, String body, boolean ours, String source, Instant at) {
		return """
				{"event":"message.any","session":"default","payload":{"id":"m%d","timestamp":%d,"from":"%s","to":"%s","fromMe":%s,"source":"%s","body":"%s"}}"""
			.formatted(++number, at.getEpochSecond(), ours ? "me@c.us" : chat, ours ? chat : "me@c.us", ours, source, body);
	}

	void tell(String event) throws Exception {
		mvc.perform(post("/api/webhooks/whatsapp").contentType(MediaType.APPLICATION_JSON)
			.content(event)
			.header("X-Webhook-Hmac", WhatsAppSignature.of(event, SECRET))).andExpect(status().isOk());
	}

	void write(String body) throws Exception {
		tell(event(PERSON, body, false, "app", Instant.now()));
	}

	/** What was sent to the person next. */
	String answer() throws InterruptedException {
		String sent = SENT.poll(10, TimeUnit.SECONDS);
		assertThat(sent).as("an answer").isNotNull().startsWith("the-key ");
		String body = sent.substring("the-key ".length());
		assertThat(JsonPath.<String>read(body, "$.chatId")).isEqualTo(PERSON);
		return JsonPath.read(body, "$.text");
	}

	void nothingMore() throws InterruptedException {
		assertThat(SENT.poll(700, TimeUnit.MILLISECONDS)).isNull();
	}

	@Test
	void itAnswersWithTheConversationSaysWhatItIsOnceAndKeepsNoNumber() throws Exception {
		String first = event(PERSON, "Bonjour", false, "app", Instant.now());
		tell(first);
		assertThat(answer()).contains("Bonjour").contains("assistante automatique (IA)");
		tell(first);
		nothingMore();
		write("Et demain ?");
		assertThat(answer()).contains("2 earlier messages").doesNotContain("assistante automatique");
		Document kept = mongo.getCollection(Collections.WHATSAPP_CHATS).find().first();
		assertThat(kept.toJson()).doesNotContain("212600000001");
		assertThat(kept.getDate("expiresAt").toInstant()).isBefore(Instant.now().plus(Duration.ofHours(25)));
	}

	@Test
	void anUnsignedCallAGroupAnOldMessageAndItsOwnWordsAreLeftAlone() throws Exception {
		mvc.perform(post("/api/webhooks/whatsapp").contentType(MediaType.APPLICATION_JSON)
			.content(event(PERSON, "Bonjour", false, "app", Instant.now()))
			.header("X-Webhook-Hmac", "00")).andExpect(status().isForbidden());
		tell(event("1203630@g.us", "Bonjour", false, "app", Instant.now()));
		tell(event("status@broadcast", "Bonjour", false, "app", Instant.now()));
		tell(event(PERSON, "Bonjour", false, "app", Instant.now().minus(Duration.ofHours(2))));
		tell(event(PERSON, "Une réponse", true, "api", Instant.now()));
		nothingMore();
	}

	@Test
	void aWordStopsItACallToThePersonOrTheTeamOnThePhoneMakesItSilent() throws Exception {
		write("Bonjour");
		answer();
		write("HUMAIN");
		assertThat(answer()).contains("Une personne de l’équipe");
		write("Vous êtes là ?");
		nothingMore();
		write("start");
		assertThat(answer()).contains("Me revoilà");
		tell(event(PERSON, "Bonjour, ici Sara", true, "app", Instant.now()));
		write("Merci Sara");
		nothingMore();
		write("Stop");
		assertThat(answer()).contains("je ne réponds plus");
		write("Bonjour");
		write("stop");
		nothingMore();
		Document kept = mongo.getCollection(Collections.WHATSAPP_CHATS).find().first();
		assertThat(kept.get("turns")).isNull();
	}

	@Test
	void pastItsDayItSaysSoOnceAndAPhotoIsAskedInWordsOnce() throws Exception {
		write("");
		assertThat(answer()).contains("messages écrits");
		write("");
		nothingMore();
		for (String question : List.of("un", "deux", "trois")) {
			write(question);
			assertThat(answer()).contains(question);
		}
		write("quatre");
		assertThat(answer()).contains("Je ne peux pas répondre maintenant");
		write("cinq");
		nothingMore();
	}
}
