package ma.marocsphere.modules.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.auth.dto.EmailChangeDtos.Waiting;
import ma.marocsphere.modules.auth.models.EmailChange;
import ma.marocsphere.modules.auth.models.PasswordReset;
import ma.marocsphere.modules.mail.dto.MailRecipient;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.dto.AccountResponse;
import ma.marocsphere.modules.users.events.AccountEnabledChanged;
import ma.marocsphere.modules.users.models.User;
import ma.marocsphere.modules.users.models.UserStatus;
import ma.marocsphere.modules.users.services.UserService;
import org.bson.types.ObjectId;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * The change of an account's address (launch plan P1.5, D-86): the password, then a link sent to the new
 * address, good for one hour and one use, by the account that asked only. Until then nothing changes. The
 * address the account has is told, unless it was never confirmed: it may be a stranger's.
 */
@Service
public class EmailChangeService {

	/** Also written in the mail's words. */
	static final Duration LINK_LIFE = Duration.ofHours(1);

	private final UserService users;
	private final MailService mails;
	private final AppLinksProperties links;
	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final Clock clock;

	public EmailChangeService(UserService users, MailService mails, AppLinksProperties links, MongoTemplate mongo,
			Transactions transactions, Clock clock) {
		this.users = users;
		this.mails = mails;
		this.links = links;
		this.mongo = mongo;
		this.transactions = transactions;
		this.clock = clock;
	}

	/** Replaces the change that waited, if any. The password comes first: without it, nothing is said of the address. */
	public Waiting ask(String userId, String rawEmail, String currentPassword) {
		String newEmail = User.normaliseEmail(rawEmail);
		return transactions.writeAgainOnConflict(() -> {
			User user = users.requireById(userId);
			if (!users.passwordMatches(user, currentPassword)) {
				throw new AppException(ErrorCode.AUTH_WRONG_PASSWORD);
			}
			if (newEmail.equals(user.getEmail())) {
				throw new AppException(ErrorCode.EMAIL_UNCHANGED);
			}
			users.requireFreeEmail(newEmail);
			return view(writeLink(user, newEmail));
		});
	}

	public Waiting waiting(String userId) {
		return Optional.ofNullable(mongo.findById(userId, EmailChange.class))
			.filter(this::isGood)
			.map(EmailChangeService::view)
			.orElse(Waiting.NONE);
	}

	/** Its link stops working, and its mail does not leave if it still waits. Without a change, does nothing. */
	public void cancel(String userId) {
		transactions.writeAgainOnConflict(() -> {
			remove(userId);
			return null;
		});
	}

	/** The same, in the transaction of the caller. */
	void remove(String userId) {
		mongo.remove(Query.query(Criteria.where("_id").is(userId)), EmailChange.class);
		mails.withdrawStartingWith(linksOf(userId), userId);
	}

	/** The address becomes the account's, and confirmed. Its sessions stay open. */
	public AccountResponse confirm(String userId, String token) {
		String tokenHash = LinkTokens.hash(token);
		// Two uses at once both change the account: one loses, runs again and finds the change gone.
		User changed = transactions.writeAgainOnConflict(() -> {
			User user = users.requireById(userId);
			EmailChange change = mongo.findById(userId, EmailChange.class);
			if (change == null || !change.tokenHash().equals(tokenHash) || !isGood(change)) {
				throw new AppException(ErrorCode.AUTH_EMAIL_LINK_INVALID);
			}
			MailRecipient before = MailRecipient.of(user);
			boolean told = isTold(user);
			User saved = users.changeEmail(user, change.newEmail(), now());
			remove(userId);
			// A reset link still waiting went to the address the account leaves.
			mongo.remove(Query.query(Criteria.where("_id").is(userId)), PasswordReset.class);
			mails.withdrawStartingWith(PasswordResetService.linksOf(userId), userId);
			if (told) {
				mails.write(before, NewMail.of("email-changed:" + userId + ":" + new ObjectId(), MailTemplate.EMAIL_CHANGED,
						links.signInOf(user.getRole())));
			}
			return saved;
		});
		return AccountResponse.of(changed, users.profileId(changed).orElse(null));
	}

	/** The change holds an address, so a closed account leaves none (D-38). */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled()
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			remove(event.userId());
		}
	}

	private EmailChange writeLink(User user, String newEmail) {
		String token = LinkTokens.create();
		Instant now = now();
		EmailChange change = new EmailChange(user.getId(), newEmail, LinkTokens.hash(token), now,
				now.plus(LINK_LIFE));
		ObjectId request = new ObjectId();
		// This link replaces the one before it: a mail that has not left yet with that one is of no use.
		mails.withdrawStartingWith(linksOf(user.getId()), user.getId());
		mongo.save(change);
		// No name: a mistyped address may be a stranger's.
		MailRecipient newAddress = new MailRecipient(user.getId(), newEmail, null, MailRecipient.of(user).language());
		// After the #, the token is never sent to a server, so it is in no log of the site that shows the page.
		mails.write(newAddress, NewMail
			.of(linksOf(user.getId()) + request, MailTemplate.EMAIL_CHANGE,
					links.appOf(user.getRole()) + "/change-email#token=" + token)
			.expiringAt(change.expiresAt()));
		if (isTold(user)) {
			mails.write(user, NewMail.of("email-change-asked:" + user.getId() + ":" + request,
					MailTemplate.EMAIL_CHANGE_ASKED, links.profileOf(user.getRole())));
		}
		users.runAgainIfChanged(user);
		return change;
	}

	/** As MongoDB keeps it, so every answer gives the same time. */
	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MILLIS);
	}

	/** MongoDB deletes an expired change up to a minute late. */
	private boolean isGood(EmailChange change) {
		return clock.instant().isBefore(change.expiresAt());
	}

	private static boolean isTold(User user) {
		return user.getEmailVerifiedAt() != null && user.getEmailUndeliverableAt() == null;
	}

	/** How the event keys of this account's links start. */
	private static String linksOf(String userId) {
		return "email-change:" + userId + ":";
	}

	private static Waiting view(EmailChange change) {
		return new Waiting(change.newEmail(), change.createdAt(), change.expiresAt());
	}
}
