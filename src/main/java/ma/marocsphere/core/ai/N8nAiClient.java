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
import java.util.Set;
import java.util.regex.Pattern;

import ma.marocsphere.config.AiProperties;
import org.bson.types.ObjectId;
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

	public static final int MAX_PLACES = 60;

	public static final int MAX_PLACE_NAME = 200;

	public static final int MAX_PRODUCTS = 6;

	public static final int MAX_LINKS = 8;

	private static final Set<String> PLACE_KINDS = Set.of("LANDMARK", "EXPERIENCE", "ARTISAN", "GUIDE", "MAP");

	private static final Set<String> LINK_KINDS = Set.of("LANDMARK", "EXPERIENCE", "ARTISAN", "GUIDE", "COOPERATIVE", "GROUP",
			"DEPARTURE", "TRAVEL_GROUP");

	/** The number printed under the QR code of an object. */
	private static final Pattern PASSPORT_NUMBER = Pattern.compile("[1-9][0-9]{0,8}");

	/** The client's own pages a reply can open (D-210): a new one needs its button on the site. */
	private static final Set<String> PAGES = Set.of("BOOKINGS", "ORDERS", "CART", "FAVORITES", "MESSAGES", "SUPPORT",
			"ITINERARIES", "COMMUNITY", "POSTS", "PROFILE", "DEPARTURES", "MY_DEPARTURES", "TRAVEL_GROUPS", "COOPERATIVES",
			"PARTNERS");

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
				itinerary != null && itinerary.isObject() ? itinerary : null, places(root.get("places")),
				products(root.get("products")), links(root.get("links")));
	}

	/** Those that can be ones, each once: whether the item is on the site is read when it is shown. */
	private static List<Link> links(JsonNode list) {
		List<Link> out = new ArrayList<>();
		if (list == null || !list.isArray()) {
			return out;
		}
		for (JsonNode n : list) {
			String kind = text(n.get("kind"));
			String refId = text(n.get("refId"));
			if (kind == null || refId == null) {
				continue;
			}
			Link link = new Link(kind, refId);
			boolean known = switch (kind) {
				case "PAGE" -> PAGES.contains(refId);
				case "PASSPORT" -> PASSPORT_NUMBER.matcher(refId).matches();
				default -> LINK_KINDS.contains(kind) && ObjectId.isValid(refId);
			};
			if (known && out.size() < MAX_LINKS && !out.contains(link)) {
				out.add(link);
			}
		}
		return out;
	}

	/** The ids that can be ones, each once: whether the product is on the marketplace is read when it is shown. */
	private static List<String> products(JsonNode list) {
		List<String> out = new ArrayList<>();
		if (list == null || !list.isArray()) {
			return out;
		}
		for (JsonNode n : list) {
			String id = text(n);
			if (out.size() < MAX_PRODUCTS && id != null && ObjectId.isValid(id) && !out.contains(id)) {
				out.add(id);
			}
		}
		return out;
	}

	/** The readable points only: a wrong one is left out, never the reply. */
	private static List<Place> places(JsonNode list) {
		List<Place> out = new ArrayList<>();
		if (list == null || !list.isArray()) {
			return out;
		}
		for (JsonNode p : list) {
			String kind = text(p.get("kind"));
			String name = text(p.get("name"));
			String refId = text(p.get("refId"));
			JsonNode latitude = p.get("latitude");
			JsonNode longitude = p.get("longitude");
			if (out.size() == MAX_PLACES || kind == null || !PLACE_KINDS.contains(kind) || name == null || name.isBlank()
					|| (refId != null && refId.length() > 50) || latitude == null || !latitude.isNumber()
					|| longitude == null || !longitude.isNumber() || Math.abs(latitude.asDouble()) > 90
					|| Math.abs(longitude.asDouble()) > 180) {
				continue;
			}
			String city = text(p.get("city"));
			JsonNode day = p.get("day");
			JsonNode verified = p.get("verified");
			out.add(new Place(kind, refId, cut(name), city == null ? null : cut(city), latitude.asDouble(),
					longitude.asDouble(), day != null && day.isInt() && day.asInt() > 0 ? day.asInt() : null,
					verified != null && verified.isBoolean() && verified.asBoolean()));
		}
		return out;
	}

	private static String cut(String s) {
		return s.length() > MAX_PLACE_NAME ? s.substring(0, MAX_PLACE_NAME) : s;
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
