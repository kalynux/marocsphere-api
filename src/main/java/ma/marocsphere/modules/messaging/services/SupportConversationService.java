package ma.marocsphere.modules.messaging.services;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.ratelimit.LimitedAction;
import ma.marocsphere.core.ratelimit.RateLimiter;
import ma.marocsphere.modules.messaging.events.MessagingEvents;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.ConversationType;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.repositories.ConversationRepository;
import ma.marocsphere.modules.support.models.SupportAgent;
import ma.marocsphere.modules.support.services.SupportAgentService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Support conversations (3.7, D-58). A client, artisan or guide has at most one open; every agent
 * sees the open ones nobody took (the queue), and the first agent to answer takes it: only they
 * write in it afterwards. The agent closes it; the user then opens a new one.
 */
@Service
public class SupportConversationService {

	/** Who may ask support: the roles with a dashboard on the site. */
	static final Set<Role> REQUESTERS = Set.of(Role.CLIENT, Role.ARTISAN, Role.GUIDE);

	/** The agent's lists. */
	public enum View {
		/** Open, nobody took it yet, with at least one message (opening the chat alone asks nothing). */
		QUEUE,
		/** Open, taken by me. */
		MINE,
		/** Closed, taken or closed by me. */
		CLOSED
	}

	private final ConversationRepository conversations;
	private final MongoTemplate mongo;
	private final MessageService messages;
	private final SupportAgentService agents;
	private final UserService users;
	private final DirectConversationService direct;
	private final ApplicationEventPublisher events;
	private final Transactions transactions;
	private final RateLimiter limiter;
	private final Clock clock;

	public SupportConversationService(ConversationRepository conversations, MongoTemplate mongo,
			MessageService messages, SupportAgentService agents, UserService users, DirectConversationService direct,
			ApplicationEventPublisher events, Transactions transactions, RateLimiter limiter, Clock clock) {
		this.conversations = conversations;
		this.mongo = mongo;
		this.messages = messages;
		this.agents = agents;
		this.users = users;
		this.direct = direct;
		this.events = events;
		this.transactions = transactions;
		this.limiter = limiter;
		this.clock = clock;
	}

	// ── The user ─────────────────────────────────────────────────────────────

	/** Their open conversation, or a new one. */
	public DirectConversationService.Opened open(String userId) {
		User user = users.requireById(userId);
		if (!REQUESTERS.contains(user.getRole())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "Only clients, artisans and guides contact support here");
		}
		Optional<Conversation> existing = openOf(userId);
		if (existing.isPresent()) {
			return new DirectConversationService.Opened(existing.get(), false);
		}
		limiter.count(LimitedAction.SUPPORT_REQUEST, userId);
		try {
			return new DirectConversationService.Opened(
					conversations.insert(Conversation.support(userId, user.getRole(), clock.instant())), true);
		}
		catch (DuplicateKeyException ex) {
			return new DirectConversationService.Opened(openOf(userId).orElseThrow(), false);
		}
	}

	public Conversation requesterConversation(String userId, String id) {
		return find(id).filter(c -> userId.equals(c.getRequesterUserId()))
			.orElseThrow(DirectConversationService::notFound);
	}

	public Message requesterSend(String userId, String id, String body) {
		Conversation c = requesterConversation(userId, id);
		requireOpen(c);
		return messages.send(c, Side.REQUESTER, c.getRequesterRole(), userId, body);
	}

	public List<Message> requesterRead(String userId, String id, String before, String after, Integer limit) {
		Conversation c = requesterConversation(userId, id);
		List<Message> page = messages.page(c, before, after, limit);
		messages.markRead(c, Side.REQUESTER);
		return page;
	}

	// ── The agent ────────────────────────────────────────────────────────────

	public Page<Conversation> inbox(String agentUserId, View view, Pageable pageable) {
		agents.requireOwn(agentUserId);
		Criteria c = Criteria.where("type").is(ConversationType.SUPPORT);
		c = switch (view) {
			case QUEUE -> c.and("open").is(true).and("supportAgentUserId").is(null).and("lastMessageAt").ne(null);
			case MINE -> c.and("open").is(true).and("supportAgentUserId").is(agentUserId);
			case CLOSED -> c.and("open").is(false)
				.orOperator(Criteria.where("supportAgentUserId").is(agentUserId),
						Criteria.where("closedByUserId").is(agentUserId));
		};
		return direct.page(c, pageable);
	}

	/** Any support conversation: agents read the queue before taking one. */
	public Conversation agentConversation(String id) {
		return find(id).orElseThrow(DirectConversationService::notFound);
	}

	/** Reading marks the support side read only for the agent who has it, or while nobody does. */
	public List<Message> agentRead(String agentUserId, String id, String before, String after, Integer limit) {
		Conversation c = agentConversation(id);
		List<Message> page = messages.page(c, before, after, limit);
		if (c.getSupportAgentUserId() == null || c.getSupportAgentUserId().equals(agentUserId)) {
			messages.markRead(c, Side.SUPPORT);
		}
		return page;
	}

	/** The first answer takes the conversation; another agent's answer is refused. */
	public Message agentSend(String agentUserId, String id, String body) {
		Conversation c = take(agentUserId, agentConversation(id));
		messages.requireOpenAccount(c.getRequesterUserId());
		return messages.send(c, Side.SUPPORT, Role.SUPPORT, agentUserId, body);
	}

	/** The agent who has it closes it; one nobody took can be closed by any agent. */
	public Conversation close(String agentUserId, String id) {
		agents.requireOwn(agentUserId);
		Conversation c = agentConversation(id);
		requireOpen(c);
		if (c.getSupportAgentUserId() != null && !c.getSupportAgentUserId().equals(agentUserId)) {
			throw taken();
		}
		return transactions.writeAgainOnConflict(() -> {
			Conversation closed = mongo.findAndModify(
					Query.query(Criteria.where("_id").is(c.getId()).and("open").is(true)),
					new Update().set("open", false).set("closedAt", clock.instant()).set("closedByUserId", agentUserId),
					FindAndModifyOptions.options().returnNew(true), Conversation.class);
			if (closed == null) {
				throw closedError();
			}
			events.publishEvent(new MessagingEvents.SupportClosed(closed));
			return closed;
		});
	}

	// ── Accounts ─────────────────────────────────────────────────────────────

	/**
	 * A suspended or closed agent's open conversations go back to the queue. A closed requester's
	 * open conversation is closed.
	 */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.enabled()) {
			return;
		}
		if (event.role() == Role.SUPPORT) {
			mongo.updateMulti(Query.query(Criteria.where("type").is(ConversationType.SUPPORT).and("open").is(true)
				.and("supportAgentUserId").is(event.userId())),
					new Update().unset("supportAgentId").unset("supportAgentUserId"), Conversation.class);
			return;
		}
		if (REQUESTERS.contains(event.role())
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			mongo.updateMulti(Query.query(Criteria.where("type").is(ConversationType.SUPPORT).and("open").is(true)
				.and("requesterUserId").is(event.userId())),
					new Update().set("open", false).set("closedAt", clock.instant()), Conversation.class);
		}
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private Conversation take(String agentUserId, Conversation c) {
		requireOpen(c);
		if (agentUserId.equals(c.getSupportAgentUserId())) {
			return c;
		}
		if (c.getSupportAgentUserId() != null) {
			throw taken();
		}
		SupportAgent agent = agents.requireOwn(agentUserId);
		Conversation taken = mongo.findAndModify(
				Query.query(Criteria.where("_id").is(c.getId()).and("open").is(true).and("supportAgentId").is(null)),
				new Update().set("supportAgentId", agent.getId()).set("supportAgentUserId", agentUserId),
				FindAndModifyOptions.options().returnNew(true), Conversation.class);
		if (taken != null) {
			return taken;
		}
		Conversation now = agentConversation(c.getId());
		requireOpen(now);
		if (agentUserId.equals(now.getSupportAgentUserId())) {
			return now;
		}
		throw taken();
	}

	private Optional<Conversation> openOf(String userId) {
		return conversations.findByTypeAndRequesterUserIdAndOpenTrue(ConversationType.SUPPORT, userId);
	}

	private Optional<Conversation> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty()
				: conversations.findById(id).filter(c -> c.getType() == ConversationType.SUPPORT);
	}

	private static void requireOpen(Conversation c) {
		if (!c.isOpen()) {
			throw closedError();
		}
	}

	private static AppException closedError() {
		return new AppException(ErrorCode.SUPPORT_CONVERSATION_CLOSED,
				"This conversation is closed: open a new one to write again");
	}

	private static AppException taken() {
		return new AppException(ErrorCode.SUPPORT_CONVERSATION_TAKEN, "Another agent handles this conversation");
	}
}
