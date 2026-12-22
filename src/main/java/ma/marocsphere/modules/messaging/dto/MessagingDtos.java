package ma.marocsphere.modules.messaging.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.messaging.models.ConversationType;
import ma.marocsphere.modules.messaging.services.MessageService;

/** What the messaging and support endpoints read and answer (3.7). */
public final class MessagingDtos {

	private MessagingDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	/** A client opens (or finds) their conversation with an artisan or guide. */
	public record OpenWithProvider(
			@NotNull(message = "providerType is required (ARTISAN or GUIDE)") ProviderType providerType,
			@NotBlank(message = "providerId is required") String providerId) {
	}

	/** An artisan or guide opens (or finds) their conversation with a client who booked them. */
	public record OpenWithClient(@NotBlank(message = "clientId is required") String clientId) {
	}

	public record Send(
			@NotBlank(message = "Write a message")
			@Size(max = MessageService.BODY_MAX, message = "A message has at most 4000 characters") String body) {
	}

	// ── Views ────────────────────────────────────────────────────────────────

	/**
	 * Who is on the other side. {@code type}: {@code CLIENT}, {@code ARTISAN}, {@code GUIDE} or
	 * {@code SUPPORT}; {@code id} their profile id (null for support before an agent answers);
	 * {@code name} null once their account is closed.
	 */
	public record Counterpart(String type, String id, String name) {
	}

	/** A conversation as one of its two sides sees it; {@code unread} counts what they have not read. */
	public record ConversationView(String id, ConversationType type, Counterpart with, String lastMessagePreview,
			Instant lastMessageAt, boolean lastMessageMine, int unread, boolean open, Instant closedAt,
			Instant createdAt) {
	}

	/** {@code mine}: sent by the side reading it (for support, by any agent). */
	public record MessageView(String id, String conversationId, Role senderRole, String senderName, boolean mine,
			String body, Instant createdAt) {
	}

	public record Requester(Role role, String userId, String name, String email) {
	}

	public record Agent(String id, String userId, String name) {
	}

	/** A support conversation as the support team sees it; {@code agent} null while in the queue. */
	public record SupportConversationView(String id, Requester requester, Agent agent, String lastMessagePreview,
			Instant lastMessageAt, boolean lastMessageFromSupport, int unread, boolean open, Instant closedAt,
			Instant createdAt) {
	}
}
