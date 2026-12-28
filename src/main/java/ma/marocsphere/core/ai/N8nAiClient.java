package ma.marocsphere.core.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.marocsphere.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code AI_PROVIDER=n8n} (3.9, D-62): one POST per call to the workflow's webhook, JSON both
 * ways, the shared secret in {@code X-Webhook-Secret}. The body is sent with its length (never
 * chunked) and a workflow answering a one-item array is read as that item, so either n8n
 * "Respond to Webhook" setting works. Contract: {@code docs/n8n/N8N-CONTRACT.md}.
 */
public class N8nAiClient implements AiClient {

	public static final String SECRET_HEADER = "X-Webhook-Secret";

	public static final int MAX_SOURCES = 20;

	public static final int MAX_SOURCE_LENGTH = 500;

	public static final int MAX_REPLY_LENGTH = 20_000;

	private static final Logger log = LoggerFactory.getLogger(N8nAiClient.class);

	private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(2);

	private final AiProperties props;
	private final ObjectMapper json;
	private final HttpClient http;

	public N8nAiClient(AiProperties props, ObjectMapper json) {
		this.props = props;
		this.json = json;
		this.http = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(props.connectTimeout())
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();
	}

	@Override
	public String name() {
		return "n8n";
	}

	@Override
	public AssistantReply assistant(AssistantRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("requestId", request.requestId());
		body.put("conversationId", request.conversationId());
		body.put("clientId", request.clientId());
		body.put("message", request.message());
		body.put("history", request.history().stream().map(t -> {
			Map<String, Object> turn = new LinkedHashMap<>();
			turn.put("role", t.role());
			turn.put("content", t.content());
			turn.put("at", t.at() == null ? null : t.at().toString());
			return turn;
		}).toList());
		body.put("lastItinerary", request.lastItinerary());
		JsonNode root = post("assistant", props.assistantWebhookUrl(), request.requestId(), body,
				props.assistantTimeout());
		String reply = text(root.get("reply"));
		if (reply == null || reply.isBlank()) {
			throw new Unavailable("The assistant workflow answered without a reply");
		}
		if (reply.length() > MAX_REPLY_LENGTH) {
			reply = reply.substring(0, MAX_REPLY_LENGTH);
		}
		List<String> sources = new ArrayList<>();
		JsonNode s = root.get("sources");
		if (s != null && s.isArray()) {
			for (JsonNode n : s) {
				String v = text(n);
				if (v != null && !v.isBlank() && sources.size() < MAX_SOURCES) {
					sources.add(v.length() > MAX_SOURCE_LENGTH ? v.substring(0, MAX_SOURCE_LENGTH) : v);
				}
			}
		}
		String intent = text(root.get("intent"));
		if (intent != null && intent.length() > 100) {
			intent = intent.substring(0, 100);
		}
		JsonNode itinerary = root.get("itinerary");
		return new AssistantReply(reply, sources, intent == null || intent.isBlank() ? null : intent,
				itinerary != null && itinerary.isObject() ? itinerary : null);
	}

	@Override
	public PricingReply pricing(PricingRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("requestId", request.requestId());
		body.put("city", request.city());
		body.put("category", request.category());
		body.put("item", request.item());
		body.put("tier", request.tier());
		body.put("referencePrice", request.referencePrice());
		body.put("currency", request.currency());
		body.put("months", request.months());
		JsonNode root = post("pricing", props.pricingWebhookUrl(), request.requestId(), body,
				props.pricingTimeout());
		JsonNode list = root.get("predictions");
		if (list == null || !list.isArray()) {
			throw new Unavailable("The pricing workflow answered without predictions");
		}
		List<Prediction> out = new ArrayList<>();
		for (JsonNode p : list) {
			String month = text(p.get("month"));
			if (month == null) {
				continue;
			}
			JsonNode price = p.get("price");
			JsonNode confidence = p.get("confidence");
			out.add(new Prediction(month, price != null && price.isNumber() ? Math.round(price.asDouble()) : null,
					confidence != null && confidence.isNumber() ? confidence.asDouble() : null, text(p.get("region"))));
		}
		return new PricingReply(out);
	}

	@Override
	public Health health() {
		if (!props.hasHealthUrl()) {
			return Health.NOT_CHECKED;
		}
		try {
			HttpResponse<Void> res = http.send(HttpRequest.newBuilder(URI.create(props.healthUrl()))
				.timeout(HEALTH_TIMEOUT)
				.GET()
				.build(), HttpResponse.BodyHandlers.discarding());
			return res.statusCode() / 100 == 2 ? Health.UP : Health.DOWN;
		}
		catch (IOException | RuntimeException ex) {
			return Health.DOWN;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return Health.DOWN;
		}
	}

	private JsonNode post(String what, String url, String requestId, Object body, Duration timeout) {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
			.timeout(timeout)
			.header("Content-Type", "application/json")
			.header("Accept", "application/json")
			.header(SECRET_HEADER, props.webhookSecret())
			.header("X-Request-Id", requestId)
			.POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)))
			.build();
		HttpResponse<byte[]> res;
		try {
			res = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
		}
		catch (IOException ex) {
			log.warn("The {} workflow could not be reached: {}", what, ex.toString());
			throw new Unavailable("The " + what + " workflow could not be reached", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new Unavailable("Interrupted while waiting for the " + what + " workflow", ex);
		}
		if (res.statusCode() / 100 != 2) {
			log.warn("The {} workflow answered HTTP {}", what, res.statusCode());
			throw new Unavailable("The " + what + " workflow answered HTTP " + res.statusCode());
		}
		JsonNode root;
		try {
			root = json.readTree(res.body());
		}
		catch (JacksonException ex) {
			log.warn("The {} workflow answered something that is not JSON", what);
			throw new Unavailable("The " + what + " workflow answered something that is not JSON", ex);
		}
		if (root != null && root.isArray() && root.size() == 1) {
			root = root.get(0);
		}
		if (root == null || !root.isObject()) {
			throw new Unavailable("The " + what + " workflow answered something that is not a JSON object");
		}
		return root;
	}

	private static String text(JsonNode n) {
		return n != null && n.isString() ? n.asString() : null;
	}
}
