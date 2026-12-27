package ma.marocsphere.modules.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import ma.marocsphere.config.AppLinksProperties;
import ma.marocsphere.core.database.Transactions;
import ma.marocsphere.core.errors.AppException;
import ma.marocsphere.core.errors.ErrorCode;
import ma.marocsphere.modules.auth.models.EmailVerification;
import ma.marocsphere.modules.mail.dto.NewMail;
import ma.marocsphere.modules.mail.models.MailTemplate;
import ma.marocsphere.modules.mail.services.MailService;
import ma.marocsphere.modules.users.events.AccountCreated;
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
 * The confirmation of an address (launch plan P1.4, D-84): a link by mail, good for 48 hours. Every link of an
 * account works until its own end, and one opened again answers the same. It opens no session.
 * What waits for it: {@link VerifiedEmailRoutes}.
 */
@Service
public class EmailVerificationService {

	/** Also written in the mail's words. */
	static final Duration LINK_LIFE = Duration.ofHours(48);

	private final UserService users;
	private final MailService mails;
	private final AppLinksProperties links;
	private final MongoTemplate mongo;
	private final Transactions transactions;
	private final Clock clock;

	public EmailVerificationService(UserService users, MailService mails, AppLinksProperties links, MongoTemplate mongo,
			Transactions transactions, Clock clock) {
		this.users = users;
		this.mails = mails;
		this.links = links;
		this.mongo = mongo;
		this.transactions = transactions;
		this.clock = clock;
	}

	/** Every new account that can sign in, whoever created it. Staff accounts are confirmed already. */
	@EventListener
	public void onAccountCreated(AccountCreated event) {
		User user = users.requireAccountOf(event.userId());
		if (user.getEmailVerifiedAt() == null && !AuthService.NO_DASHBOARD.contains(user.getRole())) {
			writeLink(user);
		}
	}

	/** @return since when the address is confirmed: no mail then; null when a new link was written */
	public Instant sendAgain(String userId) {
		return transactions.writeAgainOnConflict(() -> {
			User user = users.requireById(userId);
			if (user.getEmailVerifiedAt() != null) {
				return user.getEmailVerifiedAt();
			}
			if (user.getEmailUndeliverableAt() != null) {
				throw new AppException(ErrorCode.EMAIL_UNDELIVERABLE);
			}
			writeLink(user);
			return null;
		});
	}

	/** Confirms the address the link was sent to, while it is still the account's. */
	public void confirm(String token) {
		EmailVerification link = mongo.findOne(Query.query(Criteria.where("tokenHash").is(LinkTokens.hash(token))),
				EmailVerification.class);
		Instant now = clock.instant();
		// MongoDB deletes an expired link up to a minute late.
		if (link == null || !now.isBefore(link.expiresAt())
				|| !users.confirmEmail(link.userId(), link.email(), now)) {
			throw new AppException(ErrorCode.AUTH_EMAIL_LINK_INVALID);
		}
	}

	/** The links hold the address, so a closed account leaves none (D-38). */
	@EventListener
	public void onAccountEnabledChanged(AccountEnabledChanged event) {
		if (!event.enabled()
				&& users.findById(event.userId()).map(User::getStatus).orElse(null) == UserStatus.CLOSED) {
			mongo.remove(Query.query(Criteria.where("userId").is(new ObjectId(event.userId()))),
					EmailVerification.class);
		}
	}

	/** In the transaction of the change that asks for it. */
	private void writeLink(User user) {
		String token = LinkTokens.create();
		Instant now = clock.instant();
		EmailVerification link = new EmailVerification(new ObjectId().toHexString(), user.getId(), user.getEmail(),
				LinkTokens.hash(token), now, now.plus(LINK_LIFE));
		mongo.insert(link);
		// After the #, the token is never sent to a server, so it is in no log of the site that shows the page.
		mails.write(user, NewMail
			.of("email-verification:" + link.id(), MailTemplate.EMAIL_VERIFICATION,
					links.appOf(user.getRole()) + "/verify-email#token=" + token)
			.expiringAt(link.expiresAt()));
	}
}
