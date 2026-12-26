package ma.marocsphere.modules.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.config.RateLimitProperties;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.ratelimit.Fingerprints;
import ma.marocsphere.core.ratelimit.RateLimitedException;
import ma.marocsphere.modules.auth.models.LoginAttempts;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.models.User;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Slows down password guessing on one account (launch plan P1.10, D-82): a few wrong passwords are
 * free, then each one more makes everybody wait longer, the right password included. An address
 * without account is counted the same way, so the answers never tell which accounts exist.
 *
 * <p>A try is counted as wrong <em>before</em> its password is read, and forgotten once it proves
 * right: guesses sent all at once cannot pass before the first one is counted.
 */
@Service
public class LoginGuard {

	/** Without a wrong password for this long, the count starts again from zero. */
	static final Duration MEMORY = Duration.ofHours(24);

	static final Duration ALERT_EVERY = Duration.ofHours(24);

	private static final int RACES = 10;

	private final MongoTemplate mongo;
	private final Fingerprints fingerprints;
	private final RateLimitProperties limits;
	private final MailService mails;
	private final AppLinksProperties links;
	private final TransactionTemplate tx;
	private final Clock clock;

	public LoginGuard(MongoTemplate mongo, Fingerprints fingerprints, RateLimitProperties limits, MailService mails,
			AppLinksProperties links, PlatformTransactionManager transactions, Clock clock) {
		this.mongo = mongo;
		this.fingerprints = fingerprints;
		this.limits = limits;
		this.mails = mails;
		this.links = links;
		this.tx = new TransactionTemplate(transactions);
		this.clock = clock;
	}

	/**
	 * Counts a try on this address.
	 *
	 * @return the wrong passwords in a row, this try included
	 * @throws RateLimitedException during the wait: the try is not counted, and its password must not be read
	 */
	public int countTry(String email) {
		String id = id(email);
		for (int i = 0; i < RACES; i++) {
			Instant now = clock.instant();
			LoginAttempts before = mongo.findById(id, LoginAttempts.class);
			if (before != null && before.blockedUntil() != null && before.blockedUntil().isAfter(now)) {
				throw new RateLimitedException(Duration.between(now, before.blockedUntil()));
			}
			boolean fresh = before == null || !before.lastWrongAt().plus(MEMORY).isAfter(now);
			int wrong = fresh ? 1 : before.wrong() + 1;
			Duration wait = limits.loginDelay().after(wrong);
			try {
				mongo.save(new LoginAttempts(id, before == null ? null : before.version(), wrong, now,
						wait.isZero() ? null : now.plus(wait), before == null ? null : before.alertedAt(),
						now.plus(MEMORY)));
				return wrong;
			}
			catch (OptimisticLockingFailureException | DuplicateKeyException another) {
				// Another try on this address was counted meanwhile: read again.
			}
		}
		throw new RateLimitedException(Duration.ofSeconds(1));
	}

	/** The password was right (or was replaced, by a reset): the next wrong one is the first again. */
	public void forget(String email) {
		mongo.updateFirst(Query.query(Criteria.where("_id").is(id(email))),
				new Update().set("wrong", 0).unset("blockedUntil").inc("version", 1), LoginAttempts.class);
	}

	/**
	 * Tells the account's owner by mail that somebody keeps trying: from {@code LOGIN_ALERT_AFTER} wrong
	 * passwords in a row on, at most once a day (D-82). Nobody can switch this mail off (D-78).
	 *
	 * @param wrong what {@link #countTry} answered for this try
	 */
	public void tellOwner(User user, int wrong) {
		if (wrong < limits.loginDelay().alertAfter() || !user.isEnabled()) {
			return;
		}
		Instant now = clock.instant();
		tx.executeWithoutResult(status -> {
			boolean first = mongo.updateFirst(
					Query.query(Criteria.where("_id").is(id(user.getEmail()))
						.orOperator(Criteria.where("alertedAt").is(null),
								Criteria.where("alertedAt").lte(now.minus(ALERT_EVERY)))),
					Update.update("alertedAt", now).inc("version", 1), LoginAttempts.class).getModifiedCount() > 0;
			if (first) {
				String profile = links.appOf(user.getRole()) + (user.getRole() == Role.CLIENT ? "/account/profile" : "/profile");
				mails.write(user, NewMail.of("login-alert:" + user.getId() + ":" + now.getEpochSecond(),
						MailTemplate.LOGIN_ALERT, profile, Integer.toString(wrong)));
			}
		});
	}

	private String id(String email) {
		return fingerprints.of("login", User.normaliseEmail(email));
	}
}
