package ma.marocsphere.modules.messaging.services;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.messaging.events.MessagingEvents;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.repositories.MessageRepository;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * What every conversation does with its messages (3.7): send, read a page, mark a side read.
 * The conversation's summary and counters change with one atomic update per message.
 */
@Service
public class MessageService {

	public static final int BODY_MAX = 4000;

	static final int PREVIEW_MAX = 120;

	public static final int DEFAULT_LIMIT = 50;

	public static final int MAX_LIMIT = 100;

	private final MessageRepository messages;
	private final MongoTemplate mongo;
	private final UserService users;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final Clock clock;

	public MessageService(MessageRepository messages, MongoTemplate mongo, UserService users,
			ApplicationEventPublisher events, Transactions transactions, Clock clock) {
		this.messages = messages;
		this.mongo = mongo;
		this.users = users;
		this.events = events;
		this.transactions = transactions;
		this.clock = clock;
	}

	/**
	 * Saves the message and moves the conversation's summary, in one transaction: the sender's side
	 * has read everything, the other side has one more unread. Two messages sent at the same moment
	 * are both kept, one after the other.
	 */
	public Message send(Conversation c, Side side, Role role, String userId, String body) {
		String text = body == null ? "" : body.strip();
		if (text.isEmpty()) {
			throw UserService.invalidField("body", "Write a message");
		}
		if (text.length() > BODY_MAX) {
			throw UserService.invalidField("body", "A message has at most " + BODY_MAX + " characters");
		}
		Instant now = clock.instant();
		Update update = new Update().set("lastActivityAt", now)
			.set("lastMessageAt", now)
			.set("lastMessagePreview", preview(text))
			.set("lastMessageSide", side)
			.set("unread." + side, 0)
			.inc("unread." + side.other(), 1);
		Message sent = transactions.writeAgainOnConflict(() -> {
			Message saved = messages.insert(new Message(c.getId(), side, role, userId, text, now));
			Conversation before = mongo.findAndModify(Query.query(Criteria.where("_id").is(c.getId())), update,
					FindAndModifyOptions.options().returnNew(false), Conversation.class);
			Conversation was = before == null ? c : before;
			Conversation after = mongo.findById(c.getId(), Conversation.class);
			events.publishEvent(new MessagingEvents.MessageSent(after == null ? was : after, saved,
					was.userOf(side.other()), was.unreadOf(side.other()) == 0));
			return saved;
		});
		events.publishEvent(new MessagingEvents.Read(c.getId(), userId));
		return sent;
	}

	/** Refuses to write to someone whose account is closed: no one would read it. */
	public void requireOpenAccount(String userId) {
		if (userId != null && users.findById(userId).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			throw new AppException(ErrorCode.ACCOUNT_CLOSED, "This person closed their account");
		}
	}

	/**
	 * A page of messages, always oldest first. Without a cursor: the latest {@code limit}.
	 * {@code after}: the ones that came after that message (polling). {@code before}: the
	 * {@code limit} just before it (scrolling back).
	 */
	public List<Message> page(Conversation c, String before, String after, Integer limit) {
		if (before != null && after != null) {
			throw UserService.invalidField("before", "Give before or after, not both");
		}
		int size = limit == null ? DEFAULT_LIMIT : limit;
		if (size < 1 || size > MAX_LIMIT) {
			throw UserService.invalidField("limit", "limit is 1 to " + MAX_LIMIT);
		}
		Criteria criteria = Criteria.where("conversationId").is(c.getId());
		if (after != null) {
			Message cursor = cursor(c, after, "after");
			criteria = new Criteria().andOperator(criteria, new Criteria().orOperator(
					Criteria.where("createdAt").gt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").gt(new ObjectId(cursor.getId()))));
			return mongo.find(Query.query(criteria).with(Sort.by("createdAt", "_id")).limit(size), Message.class);
		}
		if (before != null) {
			Message cursor = cursor(c, before, "before");
			criteria = new Criteria().andOperator(criteria, new Criteria().orOperator(
					Criteria.where("createdAt").lt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").lt(new ObjectId(cursor.getId()))));
		}
		List<Message> newestFirst = mongo.find(Query.query(criteria)
			.with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
			.limit(size), Message.class);
		return newestFirst.reversed();
	}

	public Optional<Message> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty() : messages.findById(id);
	}

	/** {@code side} has read everything. Writes only when there was something unread. */
	public void markRead(Conversation c, Side side) {
		if (c.unreadOf(side) == 0) {
			return;
		}
		mongo.updateFirst(Query.query(Criteria.where("_id").is(c.getId())), Update.update("unread." + side, 0),
				Conversation.class);
		c.getUnread().put(side, 0);
		if (c.userOf(side) != null) {
			events.publishEvent(new MessagingEvents.Read(c.getId(), c.userOf(side)));
		}
	}

	private Message cursor(Conversation c, String id, String field) {
		Message m = id.isBlank() || !ObjectId.isValid(id) ? null : messages.findById(id).orElse(null);
		if (m == null || !m.getConversationId().equals(c.getId())) {
			throw UserService.invalidField(field, "Not a message of this conversation");
		}
		return m;
	}

	static String preview(String text) {
		String flat = text.replaceAll("\\s+", " ");
		return flat.length() <= PREVIEW_MAX ? flat : flat.substring(0, PREVIEW_MAX - 1) + "…";
	}
}
