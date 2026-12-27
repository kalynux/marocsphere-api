package ma.marocsphere.support;

import java.util.List;

import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.models.OutboxMail;
import ma.marocsphere.modules.users.models.User;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** What the outbox holds for one person: the jobs are off in tests, so nothing leaves by itself. */
public final class Mailbox {

	private Mailbox() {
	}

	/** Oldest first. */
	public static List<OutboxMail> of(MongoTemplate mongo, User who) {
		return mongo.find(Query.query(Criteria.where("recipient").is(who.getEmail())).with(Sort.by("createdAt", "_id")),
				OutboxMail.class);
	}

	public static List<MailTemplate> kinds(MongoTemplate mongo, User who) {
		return of(mongo, who).stream().map(OutboxMail::getTemplate).toList();
	}

	/** Forgets the mails written so far, to look at the next ones alone. */
	public static void empty(MongoTemplate mongo) {
		mongo.remove(new Query(), OutboxMail.class);
	}
}
