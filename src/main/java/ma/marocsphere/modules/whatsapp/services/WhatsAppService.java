package ma.marocsphere.modules.whatsapp.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.WhatsAppProperties;
import ma.marocsphere.core.ai.AiClient;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.ratelimit.Fingerprints;
import ma.marocsphere.core.ratelimit.RateLimitedException;
import ma.marocsphere.modules.assistant.services.AssistantService;
import ma.marocsphere.modules.network.services.PartnerService;
import ma.marocsphere.modules.whatsapp.models.WhatsAppChat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The assistant on WhatsApp (D-217). It only answers: nothing here can write to someone first. A number is never kept
 * nor logged, a conversation lasts a day, a word stops it or calls a person, and it is silent while the team answers from
 * the phone.
 */
@Service
@ConditionalOnProperty(name = "marocsphere.whatsapp.enabled", havingValue = "true")
public class WhatsAppService {

	/** Once the connection comes back, WAHA tells old messages: an answer hours later would surprise. */
	static final Duration TOO_OLD = Duration.ofMinutes(10);

	static final Duration KEPT = Duration.ofHours(24);

	/** Someone of the team wrote from the phone, or was asked for. */
	static final Duration QUIET = Duration.ofHours(12);

	/** Who said stop stays unanswered that long, their words erased. */
	static final Duration STOPPED = Duration.ofDays(365);

	private static final int MAX_QUESTION = 2_000;

	private static final int MAX_SEEN = 30;

	private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);

	private final WhatsAppProperties props;
	private final WhatsAppSender sender;
	private final AssistantService assistant;
	private final PartnerService partners;
	private final AppLinksProperties apps;
	private final Fingerprints fingerprints;
	private final MongoTemplate mongo;
	private final ObjectMapper json;
	private final TaskExecutor background;
	private final Clock clock;

	public WhatsAppService(WhatsAppProperties props, WhatsAppSender sender, AssistantService assistant,
			PartnerService partners, AppLinksProperties apps, Fingerprints fingerprints, MongoTemplate mongo,
			ObjectMapper json, @Qualifier("applicationTaskExecutor") TaskExecutor background, Clock clock) {
		this.props = props;
		this.sender = sender;
		this.assistant = assistant;
		this.partners = partners;
		this.apps = apps;
		this.fingerprints = fingerprints;
		this.mongo = mongo;
		this.json = json;
		this.background = background;
		this.clock = clock;
	}

	/** Believed only when signed. The answer is written after: WAHA does not wait for the model. */
	public void receive(String payload, String signature) {
		if (!WhatsAppSignature.isValid(payload, signature, props.webhookSecret())) {
			throw new AppException(ErrorCode.AUTH_FORBIDDEN, "The signature is not right");
		}
		JsonNode event;
		try {
			event = json.readTree(payload);
		}
		catch (JacksonException ex) {
			throw new AppException(ErrorCode.VALIDATION_ERROR, "Not JSON");
		}
		String kind = text(event, "event");
		if (!props.session().equals(text(event, "session")) || !("message".equals(kind) || "message.any".equals(kind))) {
			return;
		}
		JsonNode m = event.path("payload");
		boolean ours = m.path("fromMe").asBoolean(false);
		String chatId = text(m, ours ? "to" : "from");
		String messageId = text(m, "id");
		Instant sentAt = Instant.ofEpochSecond(m.path("timestamp").asLong(0));
		// A person's own chat only: never a group, a status or a channel.
		if (chatId == null || messageId == null || !(chatId.endsWith("@c.us") || chatId.endsWith("@lid"))
				|| sentAt.isBefore(clock.instant().minus(TOO_OLD))) {
			return;
		}
		String id = fingerprints.of("WHATSAPP", chatId);
		if (ours) {
			// What this service sends comes back too, marked "api".
			if ("app".equals(text(m, "source"))) {
				quiet(id);
			}
			return;
		}
		if (!isFirstTime(id, messageId)) {
			return;
		}
		String body = text(m, "body");
		background.execute(() -> {
			try {
				answer(id, chatId, body == null ? "" : body.strip());
			}
			catch (RuntimeException ex) {
				// Its message could hold the address called, never the person's number: that one is in the body.
				log.warn("A WhatsApp message was left without an answer: {}", ex.getClass().getSimpleName());
			}
		});
	}

	private void answer(String id, String chatId, String body) {
		WhatsAppChat chat = mongo.findById(id, WhatsAppChat.class);
		WhatsAppTexts.Command command = WhatsAppTexts.command(body);
		if (command != null) {
			obey(id, chatId, command, body, chat);
			return;
		}
		Instant now = clock.instant();
		if (chat == null || chat.stoppedAt() != null || (chat.quietUntil() != null && now.isBefore(chat.quietUntil()))) {
			return;
		}
		// Told once: two automatic answers facing each other must not go on for ever.
		if (body.isEmpty()) {
			if (Boolean.TRUE.equals(chat.toldToWrite())) {
				return;
			}
			mongo.updateFirst(byId(id), Update.update("toldToWrite", true), WhatsAppChat.class);
			sender.send(chatId, WhatsAppTexts.textOnly());
			return;
		}
		String question = body.length() > MAX_QUESTION ? body.substring(0, MAX_QUESTION) : body;
		String given = WhatsAppTexts.partnerCode(question);
		String code = given != null && partners.proposer(given).isPresent() ? given : chat.partnerCode();
		List<WhatsAppChat.Turn> turns = chat.turns() == null ? List.of() : chat.turns();
		String text;
		try {
			AssistantService.VisitorReply reply = assistant.answerVisitor("whatsapp:" + id, id, question,
					turns.stream().map(t -> new AiClient.Turn(t.role(), t.content(), t.at())).toList());
			text = WhatsAppTexts.answer(reply.reply(), reply.links(), apps.site(), code);
			Update kept = new Update().set("partnerCode", code).set("expiresAt", now.plus(KEPT));
			kept.push("turns").slice(-AssistantService.HISTORY_LIMIT).each(new WhatsAppChat.Turn("user", question, now),
					new WhatsAppChat.Turn("assistant", reply.reply(), clock.instant()));
			mongo.updateFirst(byId(id), kept, WhatsAppChat.class);
		}
		catch (RateLimitedException ex) {
			// Their day is used up: said once, then only a word of theirs is obeyed.
			mongo.updateFirst(byId(id), Update.update("quietUntil", now.plus(QUIET)), WhatsAppChat.class);
			sender.send(chatId, WhatsAppTexts.unavailable(question));
			return;
		}
		catch (AppException ex) {
			text = WhatsAppTexts.unavailable(question);
		}
		// The team may have taken over while the model was thinking.
		WhatsAppChat after = mongo.findById(id, WhatsAppChat.class);
		if (after != null && (after.stoppedAt() != null || (after.quietUntil() != null && now.isBefore(after.quietUntil())))) {
			return;
		}
		sender.send(chatId, turns.isEmpty() ? text + "\n\n" + WhatsAppTexts.introduction(question) : text);
	}

	private void obey(String id, String chatId, WhatsAppTexts.Command command, String body, WhatsAppChat chat) {
		Instant now = clock.instant();
		boolean stopped = chat != null && chat.stoppedAt() != null;
		boolean quiet = chat != null && chat.quietUntil() != null && now.isBefore(chat.quietUntil());
		boolean done = switch (command) {
			case STOP -> stopped;
			case HUMAN -> stopped || quiet;
			case START -> !stopped && !quiet;
		};
		if (done) {
			return;
		}
		Update change = switch (command) {
			case STOP -> new Update().set("stoppedAt", now).set("expiresAt", now.plus(STOPPED)).unset("turns").unset("partnerCode");
			case HUMAN -> new Update().set("quietUntil", now.plus(QUIET));
			case START -> new Update().unset("stoppedAt").unset("quietUntil").set("expiresAt", now.plus(KEPT));
		};
		mongo.updateFirst(byId(id), change, WhatsAppChat.class);
		sender.send(chatId, WhatsAppTexts.confirmation(command, body));
	}

	/** Someone answers from the phone: the assistant leaves them the conversation. */
	private void quiet(String id) {
		Instant now = clock.instant();
		mongo.upsert(byId(id), new Update().set("quietUntil", now.plus(QUIET)).max("expiresAt", now.plus(KEPT)), WhatsAppChat.class);
	}

	/** Marks the message as read; false when it was already. */
	private boolean isFirstTime(String id, String messageId) {
		Update seen = new Update().max("expiresAt", clock.instant().plus(KEPT));
		seen.push("seen").slice(-MAX_SEEN).each(messageId);
		try {
			mongo.findAndModify(byId(id).addCriteria(Criteria.where("seen").ne(messageId)), seen,
					FindAndModifyOptions.options().upsert(true), WhatsAppChat.class);
			return true;
		}
		catch (DuplicateKeyException ex) {
			// The chat exists: it has this message, or another one created it at this very moment.
			return !mongo.exists(byId(id).addCriteria(Criteria.where("seen").is(messageId)), WhatsAppChat.class)
					&& isFirstTime(id, messageId);
		}
	}

	private static Query byId(String id) {
		return Query.query(Criteria.where("_id").is(id));
	}

	private static String text(JsonNode node, String field) {
		JsonNode v = node.get(field);
		return v == null || !v.isString() || v.stringValue().isBlank() ? null : v.stringValue();
	}
}
