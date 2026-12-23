package ma.marocsphere.modules.assistant.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A client's conversation with the AI assistant (3.9, inventory #12–16, D-63). Its own
 * collection, not {@code conversations}: no sides or unread counters, a title, and replies with
 * sources and trip drafts. After creation it changes only through atomic updates (a rename, an
 * exchange), so it has no {@code version}.
 *
 * <p>{@code title} is null until the client names it or sends the first message, which becomes
 * the title (the frontends show "New conversation" meanwhile).
 */
@Document(Collections.ASSISTANT_CONVERSATIONS)
public class AssistantConversation {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private String title;

	/** Messages in the conversation: the client's and the replies. */
	private int messageCount;

	/** The last exchange, or the creation: the list is sorted by it. */
	private Instant lastActivityAt;

	private Instant lastMessageAt;

	/** The start of the last reply (at most 120 characters). */
	private String lastMessagePreview;

	private Instant createdAt;

	public AssistantConversation() {
	}

	public AssistantConversation(String id, String clientId, String title, Instant now) {
		this.id = id;
		this.clientId = clientId;
		this.title = title;
		this.lastActivityAt = now;
		this.createdAt = now;
	}

	public String getId() {
		return id;
	}

	public String getClientId() {
		return clientId;
	}

	public String getTitle() {
		return title;
	}

	public int getMessageCount() {
		return messageCount;
	}

	public Instant getLastActivityAt() {
		return lastActivityAt;
	}

	public Instant getLastMessageAt() {
		return lastMessageAt;
	}

	public String getLastMessagePreview() {
		return lastMessagePreview;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
