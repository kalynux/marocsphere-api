package ma.marocsphere.core.ai;

import java.time.Instant;
import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * What the platform asks of its AI services (3.9, D-62): the client assistant and the admin price
 * predictions. n8n workflows answer them ({@link N8nAiClient}); until they exist the fake does
 * ({@link FakeAiClient}), and {@link NoAiClient} stands where both are off. The wire format is {@code docs/n8n/N8N-CONTRACT.md}.
 *
 * <p>Each call answers or throws {@link Unavailable}: the services turn that into
 * {@code ASSISTANT_UNAVAILABLE} / {@code PRICING_UNAVAILABLE}.
 */
public interface AiClient {

	/** {@code fake}, {@code n8n} or {@code none}. */
	String name();

	AssistantReply assistant(AssistantRequest request);

	PricingReply pricing(PricingRequest request);

	/** Whether the AI side answers, for {@code /api/health/ready} (informational only). */
	Health health();

	/**
	 * One client message and the conversation so far (oldest first, without this message).
	 * {@code clientId} is the client profile's id: no name or email leaves the platform.
	 * {@code lastItinerary}: the last trip drafted in the conversation, as {@link AssistantReply#itinerary}
	 * gave it, or null; the history holds texts only.
	 */
	record AssistantRequest(String requestId, String conversationId, String clientId, String message,
			List<Turn> history, JsonNode lastItinerary) {
	}

	/** {@code role}: {@code user} or {@code assistant}. */
	record Turn(String role, String content, Instant at) {
	}

	/**
	 * {@code reply} is never blank. {@code itinerary}: an optional trip draft, in the shape of
	 * {@code POST /api/client/itineraries}; the assistant module checks it. {@code places}: where the
	 * places the reply speaks of stand, for the map; empty when there are none. {@code links}: what the site can
	 * open from the reply (D-210).
	 */
	record AssistantReply(String reply, List<String> sources, String intent, JsonNode itinerary, List<Place> places,
			List<String> products, List<Link> links) {
	}

	/**
	 * {@code kind}: a stop's kind, {@code GROUP}, {@code DEPARTURE} or {@code TRAVEL_GROUP}, with the id of the item;
	 * {@code PASSPORT}, with its number (D-217); or {@code PAGE}, with the code of one of the
	 * client's own pages ({@code BOOKINGS}).
	 */
	record Link(String kind, String refId) {
	}

	/**
	 * A point of the map. {@code kind}: a stop's kind, or {@code MAP} for a place of OpenStreetMap,
	 * which has no {@code refId} and is not {@code verified}. {@code day}: the itinerary's day, from 1,
	 * or null; the points of a day come in the order they are followed.
	 */
	record Place(String kind, String refId, String name, String city, double latitude, double longitude, Integer day,
			boolean verified) {
	}

	/**
	 * {@code referencePrice}: national reference price, in centimes of {@code currency}.
	 * {@code months}: {@code yyyy-MM}, in order.
	 */
	record PricingRequest(String requestId, String city, String category, String item, String tier,
			long referencePrice, String currency, List<String> months) {
	}

	/** One entry per month answered; a month left out has no prediction. */
	record PricingReply(List<Prediction> predictions) {
	}

	/** {@code price} in centimes; {@code confidence} 0 to 1. */
	record Prediction(String month, Long price, Double confidence, String region) {
	}

	enum Health {
		UP, DOWN, FAKE, NOT_CHECKED, OFF
	}

	/** The AI side could not be reached, failed, or answered something unreadable. */
	class Unavailable extends RuntimeException {

		public Unavailable(String message) {
			super(message);
		}

		public Unavailable(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
