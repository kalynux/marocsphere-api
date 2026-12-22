package ma.marocsphere.modules.messaging.models;

import java.time.Instant;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One message of a conversation (ADR-001 § 11). Never edited. The sender's name is not copied
 * here: it is read from their account, so closing the account removes it (D-38).
 */
@Document(Collections.MESSAGES)
public class Message {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String conversationId;

	private Side senderSide;

	private Role senderRole;

	@Field(targetType = FieldType.OBJECT_ID)
	private String senderUserId;

	private String body;

	/** Set by the service, not by auditing, so the conversation shows the same instant. */
	private Instant createdAt;

	public Message() {
	}

	public Message(String conversationId, Side senderSide, Role senderRole, String senderUserId, String body,
			Instant createdAt) {
		this.conversationId = conversationId;
		this.senderSide = senderSide;
		this.senderRole = senderRole;
		this.senderUserId = senderUserId;
		this.body = body;
		this.createdAt = createdAt;
	}

	public String getId() {
		return id;
	}

	public String getConversationId() {
		return conversationId;
	}

	public Side getSenderSide() {
		return senderSide;
	}

	public Role getSenderRole() {
		return senderRole;
	}

	public String getSenderUserId() {
		return senderUserId;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
