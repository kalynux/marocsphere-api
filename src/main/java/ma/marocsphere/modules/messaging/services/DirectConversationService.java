package ma.marocsphere.modules.messaging.services;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.ratelimit.LimitedAction;
import ma.marocsphere.core.ratelimit.RateLimiter;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.bookings.models.ProviderType;
import ma.marocsphere.modules.bookings.services.ReservationService;
import ma.marocsphere.modules.clients.models.Client;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.messaging.models.Conversation;
import ma.marocsphere.modules.messaging.models.ConversationType;
import ma.marocsphere.modules.messaging.models.Message;
import ma.marocsphere.modules.messaging.models.Side;
import ma.marocsphere.modules.messaging.repositories.ConversationRepository;
import ma.marocsphere.modules.orders.services.OrderService;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Service;

/**
 * Conversations between a client and an artisan or guide (3.7, D-58): one per pair. A client may
 * write to any artisan or guide on the marketplace; an artisan or guide may write first only to
 * a client who booked them, and otherwise answers.
 */
@Service
public class DirectConversationService {

	private final ConversationRepository conversations;
	private final MongoTemplate mongo;
	private final MessageService messages;
	private final ClientService clients;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final ReservationService reservations;
	private final OrderService orders;
	private final RateLimiter limiter;
	private final Clock clock;

	public DirectConversationService(ConversationRepository conversations, MongoTemplate mongo,
			MessageService messages, ClientService clients, ArtisanService artisans, GuideService guides,
			ReservationService reservations, OrderService orders, RateLimiter limiter, Clock clock) {
		this.conversations = conversations;
		this.mongo = mongo;
		this.messages = messages;
		this.clients = clients;
		this.artisans = artisans;
		this.guides = guides;
		this.reservations = reservations;
		this.orders = orders;
		this.limiter = limiter;
		this.clock = clock;
	}

	/** {@code created} false: the pair already had one. */
	public record Opened(Conversation conversation, boolean created) {
	}

	// ── The client ───────────────────────────────────────────────────────────

	/** Finds the conversation with this artisan or guide, or starts it if they are on the marketplace. */
	public Opened clientOpen(String userId, ProviderType type, String providerId) {
		Client client = clients.requireOwn(userId);
		String id = validId(providerId, "providerId");
		Optional<Conversation> existing = find(client.getId(), type, id);
		if (existing.isPresent()) {
			return new Opened(existing.get(), false);
		}
		String providerUserId = switch (type) {
			case ARTISAN -> {
				artisans.publicProfile(id);
				yield artisans.require(id).getUserId();
			}
			case GUIDE -> guides.requireListed(id).getUserId();
		};
		limiter.count(LimitedAction.NEW_CONVERSATION, userId);
		return create(client.getId(), userId, type, id, providerUserId);
	}

	public Page<Conversation> clientPage(String userId, Pageable pageable) {
		return page(Criteria.where("type").is(ConversationType.DIRECT).and("clientUserId").is(userId), pageable);
	}

	public Conversation clientConversation(String userId, String id) {
		return find(id).filter(c -> userId.equals(c.getClientUserId())).orElseThrow(DirectConversationService::notFound);
	}

	// ── The artisan or guide ─────────────────────────────────────────────────

	/**
	 * Finds the conversation with this client, or starts it if the client booked this provider or
	 * paid an order from this artisan (3.13).
	 */
	public Opened providerOpen(ProviderType type, String userId, String clientId) {
		String providerId = providerId(type, userId);
		String id = validId(clientId, "clientId");
		Optional<Conversation> existing = find(id, type, providerId);
		if (existing.isPresent()) {
			return new Opened(existing.get(), false);
		}
		Client client = clients.require(id);
		if (!reservations.hasBooked(client.getId(), type, providerId)
				&& !(type == ProviderType.ARTISAN && orders.hasOrdered(client.getId(), providerId))) {
			throw new AppException(ErrorCode.MESSAGING_NOT_ALLOWED,
					"You can write first only to a client who booked you or ordered from you; they can write to you");
		}
		limiter.count(LimitedAction.NEW_CONVERSATION, userId);
		return create(client.getId(), client.getUserId(), type, providerId, userId);
	}

	public Page<Conversation> providerPage(ProviderType type, String userId, Pageable pageable) {
		return page(Criteria.where("type").is(ConversationType.DIRECT).and("providerType").is(type)
			.and("providerUserId").is(userId), pageable);
	}

	public Conversation providerConversation(ProviderType type, String userId, String id) {
		return find(id).filter(c -> c.getProviderType() == type && userId.equals(c.getProviderUserId()))
			.orElseThrow(DirectConversationService::notFound);
	}

	// ── Both ─────────────────────────────────────────────────────────────────

	public Message send(Conversation c, Side side, Role role, String userId, String body) {
		messages.requireOpenAccount(c.userOf(side.other()));
		return messages.send(c, side, role, userId, body);
	}

	public List<Message> read(Conversation c, Side side, String before, String after, Integer limit) {
		List<Message> page = messages.page(c, before, after, limit);
		messages.markRead(c, side);
		return page;
	}

	/** A message of one of this person's conversations, sent or received, or 404 (reports, P3.4). */
	public Message messageOf(String userId, String messageId) {
		return messages.find(messageId)
			.filter(m -> find(m.getConversationId())
				.filter(c -> userId.equals(c.getClientUserId()) || userId.equals(c.getProviderUserId()))
				.isPresent())
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Message not found"));
	}

	/** For the staff member who handles a report on one of its messages (P3.4): marks nothing as read. */
	public List<Message> staffRead(String id, String before, String after, Integer limit) {
		return messages.page(find(id).orElseThrow(DirectConversationService::notFound), before, after, limit);
	}

	private Opened create(String clientId, String clientUserId, ProviderType type, String providerId,
			String providerUserId) {
		try {
			return new Opened(conversations.insert(
					Conversation.direct(clientId, clientUserId, type, providerId, providerUserId, clock.instant())), true);
		}
		catch (DuplicateKeyException ex) {
			// Opened twice at once: the other request created it.
			return new Opened(find(clientId, type, providerId).orElseThrow(), false);
		}
	}

	private Optional<Conversation> find(String clientId, ProviderType type, String providerId) {
		return conversations.findByTypeAndClientIdAndProviderTypeAndProviderId(ConversationType.DIRECT, clientId, type,
				providerId);
	}

	private Optional<Conversation> find(String id) {
		return id == null || !ObjectId.isValid(id) ? Optional.empty()
				: conversations.findById(id).filter(c -> c.getType() == ConversationType.DIRECT);
	}

	private String providerId(ProviderType type, String userId) {
		return switch (type) {
			case ARTISAN -> artisans.requireOwn(userId).getId();
			case GUIDE -> guides.requireOwn(userId).getId();
		};
	}

	Page<Conversation> page(Criteria criteria, Pageable pageable) {
		Query query = Query.query(criteria);
		Query count = Query.of(query).limit(0).skip(0);
		List<Conversation> content = mongo.find(query.with(pageable), Conversation.class);
		return PageableExecutionUtils.getPage(content, pageable, () -> mongo.count(count, Conversation.class));
	}

	static String validId(String id, String field) {
		if (id == null || !ObjectId.isValid(id.trim())) {
			throw UserService.invalidField(field, "Not a valid id");
		}
		return id.trim();
	}

	static AppException notFound() {
		return new AppException(ErrorCode.NOT_FOUND, "Conversation not found");
	}
}
