package ma.marocsphere.modules.assistant.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.modules.assistant.models.AssistantConversation;
import ma.marocsphere.modules.assistant.models.AssistantMessage;
import ma.marocsphere.modules.assistant.models.MessageRole;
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
	 * {@code sources}, {@code intent}, {@code itinerary}: replies only. {@code itinerary}: a trip
	 * draft to save with {@code POST /messages/{id}/itinerary}; {@code savedItineraryId} once saved.
	 * {@code places}: the points to show on the map, empty when there are none.
	 */
	public record MessageView(String id, MessageRole role, String body, List<String> sources, String intent,
			ItineraryDtos.Request itinerary, List<AiClient.Place> places, String savedItineraryId, Instant createdAt) {

		public static MessageView of(AssistantMessage m) {
			return new MessageView(m.getId(), m.getRole(), m.getBody(), m.getSources(), m.getIntent(),
					m.getItinerary(), m.getPlaces(), m.getSavedItineraryId(), m.getCreatedAt());
		}
	}

	/** One exchange: the conversation as it is now, the client's message and the reply. */
	public record ChatView(ConversationView conversation, MessageView message, MessageView reply) {
	}
}
