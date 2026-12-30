package ma.marocsphere.modules.assistant.models;

import java.time.Instant;
import java.util.List;

import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One message of an assistant conversation (3.9): the client's, or the assistant's reply with its
 * {@code sources}, {@code intent} and, sometimes, an {@code itinerary} draft the client can save
 * as a trip (D-62). Only {@code savedItineraryId} changes after it is written.
 */
@Document(Collections.ASSISTANT_MESSAGES)
public class AssistantMessage {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String conversationId;

	/** The client's profile, so closing the account deletes every message at once. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private MessageRole role;

	private String body;

	private List<String> sources;

	private String intent;

	/** A trip draft in the shape of {@code POST /api/client/itineraries}, already checked. */
	private ItineraryDtos.Request itinerary;

	/** Where the places of the reply stand, for the map; absent when there are none. */
	private List<AiClient.Place> places;

	/** Ids of the products the reply proposes; absent when there are none. */
	private List<String> products;

	/** What the site can open from the reply (D-210); absent when there is nothing. */
	private List<AiClient.Link> links;

	/** The itinerary last saved from this draft. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String savedItineraryId;

	private Instant createdAt;

	public AssistantMessage() {
	}

	public static AssistantMessage question(String conversationId, String clientId, String body, Instant at) {
		AssistantMessage m = new AssistantMessage();
		m.conversationId = conversationId;
		m.clientId = clientId;
		m.role = MessageRole.USER;
		m.body = body;
		m.createdAt = at;
		return m;
	}

	public static AssistantMessage reply(String conversationId, String clientId, String body, List<String> sources,
			String intent, ItineraryDtos.Request itinerary, List<AiClient.Place> places, List<String> products,
			List<AiClient.Link> links, Instant at) {
		AssistantMessage m = new AssistantMessage();
		m.conversationId = conversationId;
		m.clientId = clientId;
		m.role = MessageRole.ASSISTANT;
		m.body = body;
		m.sources = sources == null || sources.isEmpty() ? null : List.copyOf(sources);
		m.intent = intent;
		m.itinerary = itinerary;
		m.places = places == null || places.isEmpty() ? null : List.copyOf(places);
		m.products = products == null || products.isEmpty() ? null : List.copyOf(products);
		m.links = links == null || links.isEmpty() ? null : List.copyOf(links);
		m.createdAt = at;
		return m;
	}

	public String getId() {
		return id;
	}

	public String getConversationId() {
		return conversationId;
	}

	public String getClientId() {
		return clientId;
	}

	public MessageRole getRole() {
		return role;
	}

	public String getBody() {
		return body;
	}

	public List<String> getSources() {
		return sources == null ? List.of() : sources;
	}

	public String getIntent() {
		return intent;
	}

	public ItineraryDtos.Request getItinerary() {
		return itinerary;
	}

	public List<AiClient.Place> getPlaces() {
		return places == null ? List.of() : places;
	}

	public List<String> getProducts() {
		return products == null ? List.of() : products;
	}

	public List<AiClient.Link> getLinks() {
		return links == null ? List.of() : links;
	}

	public String getSavedItineraryId() {
		return savedItineraryId;
	}

	public void setSavedItineraryId(String savedItineraryId) {
		this.savedItineraryId = savedItineraryId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
