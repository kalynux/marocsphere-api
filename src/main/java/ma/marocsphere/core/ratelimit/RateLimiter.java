package ma.marocsphere.core.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import ma.marocsphere.config.Limit;
import ma.marocsphere.config.RateLimitProperties;
import ma.marocsphere.core.database.Collections;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Counts what one account, one internet address or one email address does, and refuses past the limit (launch plan
 * P1.10, D-82). A period starts at the first call and ends on its own: refused calls never make it
 * longer. The counts are in MongoDB ({@code rate_limits}), so two copies of the API share them, and
 * MongoDB deletes them once their period is over (migration 0018).
 */
@Service
public class RateLimiter {

	private final MongoTemplate mongo;
	private final Fingerprints fingerprints;
	private final RateLimitProperties limits;
	private final Clock clock;

	public RateLimiter(MongoTemplate mongo, Fingerprints fingerprints, RateLimitProperties limits, Clock clock) {
		this.mongo = mongo;
		this.fingerprints = fingerprints;
		this.limits = limits;
		this.clock = clock;
	}

	/**
	 * Counts one more. Not inside a transaction: the count must stay when the change is undone.
	 *
	 * @param who the account's id, the internet address, or the email address
	 * @throws RateLimitedException past the limit
	 */
	public void count(LimitedAction action, String who) {
		Limit limit = limitOf(action);
		Instant now = clock.instant();

		// One atomic update: a new period when there is none or it is over, else one more call in it.
		Document over = new Document("$not", List.of(new Document("$gt", List.of("$expiresAt", Date.from(now)))));
		Document update = new Document("$set",
				new Document("count", new Document("$cond", List.of(over, 1, new Document("$add", List.of("$count", 1)))))
					.append("expiresAt",
							new Document("$cond", List.of(over, Date.from(now.plus(limit.per())), "$expiresAt"))));
		Document counted = mongo.getCollection(Collections.RATE_LIMITS)
			.findOneAndUpdate(new Document("_id", fingerprints.of(action.name(), who)), List.of(update),
					new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));

		if (counted.getInteger("count") > limit.calls()) {
			throw new RateLimitedException(Duration.between(now, counted.getDate("expiresAt").toInstant()));
		}
	}

	private Limit limitOf(LimitedAction action) {
		return switch (action) {
			case LOGIN -> limits.login();
			case SIGN_UP -> limits.signUp();
			case PASSWORD_RESET -> limits.passwordReset();
			case PASSWORD_RESET_CONFIRM -> limits.passwordResetConfirm();
			case PUBLIC_SEARCH -> limits.publicSearch();
			case EMAIL_STOP -> limits.emailStop();
			case ERROR_REPORT -> limits.errorReports();
			case ERROR_REPORT_TOTAL -> limits.errorReportsTotal();
			case MESSAGE -> limits.messages();
			case ASSISTANT -> limits.assistant();
			case ASSISTANT_DAY -> limits.assistantDay();
			case ASSISTANT_TOTAL -> limits.assistantTotal();
			case NEW_CONVERSATION -> limits.newConversations();
			case SUPPORT_REQUEST -> limits.supportRequests();
			case REVIEW -> limits.reviews();
			case REPORT -> limits.reports();
			case UPLOAD -> limits.uploads();
			case POST -> limits.posts();
			case COMMUNITY -> limits.community();
			case PASSWORD_CHANGE -> limits.passwordChange();
			case EMAIL_LINK -> limits.emailLink();
			case EMAIL_CHANGE -> limits.emailChange();
			case EMAIL_CONFIRM -> limits.emailConfirm();
			case PASSWORD_RESET_PER_EMAIL -> limits.passwordResetEmail();
		};
	}
}
