package ma.marocsphere.modules.mail.services;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailStatus;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.mail.templates.MailRenderer;
import ma.marocsphere.modules.mail.templates.RenderedMail;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.EmailTopic;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * How every module sends a mail (launch plan P1.1, D-79): {@link #write} puts it in the outbox and
 * {@link MailSender} sends it a few seconds later. Call it in the transaction of the change that
 * causes the mail: both are saved, or neither is, and a mail server that is away never undoes the
 * change.
 */
@Service
public class MailService {

	private final MongoTemplate mongo;
	private final MailRenderer renderer;
	private final UserService users;
	private final StopLinks stopLinks;
	private final Clock clock;

	public MailService(MongoTemplate mongo, MailRenderer renderer, UserService users, StopLinks stopLinks, Clock clock) {
		this.mongo = mongo;
		this.renderer = renderer;
		this.users = users;
		this.stopLinks = stopLinks;
		this.clock = clock;
	}

	/**
	 * A closed account gets nothing. A mail with a topic is not written for a person who switched it off,
	 * nor for a suspended account, which could not open what it is about; the others get the link that
	 * stops it (D-78).
	 *
	 * @return false when nothing was written: one of the above, or this event already wrote its mail to
	 * this recipient
	 */
	public boolean write(User to, NewMail mail) {
		EmailTopic topic = mail.template().topic();
		if (to.getStatus() == UserStatus.CLOSED) {
			return false;
		}
		if (topic != null) {
			if (!to.isEnabled() || !to.receives(topic)) {
				return false;
			}
			mail = mail.unsubscribeAt(stopLinks.url(to.getId(), topic));
		}
		return write(MailRecipient.of(to), mail);
	}

	public boolean write(MailRecipient to, NewMail mail) {
		RenderedMail r = renderer.render(to, mail);
		Instant now = clock.instant();

		// An upsert, not an insert: in a transaction, a duplicate key would undo the caller's change. Only two
		// transactions telling the same event at the same instant still collide (a write conflict): one is
		// undone as a whole, and the event it repeated is already saved by the other.
		Update update = new Update().setOnInsert("template", mail.template())
			.setOnInsert("language", to.language())
			.setOnInsert("subject", r.subject())
			.setOnInsert("html", r.html())
			.setOnInsert("text", r.text())
			.setOnInsert("status", MailStatus.PENDING)
			.setOnInsert("attempts", 0)
			.setOnInsert("nextAttemptAt", now.plus(mail.delay()))
			.setOnInsert("createdAt", now);
		if (to.userId() != null) {
			update.setOnInsert("recipientUserId", new ObjectId(to.userId()));
		}
		if (mail.expiresAt() != null) {
			update.setOnInsert("expiresAt", mail.expiresAt());
		}
		return mongo.upsert(byEvent(mail.eventKey(), to.address()), update, OutboxMail.class).getUpsertedId() != null;
	}

	/** The event is certain now: its mails stop waiting. */
	public void release(String eventKey) {
		Instant now = clock.instant();
		mongo.updateMulti(Query.query(Criteria.where("eventKey").is(eventKey).and("status").is(MailStatus.PENDING)
			.and("attempts").is(0).and("nextAttemptAt").gt(now)), Update.update("nextAttemptAt", now), OutboxMail.class);
	}

	/** The event did not happen after all, or is old news: its mails that have not left are removed. */
	public void withdraw(String eventKey) {
		mongo.remove(Query.query(Criteria.where("eventKey").is(eventKey).and("status").is(MailStatus.PENDING)),
				OutboxMail.class);
	}

	/** The same for one person and every event whose key starts like this. */
	public void withdrawStartingWith(String keyStart, String userId) {
		mongo.remove(Query.query(Criteria.where("eventKey").regex("^" + Pattern.quote(keyStart))
			.and("recipientUserId").is(new ObjectId(userId))
			.and("status").is(MailStatus.PENDING)), OutboxMail.class);
	}

	/** The person no longer gets this topic: what has not left yet does not leave. */
	void withdrawTopic(String userId, EmailTopic topic) {
		List<MailTemplate> templates = Arrays.stream(MailTemplate.values()).filter(t -> t.topic() == topic).toList();
		mongo.remove(Query.query(Criteria.where("recipientUserId").is(new ObjectId(userId))
			.and("template").in(templates)
			.and("status").is(MailStatus.PENDING)), OutboxMail.class);
	}

	/** The mails of one event, whatever became of them. */
	public List<OutboxMail> ofEvent(String eventKey) {
		return mongo.find(Query.query(Criteria.where("eventKey").is(eventKey)), OutboxMail.class);
	}

	/**
	 * A closed account leaves no mail behind (D-38): what was waiting is not sent. A suspended one keeps
	 * those about its bookings, orders and money, not the others (D-78).
	 */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (event.enabled()) {
			return;
		}
		if (users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			mongo.remove(Query.query(Criteria.where("recipientUserId").is(new ObjectId(event.userId()))), OutboxMail.class);
		}
		else {
			for (EmailTopic topic : EmailTopic.values()) {
				withdrawTopic(event.userId(), topic);
			}
		}
	}

	private static Query byEvent(String eventKey, String address) {
		return Query.query(Criteria.where("eventKey").is(eventKey).and("recipient").is(address));
	}
}
