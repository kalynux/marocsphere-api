package ma.marocsphere.modules.auth.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.core.errors.LogSafe;
import ma.marocsphere.core.ratelimit.LimitedAction;
import ma.marocsphere.core.ratelimit.RateLimiter;
import ma.marocsphere.modules.auth.models.PasswordReset;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.repositories.UserRepository;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * A forgotten password (launch plan P1.3, D-83): a link by mail, good for one hour and one use, then a new
 * password. Only the newest link of an account works. It opens no session: the person signs in.
 */
@Service
public class PasswordResetService {

	/** Also written in the mail's words. */
	static final Duration LINK_LIFE = Duration.ofHours(1);

	private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository users;
	private final UserService userService;
	private final PasswordChanges changes;
	private final LoginGuard guard;
	private final RateLimiter limiter;
	private final MailService mails;
	private final AppLinksProperties links;
	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final TaskExecutor background;
	private final Clock clock;

	public PasswordResetService(UserRepository users, UserService userService, PasswordChanges changes, LoginGuard guard,
			RateLimiter limiter, MailService mails, AppLinksProperties links, MongoTemplate mongo,
			Transactions transactions, @Qualifier("applicationTaskExecutor") TaskExecutor background, Clock clock) {
		this.users = users;
		this.userService = userService;
		this.changes = changes;
		this.guard = guard;
		this.limiter = limiter;
		this.mails = mails;
		this.links = links;
		this.mongo = mongo;
		this.transactions = transactions;
		this.background = background;
		this.clock = clock;
	}

	/**
	 * Sends a link to this address, when an account that can sign in has it. The caller learns nothing about
	 * that, not even from the time the answer takes: it does not wait for what depends on the account.
	 * If the server stops meanwhile, no mail leaves and the person asks again.
	 *
	 * @throws ma.marocsphere.core.ratelimit.RateLimitedException too many requests for this address, account or not
	 */
	public void ask(String rawEmail) {
		String email = User.normaliseEmail(rawEmail);
		limiter.count(LimitedAction.PASSWORD_RESET_PER_EMAIL, email);
		background.execute(() -> {
			try {
				// The account is read in the transaction that writes its link, so a change just before is seen.
				transactions.writeAgainOnConflict(() -> users.findByEmail(email)
					.filter(PasswordResetService::mayReset)
					.map(this::writeLink));
			}
			catch (RuntimeException ex) {
				log.error("password reset: a link could not be written", LogSafe.withoutMessage(ex));
			}
		});
	}

	private boolean writeLink(User user) {
		String token = newToken();
		Instant now = clock.instant();
		PasswordReset reset = new PasswordReset(user.getId(), hash(token), now, now.plus(LINK_LIFE));
		String eventsOfUser = "password-reset:" + user.getId() + ":";
		// After the #, the token is never sent to a server, so it is in no log of the site that shows the page.
		NewMail mail = NewMail
			.of(eventsOfUser + new ObjectId(), MailTemplate.PASSWORD_RESET,
					links.appOf(user.getRole()) + "/reset-password#token=" + token)
			.expiringAt(reset.expiresAt());
		// This link replaces the one before it: a mail that has not left yet with that one is of no use.
		mails.withdrawStartingWith(eventsOfUser, user.getId());
		mongo.save(reset);
		return mails.write(user, mail);
	}

	/**
	 * Sets the password of the account the link was sent to, and ends its sessions and its wait after wrong
	 * passwords. A password the rules refuse leaves the link as it is.
	 */
	public void choose(String token, String newPassword) {
		String tokenHash = hash(token);
		// Two uses at once both change the account: one loses, runs again and finds the link gone.
		String email = transactions.writeAgainOnConflict(() -> {
			PasswordReset reset = mongo.findOne(Query.query(Criteria.where("tokenHash").is(tokenHash)), PasswordReset.class);
			// MongoDB deletes an expired link up to a minute late.
			if (reset == null || !clock.instant().isBefore(reset.expiresAt())) {
				throw new AppException(ErrorCode.AUTH_RESET_LINK_INVALID);
			}
			User user = userService.findById(reset.userId())
				.filter(PasswordResetService::mayReset)
				.orElseThrow(() -> new AppException(ErrorCode.AUTH_RESET_LINK_INVALID));
			changes.replace(user, newPassword);
			return user.getEmail();
		});
		guard.forget(email);
	}

	/** Every account that can sign in, a suspended one too: its sign-in then says that it is suspended. */
	private static boolean mayReset(User user) {
		return user.getStatus() != UserStatus.CLOSED && !AuthService.NO_DASHBOARD.contains(user.getRole());
	}

	private static String newToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** Not a password's slow hash: the token is 32 random bytes, which nobody can guess. */
	private static String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
