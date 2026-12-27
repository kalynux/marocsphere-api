package ma.marocsphere.modules.messaging.events;

import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Message;

/** What the messaging module tells the rest of the app (3.7): notifications listen. */
public final class MessagingEvents {

	private MessagingEvents() {
	}

	/**
	 * A message was saved. {@code recipientUserId} is null when no one reads the other side yet
	 * (a support request no agent took); {@code firstUnread} when the recipient had read everything
	 * before it, so one notification covers a burst of messages.
	 */
	public record MessageSent(Conversation conversation, Message message, String recipientUserId,
			boolean firstUnread) {
	}

	/** This person has read everything in the conversation: by opening it, or by answering. */
	public record Read(String conversationId, String readerUserId) {
	}

	/** Support closed the conversation. */
	public record SupportClosed(Conversation conversation) {
	}
}
