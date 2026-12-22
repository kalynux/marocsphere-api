package ma.marocsphere.modules.notifications.models;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Something a user should know (3.6). {@code kind} and {@code data} are what the frontends show,
 * in the user's language; {@code title} and {@code message} are a French fallback. {@code refType}
 * / {@code refId} say what to open ("RESERVATION" and its id).
 */
@Document(Collections.NOTIFICATIONS)
public class Notification {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private NotificationKind kind;

	private NotificationCategory category;

	private String title;

	private String message;

	/** Strings and numbers only (instants as ISO-8601 strings), so every reader sees the same JSON. */
	private Map<String, Object> data = new LinkedHashMap<>();

	private String refType;

	private String refId;

	private Instant readAt;

	@CreatedDate
	private Instant createdAt;

	public Notification() {
	}

	public Notification(String userId, NotificationKind kind, String title, String message, Map<String, Object> data,
			String refType, String refId) {
		this.userId = userId;
		this.kind = kind;
		this.category = kind.category();
		this.title = title;
		this.message = message;
		this.data = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
		this.refType = refType;
		this.refId = refId;
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public NotificationKind getKind() {
		return kind;
	}

	public NotificationCategory getCategory() {
		return category;
	}

	public String getTitle() {
		return title;
	}

	public String getMessage() {
		return message;
	}

	public Map<String, Object> getData() {
		return data;
	}

	public String getRefType() {
		return refType;
	}

	public String getRefId() {
		return refId;
	}

	public Instant getReadAt() {
		return readAt;
	}

	public void setReadAt(Instant readAt) {
		this.readAt = readAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
