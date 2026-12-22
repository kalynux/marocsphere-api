package ma.marocsphere.modules.messaging.models;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A conversation (ADR-001 § 11, 3.7). After it is created, it only changes through atomic
 * updates (a message, a read, support taking or closing it), so it has no {@code version}.
 *
 * <ul>
 *   <li>{@code DIRECT}: one per client and artisan or guide ({@code clientId}, {@code providerType},
 *       {@code providerId}).</li>
 *   <li>{@code SUPPORT}: a user ({@code requesterUserId}) and the support team. At most one open
 *       per user; {@code supportAgentId} is empty until an agent answers (shared inbox, D-58).</li>
 * </ul>
 */
@Document(Collections.CONVERSATIONS)
public class Conversation {

	@Id
	private String id;

	private ConversationType type;

	// ── DIRECT ──

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientUserId;

	private ProviderType providerType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String providerId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String providerUserId;

	// ── SUPPORT ──

	@Field(targetType = FieldType.OBJECT_ID)
	private String requesterUserId;

	private Role requesterRole;

	@Field(targetType = FieldType.OBJECT_ID)
	private String supportAgentId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String supportAgentUserId;

	/** SUPPORT: until an agent closes it. Indexed: one open conversation per requester. */
	private Boolean open;

	private Instant closedAt;

	@Field(targetType = FieldType.OBJECT_ID)
	private String closedByUserId;

	// ── Both ──

	/** The last message, or the creation: the lists are sorted by it. */
	private Instant lastActivityAt;

	private Instant lastMessageAt;

	/** The start of the last message (at most 120 characters). */
	private String lastMessagePreview;

	private Side lastMessageSide;

	/** Messages each side has not read yet. */
	private Map<Side, Integer> unread = new EnumMap<>(Side.class);

	@CreatedDate
	private Instant createdAt;

	public Conversation() {
	}

	public static Conversation direct(String clientId, String clientUserId, ProviderType providerType,
			String providerId, String providerUserId, Instant now) {
		Conversation c = new Conversation();
		c.type = ConversationType.DIRECT;
		c.clientId = clientId;
		c.clientUserId = clientUserId;
		c.providerType = providerType;
		c.providerId = providerId;
		c.providerUserId = providerUserId;
		c.lastActivityAt = now;
		c.unread.put(Side.CLIENT, 0);
		c.unread.put(Side.PROVIDER, 0);
		return c;
	}

	public static Conversation support(String requesterUserId, Role requesterRole, Instant now) {
		Conversation c = new Conversation();
		c.type = ConversationType.SUPPORT;
		c.requesterUserId = requesterUserId;
		c.requesterRole = requesterRole;
		c.open = true;
		c.lastActivityAt = now;
		c.unread.put(Side.REQUESTER, 0);
		c.unread.put(Side.SUPPORT, 0);
		return c;
	}

	/** The user who reads {@code side}, or null (support before an agent takes it). */
	public String userOf(Side side) {
		return switch (side) {
			case CLIENT -> clientUserId;
			case PROVIDER -> providerUserId;
			case REQUESTER -> requesterUserId;
			case SUPPORT -> supportAgentUserId;
		};
	}

	public int unreadOf(Side side) {
		return unread == null ? 0 : unread.getOrDefault(side, 0);
	}

	public boolean isOpen() {
		return type != ConversationType.SUPPORT || Boolean.TRUE.equals(open);
	}

	public String getId() {
		return id;
	}

	public ConversationType getType() {
		return type;
	}

	public String getClientId() {
		return clientId;
	}

	public String getClientUserId() {
		return clientUserId;
	}

	public ProviderType getProviderType() {
		return providerType;
	}

	public String getProviderId() {
		return providerId;
	}

	public String getProviderUserId() {
		return providerUserId;
	}

	public String getRequesterUserId() {
		return requesterUserId;
	}

	public Role getRequesterRole() {
		return requesterRole;
	}

	public String getSupportAgentId() {
		return supportAgentId;
	}

	public String getSupportAgentUserId() {
		return supportAgentUserId;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

	public String getClosedByUserId() {
		return closedByUserId;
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

	public Side getLastMessageSide() {
		return lastMessageSide;
	}

	public Map<Side, Integer> getUnread() {
		return unread;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
