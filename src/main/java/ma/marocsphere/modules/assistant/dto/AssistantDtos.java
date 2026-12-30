package ma.marocsphere.modules.assistant.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.modules.assistant.models.AssistantConversation;
import ma.marocsphere.modules.assistant.models.AssistantMessage;
import ma.marocsphere.modules.assistant.models.MessageRole;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.community.dto.CommunityDtos;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;

/** What {@code /api/client/assistant} reads and answers (3.9, inventory #12–16, #31, #104). */
public final class AssistantDtos {

	private AssistantDtos() {
	}

	public static final int MAX_MESSAGE_LENGTH = 4000;

	public static final int MAX_TITLE_LENGTH = 120;

	/** {@code title} optional: without it the first message names the conversation. */
	public record CreateRequest(
			@Size(max = MAX_TITLE_LENGTH, message = "title is at most 120 characters") String title) {
	}

	public record RenameRequest(
			@NotBlank(message = "title is required") @Size(max = MAX_TITLE_LENGTH, message = "title is at most 120 characters") String title) {
	}

	/** Without {@code conversationId} a new conversation starts with this message. */
	public record ChatRequest(String conversationId,
			@NotBlank(message = "message is required") @Size(max = MAX_MESSAGE_LENGTH, message = "message is at most 4000 characters") String message) {
	}

	/** {@code title} null: not named yet (show "New conversation"). */
	public record ConversationView(String id, String title, int messageCount, Instant lastMessageAt,
			String lastMessagePreview, Instant createdAt) {

		public static ConversationView of(AssistantConversation c) {
			return new ConversationView(c.getId(), c.getTitle(), c.getMessageCount(), c.getLastMessageAt(),
					c.getLastMessagePreview(), c.getCreatedAt());
		}
	}

	/**
	 * A point of the map as it is now. An artisan or a guide decides where travellers may come: their point is read
	 * from their profile each time, with {@code directions} and {@code hours}, and leaves the old replies with it.
	 */
	public record PlaceView(String kind, String refId, String name, String city, double latitude, double longitude,
			Integer day, boolean verified, String directions, String hours) {

		public static PlaceView of(AiClient.Place p) {
			return new PlaceView(p.kind(), p.refId(), p.name(), p.city(), p.latitude(), p.longitude(), p.day(),
					p.verified(), null, null);
		}

		public static PlaceView of(AiClient.Place p, VisitPoint.Public at) {
			return new PlaceView(p.kind(), p.refId(), p.name(), p.city(), at.latitude(), at.longitude(), p.day(),
					p.verified(), at.directions(), at.hours());
		}
	}

	/**
	 * What the site can open from a reply, as it is now. {@code name}: the item's, null on a {@code PAGE} and a
	 * {@code GROUP}, whose words are in {@code group}. {@code city}: null when it has none.
	 */
	public record LinkView(String kind, String refId, String name, String city, CommunityDtos.GroupRef group) {
	}

	/**
	 * {@code sources}, {@code intent}, {@code itinerary}: replies only. {@code itinerary}: a trip
	 * draft to save with {@code POST /messages/{id}/itinerary}; {@code savedItineraryId} once saved.
	 * {@code places}: the points to show on the map, empty when there are none.
	 * {@code products}: the marketplace cards of the products proposed, as they are now.
	 * {@code links}: the pages the reply can open, empty when there are none.
	 */
	public record MessageView(String id, MessageRole role, String body, List<String> sources, String intent,
			ItineraryDtos.Request itinerary, List<PlaceView> places, List<ProductViews.ProductCard> products,
			List<LinkView> links, String savedItineraryId, Instant createdAt) {

		public static MessageView of(AssistantMessage m, List<PlaceView> places,
				List<ProductViews.ProductCard> products, List<LinkView> links) {
			return new MessageView(m.getId(), m.getRole(), m.getBody(), m.getSources(), m.getIntent(),
					m.getItinerary(), places, products, links, m.getSavedItineraryId(), m.getCreatedAt());
		}
	}

	/** One exchange: the conversation as it is now, the client's message and the reply. */
	public record ChatView(ConversationView conversation, MessageView message, MessageView reply) {
	}
}
