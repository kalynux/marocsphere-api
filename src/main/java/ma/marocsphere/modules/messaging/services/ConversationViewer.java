package ma.marocsphere.modules.messaging.services;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import ma.marocsphere.modules.messaging.dto.MessagingDtos;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.services.UserService;
import org.springframework.stereotype.Component;

/** Builds the conversation and message views; a list costs one lookup of accounts. */
@Component
public class ConversationViewer {

	private final UserService users;

	public ConversationViewer(UserService users) {
		this.users = users;
	}

	/** Conversations as {@code side} sees them. */
	public List<MessagingDtos.ConversationView> conversations(List<Conversation> list, Side side) {
		Map<String, User> people = users.findByIds(list.stream()
			.map(c -> c.userOf(side.other()))
			.filter(id -> id != null)
			.toList());
		return list.stream().map(c -> conversation(c, side, people)).toList();
	}

	public MessagingDtos.ConversationView conversation(Conversation c, Side side) {
		return conversations(List.of(c), side).getFirst();
	}

	private static MessagingDtos.ConversationView conversation(Conversation c, Side side, Map<String, User> people) {
		User other = c.userOf(side.other()) == null ? null : people.get(c.userOf(side.other()));
		MessagingDtos.Counterpart with = switch (side) {
			case CLIENT -> new MessagingDtos.Counterpart(c.getProviderType().name(), c.getProviderId(), fullName(other));
			case PROVIDER -> new MessagingDtos.Counterpart("CLIENT", c.getClientId(), fullName(other));
			case REQUESTER -> new MessagingDtos.Counterpart("SUPPORT", c.getSupportAgentId(), fullName(other));
			case SUPPORT -> new MessagingDtos.Counterpart(c.getRequesterRole().name(), null, fullName(other));
		};
		return new MessagingDtos.ConversationView(c.getId(), c.getType(), with, c.getLastMessagePreview(),
				c.getLastMessageAt(), c.getLastMessageSide() == side, c.unreadOf(side), c.isOpen(), c.getClosedAt(),
				c.getCreatedAt());
	}

	public List<MessagingDtos.SupportConversationView> supportConversations(List<Conversation> list) {
		Map<String, User> people = users.findByIds(list.stream()
			.flatMap(c -> Stream.of(c.getRequesterUserId(), c.getSupportAgentUserId()))
			.filter(id -> id != null)
			.toList());
		return list.stream().map(c -> {
			User requester = people.get(c.getRequesterUserId());
			MessagingDtos.Agent agent = c.getSupportAgentId() == null ? null
					: new MessagingDtos.Agent(c.getSupportAgentId(), c.getSupportAgentUserId(),
							fullName(people.get(c.getSupportAgentUserId())));
			return new MessagingDtos.SupportConversationView(c.getId(),
					new MessagingDtos.Requester(c.getRequesterRole(), c.getRequesterUserId(), fullName(requester),
							requester == null ? null : requester.getEmail()),
					agent, c.getLastMessagePreview(), c.getLastMessageAt(), c.getLastMessageSide() == Side.SUPPORT,
					c.unreadOf(Side.SUPPORT), c.isOpen(), c.getClosedAt(), c.getCreatedAt());
		}).toList();
	}

	public MessagingDtos.SupportConversationView supportConversation(Conversation c) {
		return supportConversations(List.of(c)).getFirst();
	}

	/** Messages as {@code side} reads them. */
	public List<MessagingDtos.MessageView> messages(List<Message> list, Side side) {
		Map<String, User> people = users.findByIds(list.stream().map(Message::getSenderUserId).distinct().toList());
		return list.stream()
			.map(m -> new MessagingDtos.MessageView(m.getId(), m.getConversationId(), m.getSenderRole(),
					fullName(people.get(m.getSenderUserId())), m.getSenderSide() == side, m.getBody(), m.getCreatedAt()))
			.toList();
	}

	public MessagingDtos.MessageView message(Message m, Side side) {
		return messages(List.of(m), side).getFirst();
	}

	static String fullName(User u) {
		if (u == null || (u.getFirstName() == null && u.getLastName() == null)) {
			return null;
		}
		return ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
				+ (u.getLastName() == null ? "" : u.getLastName())).strip();
	}
}
