package ma.marocsphere.modules.mail.services;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailStatus;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.mail.templates.MailRenderer;
import ma.marocsphere.modules.mail.templates.RenderedMail;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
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
	private final Clock clock;

	public MailService(MongoTemplate mongo, MailRenderer renderer, UserService users, Clock clock) {
		this.mongo = mongo;
		this.renderer = renderer;
		this.users = users;
		this.clock = clock;
	}

	/** @return false when this event already wrote its mail to this recipient: nothing changes */
	public boolean write(User to, NewMail mail) {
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
			.setOnInsert("nextAttemptAt", now)
			.setOnInsert("createdAt", now);
		if (to.userId() != null) {
			update.setOnInsert("recipientUserId", new ObjectId(to.userId()));
		}
		if (mail.expiresAt() != null) {
			update.setOnInsert("expiresAt", mail.expiresAt());
		}
		return mongo.upsert(byEvent(mail.eventKey(), to.address()), update, OutboxMail.class).getUpsertedId() != null;
	}

	/** The mails of one event, whatever became of them. */
	public List<OutboxMail> ofEvent(String eventKey) {
		return mongo.find(Query.query(Criteria.where("eventKey").is(eventKey)), OutboxMail.class);
	}

	/** A closed account leaves no mail behind (D-38): what was waiting is not sent. */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled() && users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			mongo.remove(Query.query(Criteria.where("recipientUserId").is(new ObjectId(event.userId()))), OutboxMail.class);
		}
	}

	private static Query byEvent(String eventKey, String address) {
		return Query.query(Criteria.where("eventKey").is(eventKey).and("recipient").is(address));
	}
}
