package ma.marocsphere.modules.assistant.services;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.ratelimit.LimitedAction;
import ma.marocsphere.core.ratelimit.RateLimitedException;
import ma.marocsphere.core.ratelimit.RateLimiter;
import ma.marocsphere.modules.artisans.services.ArtisanService;
import ma.marocsphere.modules.assistant.dto.AssistantDtos;
import ma.marocsphere.modules.assistant.models.AssistantConversation;
import ma.marocsphere.modules.assistant.models.AssistantMessage;
import ma.marocsphere.modules.assistant.models.MessageRole;
import ma.marocsphere.modules.assistant.repositories.AssistantConversationRepository;
import ma.marocsphere.modules.assistant.repositories.AssistantMessageRepository;
import ma.marocsphere.modules.catalog.dto.ProductViews;
import ma.marocsphere.modules.catalog.services.ProductService;
import ma.marocsphere.modules.catalog.services.ProductViewer;
import ma.marocsphere.modules.clients.services.ClientService;
import ma.marocsphere.modules.guides.services.GuideService;
import ma.marocsphere.modules.itineraries.dto.ItineraryDtos;
import ma.marocsphere.modules.itineraries.models.Itinerary;
import ma.marocsphere.modules.itineraries.services.ItineraryService;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The client's AI assistant (3.9, D-62, D-63). Every exchange is kept: the client's message and
 * the reply are saved together once the assistant has answered, so a failed call leaves nothing
 * behind (the client sends again). The assistant gets the conversation's last
 * {@value #HISTORY_LIMIT} messages, read from the database, not from the browser.
 */
@Service
public class AssistantService {

	/** Messages of the conversation sent with each new one. */
	public static final int HISTORY_LIMIT = 20;

	public static final int DEFAULT_LIMIT = 50;

	public static final int MAX_LIMIT = 100;

	static final int TITLE_FROM_MESSAGE = 80;

	static final int PREVIEW_MAX = 120;

	/** The points that belong to a person, who may take them back. */
	private static final Set<String> PARTNER_KINDS = Set.of("ARTISAN", "GUIDE");

	private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

	private final AssistantConversationRepository conversations;
	private final AssistantMessageRepository messages;
	private final ClientService clients;
	private final ItineraryService itineraries;
	private final UserService users;
	private final ArtisanService artisans;
	private final GuideService guides;
	private final ProductService products;
	private final ProductViewer productViewer;
	private final AssistantLinks links;
	private final AiClient ai;
	private final RateLimiter limiter;
	private final MongoTemplate mongo;
	private final ObjectMapper json;
	private final Validator validator;
	private final TransactionTemplate tx;

	public AssistantService(AssistantConversationRepository conversations, AssistantMessageRepository messages,
			ClientService clients, ItineraryService itineraries, UserService users, ArtisanService artisans,
			GuideService guides, ProductService products, ProductViewer productViewer, AssistantLinks links, AiClient ai, RateLimiter limiter, MongoTemplate mongo, ObjectMapper json, Validator validator, MongoTransactionManager transactionManager) {
		this.conversations = conversations;
		this.messages = messages;
		this.clients = clients;
		this.itineraries = itineraries;
		this.users = users;
		this.artisans = artisans;
		this.guides = guides;
		this.products = products;
		this.productViewer = productViewer;
		this.links = links;
		this.ai = ai;
		this.limiter = limiter;
		this.mongo = mongo;
		this.json = json;
		this.validator = validator;
		this.tx = new TransactionTemplate(transactionManager);
	}

	// ── Conversations ────────────────────────────────────────────────────────

	public Page<AssistantConversation> page(String userId, Pageable pageable) {
		return conversations.findByClientId(clients.requireOwn(userId).getId(), pageable);
	}

	public AssistantConversation own(String userId, String id) {
		return ownByClient(clients.requireOwn(userId).getId(), id);
	}

	private AssistantConversation ownByClient(String clientId, String id) {
		return (id == null || !ObjectId.isValid(id) ? Optional.<AssistantConversation>empty()
				: conversations.findByIdAndClientId(id, clientId))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Conversation not found"));
	}

	public AssistantConversation create(String userId, AssistantDtos.CreateRequest req) {
		String clientId = clients.requireOwn(userId).getId();
		String title = req == null ? null : blankToNull(req.title());
		return conversations.insert(new AssistantConversation(new ObjectId().toHexString(), clientId, title,
				Instant.now()));
	}

	public AssistantConversation rename(String userId, String id, AssistantDtos.RenameRequest req) {
		AssistantConversation c = own(userId, id);
		mongo.updateFirst(Query.query(Criteria.where("_id").is(c.getId())), Update.update("title", req.title().strip()),
				AssistantConversation.class);
		return reload(c.getId());
	}

	/** The conversation and every message in it. */
	public void delete(String userId, String id) {
		AssistantConversation c = own(userId, id);
		tx.executeWithoutResult(s -> {
			messages.deleteByConversationId(c.getId());
			conversations.deleteById(c.getId());
		});
	}

	// ── Messages ─────────────────────────────────────────────────────────────

	/**
	 * A page of messages, always oldest first. Without a cursor: the latest {@code limit}.
	 * {@code after}: those after that message. {@code before}: the {@code limit} just before it.
	 */
	public List<AssistantMessage> messages(AssistantConversation c, String before, String after, Integer limit) {
		if (before != null && after != null) {
			throw UserService.invalidField("before", "Give before or after, not both");
		}
		int size = limit == null ? DEFAULT_LIMIT : limit;
		if (size < 1 || size > MAX_LIMIT) {
			throw UserService.invalidField("limit", "limit is 1 to " + MAX_LIMIT);
		}
		Criteria criteria = Criteria.where("conversationId").is(c.getId());
		if (after != null) {
			AssistantMessage cursor = cursor(c, after, "after");
			criteria = new Criteria().andOperator(criteria, new Criteria().orOperator(
					Criteria.where("createdAt").gt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").gt(new ObjectId(cursor.getId()))));
			return mongo.find(Query.query(criteria).with(Sort.by("createdAt", "_id")).limit(size),
					AssistantMessage.class);
		}
		if (before != null) {
			AssistantMessage cursor = cursor(c, before, "before");
			criteria = new Criteria().andOperator(criteria, new Criteria().orOperator(
					Criteria.where("createdAt").lt(cursor.getCreatedAt()),
					Criteria.where("createdAt").is(cursor.getCreatedAt()).and("_id").lt(new ObjectId(cursor.getId()))));
		}
		return latest(criteria, size);
	}

	private List<AssistantMessage> latest(Criteria criteria, int size) {
		return mongo.find(Query.query(criteria)
			.with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
			.limit(size), AssistantMessage.class).reversed();
	}

	private AssistantMessage cursor(AssistantConversation c, String id, String field) {
		AssistantMessage m = id.isBlank() || !ObjectId.isValid(id) ? null : messages.findById(id).orElse(null);
		if (m == null || !m.getConversationId().equals(c.getId())) {
			throw UserService.invalidField(field, "Not a message of this conversation");
		}
		return m;
	}

	/**
	 * The messages as the client sees them: an artisan's or a guide's point only while they show it (D-204), a product
	 * at today's price and only while it is on the marketplace (D-208).
	 */
	public List<AssistantDtos.MessageView> views(List<AssistantMessage> list) {
		Map<String, VisitPoint.Public> shown = new HashMap<>();
		artisans.publicProfiles(partners(list, "ARTISAN")).forEach((id, a) -> shown.put("ARTISAN " + id, a.visitPoint()));
		guides.publicProfiles(partners(list, "GUIDE")).forEach((id, g) -> shown.put("GUIDE " + id, g.visitPoint()));
		Map<String, ProductViews.ProductCard> cards = productViewer
			.cards(products.publicByIds(list.stream().flatMap(m -> m.getProducts().stream()).toList()))
			.stream()
			.collect(Collectors.toMap(ProductViews.ProductCard::id, c -> c));
		Map<AiClient.Link, AssistantDtos.LinkView> opened = links.views(
				list.stream().flatMap(m -> m.getLinks().stream()).toList());
		return list.stream()
			.map(m -> AssistantDtos.MessageView.of(m,
					m.getPlaces().stream().map(p -> placeNow(p, shown)).filter(Objects::nonNull).toList(),
					m.getProducts().stream().map(cards::get).filter(Objects::nonNull).toList(),
					m.getLinks().stream().map(opened::get).filter(Objects::nonNull).toList()))
			.toList();
	}

	/** Null when it is a partner's point that they no longer show. */
	private static AssistantDtos.PlaceView placeNow(AiClient.Place p, Map<String, VisitPoint.Public> shown) {
		if (!PARTNER_KINDS.contains(p.kind())) {
			return AssistantDtos.PlaceView.of(p);
		}
		VisitPoint.Public at = shown.get(p.kind() + " " + p.refId());
		return at == null ? null : AssistantDtos.PlaceView.of(p, at);
	}

	private static Set<String> partners(List<AssistantMessage> list, String kind) {
		return list.stream()
			.flatMap(m -> m.getPlaces().stream())
			.filter(p -> kind.equals(p.kind()) && p.refId() != null)
			.map(AiClient.Place::refId)
			.collect(Collectors.toSet());
	}

	// ── Chat ─────────────────────────────────────────────────────────────────

	public record Exchange(AssistantConversation conversation, AssistantMessage message, AssistantMessage reply) {
	}

	/** The client's own day first: one refused there takes nothing from the others. */
	private void countTheCost(String userId) {
		limiter.count(LimitedAction.ASSISTANT_DAY, userId);
		try {
			limiter.count(LimitedAction.ASSISTANT_TOTAL, "everybody");
		}
		catch (RateLimitedException ex) {
			log.warn("The assistant reached RATE_LIMIT_ASSISTANT_TOTAL: it rests for {} s", ex.retryAfterSeconds());
			throw new AppException(ErrorCode.ASSISTANT_UNAVAILABLE, "The assistant answered enough for today");
		}
	}

	/**
	 * Sends the message to the assistant with the conversation so far, then saves both. Without
	 * {@code conversationId} a conversation starts, named after the message.
	 */
	public Exchange chat(String userId, AssistantDtos.ChatRequest req) {
		String clientId = clients.requireOwn(userId).getId();
		String text = req.message().strip();
		boolean fresh = blankToNull(req.conversationId()) == null;
		String conversationId = fresh ? new ObjectId().toHexString() : ownByClient(clientId, req.conversationId()).getId();
		List<AiClient.Turn> history = fresh ? List.of()
				: latest(Criteria.where("conversationId").is(conversationId), HISTORY_LIMIT).stream()
					.map(m -> new AiClient.Turn(m.getRole() == MessageRole.USER ? "user" : "assistant", m.getBody(),
							m.getCreatedAt()))
					.toList();
		countTheCost(userId);
		Instant asked = Instant.now();
		AiClient.AssistantReply answer;
		try {
			answer = ai.assistant(new AiClient.AssistantRequest(new ObjectId().toHexString(), conversationId, clientId,
					text, history, fresh ? null : lastDraft(conversationId)));
		}
		catch (AiClient.Unavailable ex) {
			throw new AppException(ErrorCode.ASSISTANT_UNAVAILABLE, "The assistant could not answer, try again");
		}
		ItineraryDtos.Request draft = draft(answer.itinerary(), conversationId);
		Instant answered = Instant.now();
		return tx.execute(s -> {
			if (fresh) {
				conversations.insert(new AssistantConversation(conversationId, clientId, null, asked));
			}
			else if (!conversations.existsById(conversationId)) {
				throw new AppException(ErrorCode.NOT_FOUND, "Conversation not found");
			}
			AssistantMessage question = messages.insert(AssistantMessage.question(conversationId, clientId, text, asked));
			AssistantMessage reply = messages.insert(AssistantMessage.reply(conversationId, clientId, answer.reply(),
					answer.sources(), answer.intent(), draft, answer.places(), answer.products(), answer.links(),
					answered));
			mongo.updateFirst(Query.query(Criteria.where("_id").is(conversationId)),
					new Update().inc("messageCount", 2)
						.set("lastActivityAt", answered)
						.set("lastMessageAt", answered)
						.set("lastMessagePreview", preview(answer.reply())),
					AssistantConversation.class);
			mongo.updateFirst(Query.query(Criteria.where("_id").is(conversationId).and("title").is(null)),
					Update.update("title", titleFrom(text)), AssistantConversation.class);
			return new Exchange(reload(conversationId), question, reply);
		});
	}

	/** What the assistant says to someone without an account. */
	public record VisitorReply(String reply, List<AssistantDtos.LinkView> links) {
	}

	/**
	 * Answers someone who writes from elsewhere than the site (WhatsApp, D-217), within the same limits as a client.
	 * Nothing is kept here: the caller holds the conversation.
	 *
	 * @param who counted for the day; never a number
	 */
	public VisitorReply answerVisitor(String who, String conversationId, String text, List<AiClient.Turn> history) {
		countTheCost(who);
		try {
			AiClient.AssistantReply answer = ai.assistant(new AiClient.AssistantRequest(new ObjectId().toHexString(),
					conversationId, "visitor", text, history, null));
			Map<AiClient.Link, AssistantDtos.LinkView> opened = links.views(answer.links());
			return new VisitorReply(answer.reply(),
					answer.links().stream().map(opened::get).filter(Objects::nonNull).toList());
		}
		catch (AiClient.Unavailable ex) {
			throw new AppException(ErrorCode.ASSISTANT_UNAVAILABLE, "The assistant could not answer, try again");
		}
	}

	/** The last trip drafted in the conversation, however long ago: "change day 2" is about that one (D-203). */
	private JsonNode lastDraft(String conversationId) {
		AssistantMessage m = mongo.findOne(
				Query.query(Criteria.where("conversationId").is(conversationId).and("itinerary").ne(null))
					.with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))),
				AssistantMessage.class);
		return m == null ? null : json.valueToTree(m.getItinerary());
	}

	/** A reply's trip draft, if it is one the itinerary builder accepts in shape; otherwise none. */
	private ItineraryDtos.Request draft(JsonNode node, String conversationId) {
		if (node == null) {
			return null;
		}
		ItineraryDtos.Request req;
		try {
			req = json.treeToValue(node, ItineraryDtos.Request.class);
		}
		catch (JacksonException | IllegalArgumentException ex) {
			log.warn("Assistant itinerary draft dropped in conversation {}: unreadable", conversationId);
			return null;
		}
		Set<ConstraintViolation<ItineraryDtos.Request>> problems = validator.validate(req);
		if (!problems.isEmpty()) {
			log.warn("Assistant itinerary draft dropped in conversation {}: {}", conversationId,
					problems.iterator().next().getMessage());
			return null;
		}
		return req;
	}

	// ── Saving a draft as a trip ─────────────────────────────────────────────

	/**
	 * Saves a reply's draft as one of the client's itineraries, marked {@code generatedByAi}. The
	 * itinerary rules apply then: a stop must point at something that exists.
	 */
	public Itinerary saveItinerary(String userId, String messageId) {
		String clientId = clients.requireOwn(userId).getId();
		AssistantMessage m = (messageId == null || !ObjectId.isValid(messageId) ? Optional.<AssistantMessage>empty()
				: messages.findByIdAndClientId(messageId, clientId))
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Message not found"));
		if (m.getRole() != MessageRole.ASSISTANT || m.getItinerary() == null) {
			throw new AppException(ErrorCode.ASSISTANT_NO_ITINERARY, "This reply has no itinerary to save");
		}
		Itinerary it = itineraries.createGenerated(userId, m.getItinerary());
		mongo.updateFirst(Query.query(Criteria.where("_id").is(m.getId())), Update.update("savedItineraryId",
				new ObjectId(it.getId())), AssistantMessage.class);
		return it;
	}

	// ── Closing an account ───────────────────────────────────────────────────

	/** A closed client's assistant conversations are deleted (D-38): they are personal. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && event.role() == Role.CLIENT
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			clients.profileId(event.userId()).ifPresent(clientId -> {
				messages.deleteByClientId(clientId);
				conversations.deleteByClientId(clientId);
			});
		}
	}

	// ── Helpers ──────────────────────────────────────────────────────────────

	private AssistantConversation reload(String id) {
		return conversations.findById(id)
			.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Conversation not found"));
	}

	static String titleFrom(String text) {
		String flat = text.replaceAll("\\s+", " ").strip();
		return flat.length() <= TITLE_FROM_MESSAGE ? flat : flat.substring(0, TITLE_FROM_MESSAGE - 1) + "…";
	}

	static String preview(String text) {
		String flat = text.replaceAll("\\s+", " ").strip();
		return flat.length() <= PREVIEW_MAX ? flat : flat.substring(0, PREVIEW_MAX - 1) + "…";
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
