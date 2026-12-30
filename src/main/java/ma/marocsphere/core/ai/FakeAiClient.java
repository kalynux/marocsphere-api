package ma.marocsphere.core.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * {@code AI_PROVIDER=fake} (3.9): answers at once, calls nothing. The reply repeats the message,
 * so a frontend can be built before the n8n workflows exist. A message that mentions an itinerary
 * gets a small trip draft (notes only: the fake knows no landmark). Prices follow the reference
 * price, the tier and the season. {@code ProductionSafetyCheck} refuses it in production.
 */
public class FakeAiClient implements AiClient {

	private final ObjectMapper json;

	public FakeAiClient(ObjectMapper json) {
		this.json = json;
	}

	@Override
	public String name() {
		return "fake";
	}

	@Override
	public AssistantReply assistant(AssistantRequest request) {
		String text = "Fake assistant: you said \"" + request.message() + "\" (" + request.history().size()
				+ " earlier messages in this conversation).";
		String lower = request.message().toLowerCase(Locale.ROOT);
		boolean trip = lower.contains("itinerary") || lower.contains("itin\u00e9raire") || lower.contains("itineraire");
		return new AssistantReply(text, List.of("fake"), trip ? "itinerary" : "fake", trip ? draft() : null, List.of(),
				List.of(), List.of());
	}

	private JsonNode draft() {
		ObjectNode root = json.createObjectNode();
		root.put("title", "Fake trip");
		ArrayNode days = root.putArray("days");
		for (String city : List.of("Marrakech", "Essaouira")) {
			ObjectNode day = days.addObject();
			day.put("city", city);
			ObjectNode stop = day.putArray("stops").addObject();
			stop.put("kind", "NOTE");
			stop.put("title", "Walk around " + city);
			stop.put("time", "10:00");
		}
		return root;
	}

	@Override
	public PricingReply pricing(PricingRequest request) {
		double tier = "Luxury".equals(request.tier()) ? 2.5 : 1.0;
		double city = 0.8 + Math.floorMod(request.city().hashCode(), 40) / 100.0;
		List<Prediction> out = new ArrayList<>();
		for (String month : request.months()) {
			int m = Integer.parseInt(month.substring(5, 7));
			double season = 1 + 0.15 * Math.sin((m - 4) * Math.PI / 6);
			out.add(new Prediction(month, Math.round(request.referencePrice() * tier * city * season), 0.5,
					"Fake region"));
		}
		return new PricingReply(out);
	}

	@Override
	public Health health() {
		return Health.FAKE;
	}
}
